package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.Proxy

class RepoDiscussionsDeepLinkTest {
    private fun createScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun bind_selectsMatchingCategorySlugAndFetchesFilteredDiscussions() {
        val requestedCategoryIds = mutableListOf<String?>()
        val repo =
            createFakeRepo(
                categories =
                    listOf(
                        DiscussionCategory(id = "DIC_1", name = "General", slug = "general"),
                        DiscussionCategory(id = "DIC_2", name = "Q&A", slug = "q-a"),
                    ),
                onGetDiscussions = { categoryId ->
                    requestedCategoryIds += categoryId
                    val items =
                        if (categoryId == "DIC_2") {
                            listOf(DiscussionSummary(id = "D_QA", number = 10, title = "How to configure?"))
                        } else {
                            listOf(DiscussionSummary(id = "D_ALL", number = 1, title = "Welcome"))
                        }
                    Result.success(CursorPagedResult(items = items, hasNextPage = false, endCursor = null))
                },
            )
        val scope = createScope()
        try {
            val vm = RepoDiscussionsViewModel(repo, scope)
            vm.bind(owner = "octocat", repo = "hello", initialCategorySlug = "Q-A")

            val state = vm.uiState.value
            assertEquals("DIC_2", state.selectedCategoryId)
            assertEquals(listOf("D_QA"), state.discussions.map { it.id })
            assertEquals(listOf<String?>("DIC_2"), requestedCategoryIds)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun bind_unmatchedCategorySlugFallsBackToUnfilteredDiscussions() {
        val requestedCategoryIds = mutableListOf<String?>()
        val repo =
            createFakeRepo(
                categories =
                    listOf(
                        DiscussionCategory(id = "DIC_1", name = "General", slug = "general"),
                    ),
                onGetDiscussions = { categoryId ->
                    requestedCategoryIds += categoryId
                    Result.success(
                        CursorPagedResult(
                            items = listOf(DiscussionSummary(id = "D_ALL", number = 1, title = "Welcome")),
                            hasNextPage = false,
                            endCursor = null,
                        ),
                    )
                },
            )
        val scope = createScope()
        try {
            val vm = RepoDiscussionsViewModel(repo, scope)
            vm.bind(owner = "octocat", repo = "hello", initialCategorySlug = "does-not-exist")

            val state = vm.uiState.value
            assertNull(state.selectedCategoryId)
            assertEquals(listOf("D_ALL"), state.discussions.map { it.id })
            assertEquals(listOf<String?>(null), requestedCategoryIds)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun resolveDiscussionCategoryBySlugOrName_prefersSlugThenFallsBackToName() {
        val categories =
            listOf(
                DiscussionCategory(id = "DIC_1", name = "Q&A", slug = "q-a"),
                DiscussionCategory(id = "DIC_2", name = "Ideas", slug = "ideas"),
            )
        assertEquals("DIC_1", resolveDiscussionCategoryBySlugOrName(categories, "q-a")?.id)
        assertEquals("DIC_1", resolveDiscussionCategoryBySlugOrName(categories, "Q&A")?.id)
        assertEquals("DIC_2", resolveDiscussionCategoryBySlugOrName(categories, "IDEAS")?.id)
        assertNull(resolveDiscussionCategoryBySlugOrName(categories, "unknown"))
        assertNull(resolveDiscussionCategoryBySlugOrName(categories, "   "))
    }

    @Test
    fun findTargetDiscussionThreadRowIndex_matchesTopLevelCommentsRepliesAndHandlesMissingIds() {
        val rows =
            flattenDiscussionThreadRows(
                listOf(
                    DiscussionComment(
                        id = "DC_1",
                        databaseId = 1001L,
                        body = "Top-level comment 1",
                        replies =
                            listOf(
                                DiscussionComment(id = "DC_1_1", databaseId = 1002L, body = "Reply 1"),
                                DiscussionComment(id = "DC_1_2", databaseId = 1003L, body = "Reply 2"),
                            ),
                    ),
                    DiscussionComment(
                        id = "DC_2",
                        databaseId = 2001L,
                        body = "Top-level comment 2",
                    ),
                ),
            )
        // Rows: [0]=Comment(1001), [1]=Reply(1002), [2]=Reply(1003), [3]=Divider, [4]=Comment(2001), [5]=Divider
        assertEquals(0, findTargetDiscussionThreadRowIndex(rows, 1001L))
        assertEquals(1, findTargetDiscussionThreadRowIndex(rows, 1002L))
        assertEquals(2, findTargetDiscussionThreadRowIndex(rows, 1003L))
        assertEquals(4, findTargetDiscussionThreadRowIndex(rows, 2001L))
        assertNull(findTargetDiscussionThreadRowIndex(rows, 9999L))
        assertNull(findTargetDiscussionThreadRowIndex(rows, 0L))
        assertNull(findTargetDiscussionThreadRowIndex(rows, null))
    }

    private fun createFakeRepo(
        categories: List<DiscussionCategory>,
        onGetDiscussions: (categoryId: String?) -> Result<CursorPagedResult<DiscussionSummary>>,
    ): LitHubRepository {
        val delegate =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected LitHubRepository call: ${method.name}")
            } as LitHubRepository
        return object : LitHubRepository by delegate {
            override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

            override fun observeSavedReplies() =
                kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.lithub.android.core.model.SavedReply>())

            override suspend fun getRepoDiscussionCategories(
                owner: String,
                repo: String,
            ): Result<List<DiscussionCategory>> = Result.success(categories)

            override suspend fun getRepoDiscussions(
                owner: String,
                repo: String,
                categoryId: String?,
                pageSize: Int,
                after: String?,
            ): Result<CursorPagedResult<DiscussionSummary>> = onGetDiscussions(categoryId)
        }
    }
}
