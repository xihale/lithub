package com.lithub.android

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.di.DataModule
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.navigation.GistDetailRoute
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.UserProfileRoute
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockState
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(DataModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class MainActivityDeepLinkSecurityTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Restoring)
    private val signInCompletionsFlow = MutableSharedFlow<Unit>()

    @BindValue
    @JvmField
    val repository: LitHubRepository = createNoOpProxy(LitHubRepository::class.java)

    @BindValue
    @JvmField
    val authRepository: AuthRepository = createFakeAuthRepository()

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
        registerFakeExternalBrowser()
        runBlocking {
            userPreferencesDataStore.setBiometricLockEnabled(false)
            userPreferencesDataStore.setOpenLinksInCustomTabs(false)
            userPreferencesDataStore.setActiveEndpoint(
                host = "github.com",
                apiBaseUrl = "https://api.github.com/",
                webBaseUrl = "https://github.com/",
            )
            userPreferencesDataStore.preload()
        }
        appLockManager.onConfigChanged(enabled = false, timeoutSeconds = 60)
    }

    @Test
    fun explicitActionView_withNonGitHubHost_doesNotStartExternalBrowser() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.invalid/lithub-redirect-check"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        drainMainLooper()

        assertEquals(AppLockState.Unlocked, appLockManager.lockState.value)
        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withUserinfoSpoofing_doesNotStartExternalBrowser() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com@example.invalid/phish"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        drainMainLooper()

        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withAllowedGitHubFallback_whenLocked_doesNotStartExternalBrowser() {
        lockApp()
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        drainMainLooper()

        assertEquals(AppLockState.Locked, appLockManager.lockState.value)
        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withAllowedGitHubFallback_whenUnlocked_opensExternalBrowser() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        val startedIntent = awaitStartedActivity(activity)

        assertNotNull(startedIntent)
        assertEquals(Intent.ACTION_VIEW, startedIntent?.action)
        assertEquals("https://github.com/settings/tokens", startedIntent?.dataString)
        assertEquals(FAKE_BROWSER_PACKAGE, startedIntent?.`package`)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withCleartextGitHubFallback_whenUnlocked_upgradesToHttps() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("http://github.com/marketplace?type=apps"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        val startedIntent = awaitStartedActivity(activity)

        assertNotNull(startedIntent)
        assertEquals("https://github.com/marketplace?type=apps", startedIntent?.dataString)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withConfiguredEnterpriseWebBaseUrl_whenUnlocked_opensExternalBrowser() {
        runBlocking {
            userPreferencesDataStore.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )
        }
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://git.corp.example/settings/tokens"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        val startedIntent = awaitStartedActivity(activity)

        assertNotNull(startedIntent)
        assertEquals("https://git.corp.example/settings/tokens", startedIntent?.dataString)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withConfiguredEnterpriseRoute_setsPendingDeepLinkWithoutExternalBrowser() {
        runBlocking {
            userPreferencesDataStore.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )
        }
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://git.corp.example/acme/service/pull/42"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        drainMainLooper()

        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "acme/service", number = 42),
            activity.pendingDeepLinkRoute.value,
        )
        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withConfiguredEnterpriseCustomPortRoute_setsPendingDeepLinkWithoutExternalBrowser() {
        runBlocking {
            userPreferencesDataStore.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example:8443/api/v3/",
                webBaseUrl = "https://git.corp.example:8443/",
            )
        }
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://git.corp.example:8443/acme/service/issues/9"))
                .setClass(context, MainActivity::class.java)

        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        drainMainLooper()

        assertEquals(
            IssueDetailRoute(owner = "acme", repo = "service", number = 9),
            activity.pendingDeepLinkRoute.value,
        )
        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun explicitActionView_withEnterpriseSpoofedHostOrWrongPort_doesNotRouteOrStartExternalBrowser() {
        runBlocking {
            userPreferencesDataStore.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example:8443/api/v3/",
                webBaseUrl = "https://git.corp.example:8443/",
            )
        }
        val rejectedUrls =
            listOf(
                "https://evil-git.corp.example:8443/acme/service",
                "https://git.corp.example@evil.example/acme/service",
                "http://git.corp.example:8443/acme/service",
                "https://git.corp.example/acme/service",
            )
        for (url in rejectedUrls) {
            val intent =
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .setClass(context, MainActivity::class.java)
            val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
            val activity = controller.get()
            drainMainLooper()

            assertNull("Expected no route for $url", activity.pendingDeepLinkRoute.value)
            assertNull("Expected no browser for $url", Shadows.shadowOf(activity).nextStartedActivity)
            controller.destroy()
        }
    }

    @Test
    fun coldStartEnterpriseIntent_waitsForPreloadReadinessBeforeRouting() {
        runBlocking {
            userPreferencesDataStore.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )
        }
        // Simulate cold start before preload has populated the in-memory endpoint cache.
        userPreferencesDataStore.resetPreloadForTest(resetCachedEndpoint = true)
        assertFalse(userPreferencesDataStore.isPreloadComplete)
        assertEquals("https://github.com/", userPreferencesDataStore.webBaseUrl)

        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://git.corp.example/acme/service/pull/42"))
                .setClass(context, MainActivity::class.java)
        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val activity = controller.get()
        val resolvedRoute = awaitPendingDeepLinkRoute(activity)

        assertTrue(userPreferencesDataStore.isPreloadComplete)
        assertEquals("https://git.corp.example/", userPreferencesDataStore.webBaseUrl)
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "acme/service", number = 42),
            resolvedRoute,
        )
        assertNull(Shadows.shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun shareableGitHubUrlFor_usesActiveEnterpriseWebBaseUrlIncludingEnterpriseGist() {
        val ghes = "https://git.corp.example/"
        assertEquals(
            "https://git.corp.example/acme/service",
            shareableGitHubUrlFor(LitHubRoute.Repo("acme", "service"), ghes),
        )
        assertEquals(
            "https://git.corp.example/acme/service/pull/12",
            shareableGitHubUrlFor(LitHubRoute.PrDetail("acme/service", 12), ghes),
        )
        assertEquals(
            "https://git.corp.example/acme/service/issues/7",
            shareableGitHubUrlFor(IssueDetailRoute("acme", "service", 7), ghes),
        )
        assertEquals(
            "https://git.corp.example/octocat",
            shareableGitHubUrlFor(UserProfileRoute("octocat"), ghes),
        )
        assertEquals(
            "https://git.corp.example/gist/octocat/abc123",
            shareableGitHubUrlFor(GistDetailRoute("abc123", owner = "octocat"), ghes),
        )
        assertEquals(
            "https://gist.github.com/octocat/abc123",
            shareableGitHubUrlFor(GistDetailRoute("abc123", owner = "octocat")),
        )
    }

    private fun awaitPendingDeepLinkRoute(
        activity: MainActivity,
        timeoutMs: Long = 3_000L,
    ): LitHubRoute? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            drainMainLooper()
            activity.pendingDeepLinkRoute.value?.let { return it }
            Thread.sleep(20L)
        }
        drainMainLooper()
        return activity.pendingDeepLinkRoute.value
    }

    private fun registerFakeExternalBrowser() {
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val browserComponent = ComponentName(FAKE_BROWSER_PACKAGE, "$FAKE_BROWSER_PACKAGE.BrowserActivity")
        val activityInfo =
            ActivityInfo().apply {
                packageName = browserComponent.packageName
                name = browserComponent.className
            }
        shadowPm.addOrUpdateActivity(activityInfo)
        val filter =
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
                addDataScheme("http")
            }
        shadowPm.addIntentFilterForActivity(browserComponent, filter)
    }

    private fun lockApp() {
        runBlocking { userPreferencesDataStore.setBiometricLockEnabled(true) }
        appLockManager.onConfigChanged(enabled = true, timeoutSeconds = 0)
        appLockManager.onProcessBackgrounded()
        appLockManager.onProcessForegrounded()
        assertEquals(AppLockState.Locked, appLockManager.lockState.value)
    }

    private fun awaitStartedActivity(
        activity: MainActivity,
        timeoutMs: Long = 3_000L,
    ): Intent? {
        val shadowActivity = Shadows.shadowOf(activity)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            drainMainLooper()
            shadowActivity.nextStartedActivity?.let { return it }
            Thread.sleep(20L)
        }
        drainMainLooper()
        return shadowActivity.nextStartedActivity
    }

    private fun drainMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun createFakeAuthRepository(): AuthRepository =
        Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthState" -> authStateFlow
                "getSignInCompletions" -> signInCompletionsFlow
                "toString" -> "FakeAuthRepository"
                "hashCode" -> 0
                "equals" -> false
                else -> throw UnsupportedOperationException("Unexpected AuthRepository call: ${method.name}")
            }
        } as AuthRepository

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

    private companion object {
        const val FAKE_BROWSER_PACKAGE = "com.example.browser"
    }
}
