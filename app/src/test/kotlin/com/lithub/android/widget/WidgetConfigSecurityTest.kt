package com.lithub.android.widget

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.di.DataModule
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.security.AppLockManager
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(DataModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class WidgetConfigSecurityTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    private val observePinnedCalls = AtomicInteger(0)
    private val observeAllCalls = AtomicInteger(0)
    private val fetchMaintainedCalls = AtomicInteger(0)

    private val fakePrivateRepo =
        RepoSummary(
            id = "secret-org/private-repo",
            owner = "secret-org",
            name = "private-repo",
            description = "Confidential repo",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 1,
            forksCount = 0,
            openIssuesCount = 0,
            openPrsCount = 0,
            isPinned = true,
        )

    @BindValue
    @JvmField
    val repository: LitHubRepository = createSpyRepository()

    @BindValue
    @JvmField
    val authRepository: AuthRepository = createNoOpProxy(AuthRepository::class.java)

    @BindValue
    @JvmField
    val tokenRefresher: TokenRefresher = createNoOpProxy(TokenRefresher::class.java)

    @Inject
    lateinit var appLockManager: AppLockManager

    @Inject
    lateinit var userPreferencesDataStore: UserPreferencesDataStore

    private lateinit var context: Application

    @Before
    fun setUp() {
        hiltRule.inject()
        context = ApplicationProvider.getApplicationContext()
        observePinnedCalls.set(0)
        observeAllCalls.set(0)
        fetchMaintainedCalls.set(0)
        appLockManager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        Shadows.shadowOf(keyguardManager).setIsDeviceSecure(true)
        runBlocking {
            userPreferencesDataStore.setPrivacyScreenEnabled(false)
            userPreferencesDataStore.setBiometricLockEnabled(false)
        }
    }

    @Test
    fun isOwnedAppWidgetId_validatesActiveAndPendingIdsAndRejectsForgedOrCrossWidgetIds() {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val spotlightProvider = ComponentName(context, RepoSpotlightWidgetReceiver::class.java)
        val trackedProvider = ComponentName(context, TrackedItemsWidgetReceiver::class.java)

        assertFalse(
            isOwnedAppWidgetId(appWidgetManager, AppWidgetManager.INVALID_APPWIDGET_ID, spotlightProvider),
        )
        assertFalse(
            isOwnedAppWidgetId(appWidgetManager, 1, spotlightProvider),
        )

        val spotlightId = registerWidget(RepoSpotlightWidgetReceiver::class.java)
        val trackedId = registerWidget(TrackedItemsWidgetReceiver::class.java)

        assertTrue(isOwnedAppWidgetId(appWidgetManager, spotlightId, spotlightProvider))
        assertFalse(isOwnedAppWidgetId(appWidgetManager, trackedId, spotlightProvider))
        assertTrue(isOwnedAppWidgetId(appWidgetManager, trackedId, trackedProvider))
        assertFalse(isOwnedAppWidgetId(appWidgetManager, spotlightId, trackedProvider))
    }

    @Test
    fun widgetConfig_rejectsForgedAppWidgetId_withResultCanceled() {
        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 1)

        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        drainMainLooper()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, Shadows.shadowOf(activity).resultCode)
        assertEquals(0, observePinnedCalls.get())
        assertEquals(0, observeAllCalls.get())
    }

    @Test
    fun widgetConfig_rejectsCrossWidgetAppWidgetId_withResultCanceled() {
        val trackedId = registerWidget(TrackedItemsWidgetReceiver::class.java)
        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, trackedId)

        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        drainMainLooper()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, Shadows.shadowOf(activity).resultCode)
        assertEquals(0, observePinnedCalls.get())
        assertEquals(0, observeAllCalls.get())
    }

    @Test
    fun widgetConfig_whenLocked_blocksRepoReadsAndPreferenceWrites() {
        val widgetId = registerWidget(RepoSpotlightWidgetReceiver::class.java)
        runBlocking { userPreferencesDataStore.clearWidgetRepo(widgetId) }
        lockApp()

        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        drainMainLooper()

        assertFalse(activity.isFinishing)
        assertTrue(appLockManager.isLocked.value)
        assertEquals(0, observePinnedCalls.get())
        assertEquals(0, observeAllCalls.get())

        activity.saveSelectionAndFinish(widgetId, "secret-org/private-repo")
        drainMainLooper()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, Shadows.shadowOf(activity).resultCode)
        val savedRepo = runBlocking { userPreferencesDataStore.getWidgetRepo(widgetId) }
        assertNull(savedRepo)
    }

    @Test
    fun widgetConfig_appliesAndClearsFlagSecure_fromPrivacyScreenEnabled() {
        val widgetId = registerWidget(RepoSpotlightWidgetReceiver::class.java)
        runBlocking { userPreferencesDataStore.setPrivacyScreenEnabled(true) }

        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        waitForCondition {
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        }

        assertTrue(
            "FLAG_SECURE must be set when privacyScreenEnabled is true",
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0,
        )

        runBlocking { userPreferencesDataStore.setPrivacyScreenEnabled(false) }
        waitForCondition {
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0
        }

        assertEquals(
            0,
            activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE,
        )
    }

    @Test
    fun widgetConfig_whenUnlocked_loadsReposAndSavesSelection() {
        val widgetId = registerWidget(RepoSpotlightWidgetReceiver::class.java)
        appLockManager.unlock()

        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        waitForCondition { observePinnedCalls.get() > 0 && observeAllCalls.get() > 0 }

        assertTrue(observePinnedCalls.get() > 0)
        assertTrue(observeAllCalls.get() > 0)

        activity.saveSelectionAndFinish(widgetId, "xihale/lithub")
        waitForCondition { activity.isFinishing }

        assertEquals(Activity.RESULT_OK, Shadows.shadowOf(activity).resultCode)
        assertEquals(
            widgetId,
            Shadows.shadowOf(activity).resultIntent?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            ),
        )
        val savedRepo = runBlocking { userPreferencesDataStore.getWidgetRepo(widgetId) }
        assertEquals("xihale/lithub", savedRepo)
    }

    @Test
    fun trackedWidgetConfig_rejectsForgedAppWidgetId_withResultCanceled() {
        val intent =
            Intent(context, TrackedWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 1)

        val controller = Robolectric.buildActivity(TrackedWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        drainMainLooper()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, Shadows.shadowOf(activity).resultCode)
        assertEquals(0, fetchMaintainedCalls.get())
    }

    @Test
    fun trackedWidgetConfig_whenLocked_blocksMaintainedRepoFetchAndPreferenceWrites() {
        val widgetId = registerWidget(TrackedItemsWidgetReceiver::class.java)
        runBlocking {
            userPreferencesDataStore.setWidgetTrackedFilter(widgetId, TrackedFilter.MAINTAINED)
            userPreferencesDataStore.setWidgetTrackedKind(widgetId, TrackedItemKind.ALL)
        }
        lockApp()

        val intent =
            Intent(context, TrackedWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(TrackedWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        drainMainLooper()

        assertFalse(activity.isFinishing)
        assertTrue(appLockManager.isLocked.value)
        assertEquals(0, fetchMaintainedCalls.get())

        activity.saveAndFinish(widgetId, TrackedFilter.AUTHORED, TrackedItemKind.ISSUE, null)
        drainMainLooper()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, Shadows.shadowOf(activity).resultCode)
        val filterAfterAttempt = runBlocking { userPreferencesDataStore.getWidgetTrackedFilter(widgetId) }
        assertEquals(TrackedFilter.MAINTAINED, filterAfterAttempt)
    }

    @Test
    fun trackedWidgetConfig_appliesFlagSecure_whenPrivacyScreenEnabled() {
        val widgetId = registerWidget(TrackedItemsWidgetReceiver::class.java)
        runBlocking { userPreferencesDataStore.setPrivacyScreenEnabled(true) }

        val intent =
            Intent(context, TrackedWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(TrackedWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        waitForCondition {
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        }

        assertTrue(
            "FLAG_SECURE must be set on TrackedWidgetConfigActivity when privacyScreenEnabled is true",
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0,
        )
    }

    @Test
    fun trackedWidgetConfig_whenUnlocked_loadsMaintainedReposAndSavesSelection() {
        val widgetId = registerWidget(TrackedItemsWidgetReceiver::class.java)
        runBlocking {
            userPreferencesDataStore.setWidgetTrackedFilter(widgetId, TrackedFilter.MAINTAINED)
        }
        appLockManager.unlock()

        val intent =
            Intent(context, TrackedWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(TrackedWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        waitForCondition { fetchMaintainedCalls.get() > 0 }

        assertTrue(fetchMaintainedCalls.get() > 0)

        activity.saveAndFinish(widgetId, TrackedFilter.PINNED, TrackedItemKind.PR, null)
        waitForCondition { activity.isFinishing }

        assertEquals(Activity.RESULT_OK, Shadows.shadowOf(activity).resultCode)
        assertEquals(
            widgetId,
            Shadows.shadowOf(activity).resultIntent?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            ),
        )
        val savedFilter = runBlocking { userPreferencesDataStore.getWidgetTrackedFilter(widgetId) }
        val savedKind = runBlocking { userPreferencesDataStore.getWidgetTrackedKind(widgetId) }
        assertEquals(TrackedFilter.PINNED, savedFilter)
        assertEquals(TrackedItemKind.PR, savedKind)
    }

    private fun registerWidget(providerClass: Class<out AppWidgetProvider>): Int {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowManager = Shadows.shadowOf(appWidgetManager)
        val info =
            AppWidgetProviderInfo().apply {
                this.provider = ComponentName(context, providerClass)
            }
        shadowManager.addInstalledProvider(info)
        return shadowManager.createWidget(providerClass, android.R.layout.simple_list_item_1)
    }

    private fun lockApp() {
        runBlocking { userPreferencesDataStore.setBiometricLockEnabled(true) }
        appLockManager.onConfigChanged(enabled = true, timeoutSeconds = 0)
        appLockManager.onProcessBackgrounded()
        appLockManager.onProcessForegrounded()
        assertTrue(appLockManager.isLocked.value)
    }

    private fun drainMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun waitForCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            drainMainLooper()
            Thread.sleep(20L)
        }
        drainMainLooper()
    }

    @Suppress("UNCHECKED_CAST")
    private fun createSpyRepository(): LitHubRepository {
        val pinnedFlow: Flow<List<RepoSummary>> = MutableStateFlow(listOf(fakePrivateRepo))
        val pinnedIdsFlow: Flow<List<String>> = MutableStateFlow(listOf(fakePrivateRepo.id))
        val allFlow: Flow<List<RepoSummary>> = MutableStateFlow(listOf(fakePrivateRepo))
        return Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when {
                method.name == "observePinnedRepos" -> {
                    observePinnedCalls.incrementAndGet()
                    pinnedFlow
                }

                method.name == "observePinnedRepoIds" -> {
                    observePinnedCalls.incrementAndGet()
                    pinnedIdsFlow
                }

                method.name == "observeAllRepos" -> {
                    observeAllCalls.incrementAndGet()
                    allFlow
                }

                method.name.startsWith("fetchMaintainedRepos") -> {
                    fetchMaintainedCalls.incrementAndGet()
                    listOf(fakePrivateRepo)
                }

                method.name == "toString" -> "SpyLitHubRepository"
                method.name == "hashCode" -> 0
                method.name == "equals" -> false
                else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
            }
        } as LitHubRepository
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> createNoOpProxy(clazz: Class<T>): T =
        Proxy.newProxyInstance(clazz.classLoader, arrayOf(clazz)) { _, method, _ ->
            when (method.name) {
                "toString" -> "NoOp${clazz.simpleName}"
                "hashCode" -> 0
                "equals" -> false
                else -> throw UnsupportedOperationException("Unexpected call: ${clazz.simpleName}.${method.name}")
            }
        } as T
}
