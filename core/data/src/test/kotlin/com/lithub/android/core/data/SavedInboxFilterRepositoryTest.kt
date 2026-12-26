package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.SavedInboxFilterDao
import com.lithub.android.core.database.SavedInboxFilterEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class SavedInboxFilterRepositoryTest {
    private class InMemorySavedInboxFilterDao : SavedInboxFilterDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<SavedInboxFilterEntity>>(emptyList())

        override fun observeAll(): Flow<List<SavedInboxFilterEntity>> =
            items.map { list -> list.sortedWith(compareBy<SavedInboxFilterEntity> { it.sortOrder }.thenBy { it.id }) }

        override suspend fun getById(id: Long): SavedInboxFilterEntity? = items.value.firstOrNull { it.id == id }

        override suspend fun getMaxSortOrder(): Int = items.value.maxOfOrNull { it.sortOrder } ?: -1

        override suspend fun upsert(entity: SavedInboxFilterEntity): Long {
            val assignedId = if (entity.id > 0L) entity.id else nextId++
            val stored = entity.copy(id = assignedId)
            items.update { current ->
                val without = current.filterNot { it.id == assignedId }
                without + stored
            }
            return assignedId
        }

        override suspend fun updateSortOrder(
            id: Long,
            sortOrder: Int,
            updatedAtMs: Long,
        ) {
            items.update { current ->
                current.map { if (it.id == id) it.copy(sortOrder = sortOrder, updatedAtMs = updatedAtMs) else it }
            }
        }

        override suspend fun deleteById(id: Long) {
            items.update { current -> current.filterNot { it.id == id } }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakePreferencesStore :
        UserPreferencesStore by unimplementedProxy(UserPreferencesStore::class.java) {
        private val lastSelectedFlow = MutableStateFlow<String?>(null)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val inboxLastSelectedFilter: Flow<String?> = lastSelectedFlow

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getInboxLastSelectedFilter(): String? = lastSelectedFlow.value

        override suspend fun setInboxLastSelectedFilter(selection: String?) {
            lastSelectedFlow.value = selection?.trim()?.takeIf(String::isNotBlank)
        }

        override suspend fun clearTransientDataStoreCaches() {
            lastSelectedFlow.value = null
        }
    }

    private fun createRepository(
        filterDao: SavedInboxFilterDao = InMemorySavedInboxFilterDao(),
        prefs: UserPreferencesStore = FakePreferencesStore(),
        clock: () -> Long = { 10_000L },
    ): DefaultLitHubRepository {
        val repoDao =
            object : RepoDao by unimplementedProxy(RepoDao::class.java) {
                override suspend fun deleteAll() = Unit
            }
        val notificationDao =
            object : NotificationDao by unimplementedProxy(NotificationDao::class.java) {
                override suspend fun deleteAll() = Unit
            }
        val apiService = unimplementedProxy(GitHubApiService::class.java)
        return DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = prefs,
            apiService = apiService,
            savedInboxFilterDao = filterDao,
            clock = clock,
        )
    }

    @Test
    fun `saveInboxFilter validates name length, blank names, and active criteria`() =
        runBlocking {
            val repo = createRepository()

            assertTrue(
                repo
                    .saveInboxFilter(
                        name = "   ",
                        baseFilterKey = "UNREAD",
                    ).isFailure,
            )
            assertTrue(
                repo
                    .saveInboxFilter(
                        name = "a".repeat(SavedInboxFilter.MAX_NAME_LENGTH + 1),
                        baseFilterKey = "UNREAD",
                    ).isFailure,
            )
            assertTrue(
                repo
                    .saveInboxFilter(
                        name = "Default All",
                        baseFilterKey = "ALL",
                        repoFullName = null,
                        reason = null,
                        searchQuery = "   ",
                    ).isFailure,
            )
        }

    @Test
    fun `create, update, reorder, delete, and clearLocalData work end-to-end`() =
        runBlocking {
            var now = 1_000L
            val dao = InMemorySavedInboxFilterDao()
            val prefs = FakePreferencesStore()
            val repo = createRepository(filterDao = dao, prefs = prefs, clock = { now })

            val first =
                repo
                    .saveInboxFilter(
                        name = "  Mobile Reviews  ",
                        baseFilterKey = "unread",
                        repoFullName = " acme/mobile ",
                        reason = NotificationReason.REVIEW_REQUESTED,
                        searchQuery = " crash ",
                    ).getOrThrow()
            assertEquals("Mobile Reviews", first.name)
            assertEquals("UNREAD", first.baseFilterKey)
            assertEquals("acme/mobile", first.repoFullName)
            assertEquals(NotificationReason.REVIEW_REQUESTED, first.reason)
            assertEquals("crash", first.searchQuery)
            assertEquals(0, first.sortOrder)

            now = 2_000L
            val second =
                repo
                    .saveInboxFilter(
                        name = "Mentions",
                        baseFilterKey = "MENTIONS",
                    ).getOrThrow()
            assertEquals(1, second.sortOrder)

            // Update preserves sortOrder & createdAtMs
            now = 3_000L
            val updatedFirst =
                repo
                    .saveInboxFilter(
                        name = "Urgent Mobile",
                        baseFilterKey = "REVIEW",
                        repoFullName = "acme/mobile",
                        reason = NotificationReason.REVIEW_REQUESTED,
                        searchQuery = "hotfix",
                        id = first.id,
                    ).getOrThrow()
            assertEquals(first.id, updatedFirst.id)
            assertEquals(0, updatedFirst.sortOrder)
            assertEquals(1_000L, updatedFirst.createdAtMs)
            assertEquals(3_000L, updatedFirst.updatedAtMs)

            // Reorder swaps display order
            now = 4_000L
            repo.reorderSavedInboxFilters(listOf(second.id, first.id)).getOrThrow()
            assertEquals(
                listOf(second.id, first.id),
                repo.observeSavedInboxFilters().first().map { it.id },
            )

            // Persist last selected preset
            repo.setLastSelectedInboxFilter(InboxFilterSelection.Preset(first.id))
            assertEquals(InboxFilterSelection.Preset(first.id), repo.observeLastSelectedInboxFilter().first())

            // Full sign-out / clearLocalData wipes saved presets and last selected filter
            repo.clearLocalData()
            assertTrue(repo.observeSavedInboxFilters().first().isEmpty())
            assertNull(repo.observeLastSelectedInboxFilter().first())
        }

    companion object {
        @Suppress("UNCHECKED_CAST")
        private fun <T> unimplementedProxy(clazz: Class<T>): T =
            Proxy.newProxyInstance(
                clazz.classLoader,
                arrayOf(clazz),
            ) { _, method, _ ->
                error("Unexpected call to ${clazz.simpleName}.${method.name}")
            } as T
    }
}
