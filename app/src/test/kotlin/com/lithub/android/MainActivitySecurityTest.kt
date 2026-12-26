package com.lithub.android

import android.app.Application
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.di.DataModule
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockState
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(DataModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class MainActivitySecurityTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    private val totalRepositoryCalls = AtomicInteger(0)
    private val observeUnreadCountCalls = AtomicInteger(0)
    private val pkceErrorCalls = CopyOnWriteArrayList<Pair<String?, String?>>()
    private val pkceCompleteCalls = CopyOnWriteArrayList<Pair<String, String>>()

    private val testUser =
        GitHubUser(
            login = "octocat",
            name = "The Octocat",
            avatarUrl = "https://avatars.githubusercontent.com/u/1",
        )
    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.SignedIn(testUser))

    @BindValue
    @JvmField
    val repository: LitHubRepository = createSpyRepository()

    @BindValue
    @JvmField
    val authRepository: AuthRepository =
        SpyAuthRepository(
            authStateFlow = authStateFlow,
            pkceErrorCalls = pkceErrorCalls,
            pkceCompleteCalls = pkceCompleteCalls,
            testUser = testUser,
        )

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
        totalRepositoryCalls.set(0)
        observeUnreadCountCalls.set(0)
        pkceErrorCalls.clear()
        pkceCompleteCalls.clear()
        authStateFlow.value = AuthState.SignedIn(testUser)
        appLockManager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        Shadows.shadowOf(keyguardManager).setIsDeviceSecure(true)
        runBlocking {
            userPreferencesDataStore.setPrivacyScreenEnabled(false)
            userPreferencesDataStore.setBiometricLockEnabled(false)
            userPreferencesDataStore.setOpenLinksInCustomTabs(false)
            userPreferencesDataStore.setReducedMotionEnabled(true)
        }
    }

    @After
    fun tearDown() {
        appLockManager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        runBlocking {
            userPreferencesDataStore.setPrivacyScreenEnabled(false)
            userPreferencesDataStore.setBiometricLockEnabled(false)
            userPreferencesDataStore.setOpenLinksInCustomTabs(true)
            userPreferencesDataStore.setReducedMotionEnabled(false)
        }
        // Fully drain the main looper after Activity destruction so Compose's singleton
        // AndroidUiDispatcher.Main clears its pending trampoline/frame dispatch flags before
        // Robolectric resets the Looper queue for subsequent tests.
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun mainActivity_whenLocked_performsZeroRepositoryReads_andDefersOAuthCallbackUntilUnlocked() {
        lockApp()

        val callbackIntent =
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("lithub://oauth/callback?error=access_denied&error_description=denied"),
            )
        val controller = Robolectric.buildActivity(MainActivity::class.java, callbackIntent).setup()
        try {
            val activity = controller.get()
            drainMainLooper()

            assertEquals(AppLockState.Locked, appLockManager.lockState.value)
            assertEquals(0, totalRepositoryCalls.get())
            assertEquals(0, observeUnreadCountCalls.get())
            assertTrue(pkceErrorCalls.isEmpty())

            appLockManager.unlock()
            waitForCondition { pkceErrorCalls.size == 1 && observeUnreadCountCalls.get() > 0 }

            assertEquals(listOf("access_denied" to "denied"), pkceErrorCalls.toList())
            assertTrue(observeUnreadCountCalls.get() > 0)
            assertNull(activity.intent.data)
        } finally {
            lockApp()
            drainMainLooper()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun mainActivity_whenLocked_defersExternalUrlOpenUntilUnlocked() {
        registerExternalBrowser("com.example.browser", "com.example.browser.BrowserActivity")
        authStateFlow.value = AuthState.SignedOut
        lockApp()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val activity = controller.get()
            drainMainLooper()

            val externalIntent =
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/octocat/hello-world/invitations"))
            controller.newIntent(externalIntent)
            drainMainLooper()

            assertEquals(AppLockState.Locked, appLockManager.lockState.value)
            assertEquals(0, totalRepositoryCalls.get())
            assertNull(Shadows.shadowOf(activity).nextStartedActivity)

            appLockManager.unlock()
            waitForCondition { Shadows.shadowOf(activity).peekNextStartedActivity() != null }

            val started = Shadows.shadowOf(activity).nextStartedActivity
            assertNotNull(started)
            assertEquals(Intent.ACTION_VIEW, started.action)
            assertEquals(Uri.parse("https://github.com/octocat/hello-world/invitations"), started.data)
            assertEquals("com.example.browser", started.`package`)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun mainActivity_whenLocked_defersOnNewIntentOAuthCallback_andReplaysOnceAfterUnlock() {
        authStateFlow.value = AuthState.SignedOut
        lockApp()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            drainMainLooper()

            val callbackIntent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("lithub://oauth/callback?code=test-code&state=test-state"),
                )
            controller.newIntent(callbackIntent)
            drainMainLooper()

            assertTrue(pkceCompleteCalls.isEmpty())
            assertEquals(0, totalRepositoryCalls.get())

            appLockManager.unlock()
            waitForCondition { pkceCompleteCalls.size == 1 }

            assertEquals(listOf("test-code" to "test-state"), pkceCompleteCalls.toList())

            // Relock and unlock again; deferred intent must not replay a second time.
            lockApp()
            drainMainLooper()
            assertEquals(AppLockState.Locked, appLockManager.lockState.value)

            appLockManager.unlock()
            drainMainLooper()
            assertEquals(1, pkceCompleteCalls.size)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun mainActivity_appliesAndClearsFlagSecure_fromPrivacyScreenEnabled() {
        runBlocking { userPreferencesDataStore.setPrivacyScreenEnabled(true) }
        lockApp()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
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
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun registerExternalBrowser(
        packageName: String,
        activityName: String,
    ) {
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val componentName = ComponentName(packageName, activityName)
        val filter =
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
            }
        shadowPm.addActivityIfNotPresent(componentName)
        shadowPm.addIntentFilterForActivity(componentName, filter)
    }

    private fun lockApp() {
        runBlocking { userPreferencesDataStore.setBiometricLockEnabled(true) }
        appLockManager.onConfigChanged(enabled = true, timeoutSeconds = 0)
        appLockManager.onProcessBackgrounded()
        appLockManager.onProcessForegrounded()
        assertEquals(AppLockState.Locked, appLockManager.lockState.value)
    }

    private fun drainMainLooper() {
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())
        repeat(64) {
            if (!shadowLooper.isIdle) {
                shadowLooper.runOneTask()
            } else {
                return
            }
        }
    }

    private fun waitForCondition(
        timeoutMs: Long = 3_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            drainMainLooper()
            Thread.sleep(20L)
        }
        drainMainLooper()
    }

    @Suppress("UNCHECKED_CAST")
    private fun createSpyRepository(): LitHubRepository {
        val unreadCountFlow: Flow<Int> = MutableStateFlow(0)
        return Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "toString" -> "SpyLitHubRepository"
                "hashCode" -> 0
                "equals" -> false
                "observeUnreadNotificationCount" -> {
                    totalRepositoryCalls.incrementAndGet()
                    observeUnreadCountCalls.incrementAndGet()
                    unreadCountFlow
                }

                else -> {
                    totalRepositoryCalls.incrementAndGet()
                    defaultSpyReturnValue(method.name, method.returnType)
                }
            }
        } as LitHubRepository
    }

    private fun defaultSpyReturnValue(
        methodName: String,
        returnType: Class<*>,
    ): Any? =
        when (returnType) {
            Flow::class.java -> emptyFlow<Any>()
            List::class.java -> emptyList<Any>()
            Set::class.java -> emptySet<Any>()
            Map::class.java -> emptyMap<Any, Any>()
            Boolean::class.javaPrimitiveType, Boolean::class.java -> false
            Int::class.javaPrimitiveType, Int::class.java -> 0
            Long::class.javaPrimitiveType, Long::class.java -> 0L
            Unit::class.java, Void.TYPE -> Unit
            else -> if (methodName.startsWith("getReceivedEvents")) emptyList<Any>() else null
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

    private class SpyAuthRepository(
        private val authStateFlow: MutableStateFlow<AuthState>,
        private val pkceErrorCalls: CopyOnWriteArrayList<Pair<String?, String?>>,
        private val pkceCompleteCalls: CopyOnWriteArrayList<Pair<String, String>>,
        private val testUser: GitHubUser,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> = authStateFlow.asStateFlow()
        override val configuredClientId: Flow<String> = MutableStateFlow("")

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

        override fun cancelDeviceFlow() = Unit

        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> {
            pkceCompleteCalls.add(code to state)
            return Result.success(AuthSession(user = testUser))
        }

        override suspend fun reportPkceCallbackError(
            error: String?,
            errorDescription: String?,
        ) {
            pkceErrorCalls.add(error to errorDescription)
        }

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.success(AuthSession(user = testUser))

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun signOut() = Unit
    }
}
