package com.lithub.android.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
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
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class WidgetConfigStateRestorationTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    val repository: LitHubRepository = createRepositoryStub()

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
        appLockManager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        appLockManager.unlock()
        runBlocking {
            userPreferencesDataStore.setReducedMotionEnabled(true)
            userPreferencesDataStore.setBiometricLockEnabled(false)
            userPreferencesDataStore.setPrivacyScreenEnabled(false)
        }
    }

    @After
    fun tearDown() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun trackedWidgetConfigActivity_preservesHubPresetAndUserEditsAcrossRecreation() {
        val widgetId = registerWidget(TrackedItemsWidgetReceiver::class.java, widgetId = 501)
        runBlocking {
            userPreferencesDataStore.savePendingTrackedWidgetPreset(
                filter = TrackedFilter.AUTHORED,
                kind = TrackedItemKind.ISSUE,
            )
        }
        val intent =
            Intent(context, TrackedWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        val controller = Robolectric.buildActivity(TrackedWidgetConfigActivity::class.java, intent).setup()
        try {
            composeRule.waitUntil(timeoutMillis = 3_000L) {
                composeRule
                    .onAllNodes(hasText("4×2 · Pre-filled from Widgets Hub"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("4×2 · Pre-filled from Widgets Hub").assertIsDisplayed()

            composeRule.onNodeWithText("Maintained").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000L) {
                composeRule
                    .onAllNodes(hasText("xihale/lithub"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("xihale/lithub").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("1 selected").assertIsDisplayed()

            controller.recreate()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("4×2 · Pre-filled from Widgets Hub").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("1 selected").performScrollTo().assertIsDisplayed()
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun widgetConfigActivity_preservesManualInputAcrossRecreationWithoutDataStoreOverwrite() {
        val widgetId = registerWidget(RepoSpotlightWidgetReceiver::class.java, widgetId = 502)
        runBlocking {
            userPreferencesDataStore.setWidgetRepo(widgetId, "saved/repo")
        }
        val intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        val controller = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup()
        try {
            composeRule.waitUntil(timeoutMillis = 3_000L) {
                composeRule
                    .onAllNodes(hasText("saved/repo"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("saved/repo").assertIsDisplayed()

            val field = composeRule.onNode(hasSetTextAction())
            field.performScrollTo().performTextClearance()
            field.performTextInput("xihale/lithub")
            composeRule.waitForIdle()

            controller.recreate()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
        } finally {
            controller.destroy()
        }
    }

    private fun registerWidget(
        providerClass: Class<out AppWidgetProvider>,
        widgetId: Int,
    ): Int {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowManager = Shadows.shadowOf(appWidgetManager)
        val info =
            AppWidgetProviderInfo().apply {
                provider = ComponentName(context, providerClass)
            }
        shadowManager.addInstalledProvider(info)
        shadowManager.addBoundWidget(widgetId, info)
        return widgetId
    }

    private fun createRepositoryStub(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when {
                method.name == "observeAllRepos" || method.name == "observePinnedRepoIds" -> emptyFlow<Any>()
                method.name.startsWith("fetchMaintainedRepos") ->
                    listOf(
                        RepoSummary(
                            id = "1",
                            owner = "xihale",
                            name = "lithub",
                            description = "LitHub Android client",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFF,
                            starsCount = 10,
                            forksCount = 2,
                            openIssuesCount = 1,
                            openPrsCount = 0,
                            defaultBranch = "main",
                            readmePreview = "",
                        ),
                    )
                else -> defaultValue(method.returnType)
            }
        } as LitHubRepository

    private fun <T> createNoOpProxy(clazz: Class<T>): T =
        clazz.cast(
            Proxy.newProxyInstance(clazz.classLoader, arrayOf(clazz)) { _, method, _ ->
                defaultValue(method.returnType)
            },
        )!!

    private fun defaultValue(returnType: Class<*>): Any? =
        when (returnType) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Float::class.javaPrimitiveType -> 0f
            Double::class.javaPrimitiveType -> 0.0
            else -> null
        }
}
