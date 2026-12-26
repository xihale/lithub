package com.lithub.android.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.os.Looper
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.SnapSpec
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.di.DataModule
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.security.AppLockManager
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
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
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(DataModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class WidgetConfigReducedMotionTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @BindValue
    @JvmField
    val repository: LitHubRepository = createNoOpProxy(LitHubRepository::class.java)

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
            userPreferencesDataStore.setReducedMotionEnabled(false)
            userPreferencesDataStore.setBiometricLockEnabled(false)
            userPreferencesDataStore.setPrivacyScreenEnabled(false)
        }
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun tearDown() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test
    fun setWidgetConfigContent_enablesReducedMotion_whenSystemAnimatorScaleIsZero() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val widgetId = registerWidget(TestWidgetProvider::class.java)
        val provider = ComponentName(context, TestWidgetProvider::class.java)
        val intent =
            android.content
                .Intent(context, AppCompatActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(AppCompatActivity::class.java, intent).create()
        val activity = controller.get()
        val observedReducedMotion = AtomicBoolean(false)
        val observedColorSpecSnap = AtomicBoolean(false)
        val contentComposed = AtomicBoolean(false)

        activity.setWidgetConfigContent(
            userPreferencesDataStore = userPreferencesDataStore,
            appLockManager = appLockManager,
            expectedProvider = provider,
        ) { _, _ ->
            observedReducedMotion.set(LitHubTheme.reducedMotion)
            observedColorSpecSnap.set(LitHubMotion.colorSpec() is SnapSpec)
            contentComposed.set(true)
        }
        controller.start().resume().visible()

        waitForCondition { contentComposed.get() }

        assertTrue("Widget config content should compose when unlocked", contentComposed.get())
        assertTrue(
            "Widget config should enable LitHubTheme.reducedMotion when system animator scale is 0",
            observedReducedMotion.get(),
        )
        assertTrue(
            "Widget config color animations should snap when system animator scale is 0",
            observedColorSpecSnap.get(),
        )
    }

    @Test
    fun setWidgetConfigContent_keepsNormalMotion_whenSystemAndInAppReducedMotionDisabled() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val widgetId = registerWidget(TestWidgetProvider::class.java)
        val provider = ComponentName(context, TestWidgetProvider::class.java)
        val intent =
            android.content
                .Intent(context, AppCompatActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        val controller = Robolectric.buildActivity(AppCompatActivity::class.java, intent).create()
        val activity = controller.get()
        val observedReducedMotion = AtomicBoolean(true)
        val contentComposed = AtomicBoolean(false)

        activity.setWidgetConfigContent(
            userPreferencesDataStore = userPreferencesDataStore,
            appLockManager = appLockManager,
            expectedProvider = provider,
        ) { _, _ ->
            observedReducedMotion.set(LitHubTheme.reducedMotion)
            contentComposed.set(true)
        }
        controller.start().resume().visible()

        waitForCondition { contentComposed.get() }

        assertTrue("Widget config content should compose when unlocked", contentComposed.get())
        assertFalse(
            "Widget config should keep normal motion when both in-app toggle and system scale are normal",
            observedReducedMotion.get(),
        )
    }

    @Test
    fun widgetConfigScaffold_togglesPreviewThemeUnderReducedMotion() {
        var latestPreviewDark = false
        var colorSpecIsSnap = false

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                colorSpecIsSnap = LitHubMotion.colorSpec() is SnapSpec
                WidgetConfigScaffold(
                    title = "Configure Widget",
                    saveLabel = "Save",
                    isSaving = false,
                    initialPreviewDark = false,
                    onClose = {},
                    onSave = {},
                    previewContent = { previewDark ->
                        latestPreviewDark = previewDark
                        Text(if (previewDark) "Dark Preview" else "Light Preview")
                    },
                    content = {},
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue(colorSpecIsSnap)
        assertFalse(latestPreviewDark)

        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitForIdle()

        assertTrue(latestPreviewDark)
        composeRule.onNodeWithText("Dark Preview").assertExists()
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

    private fun waitForCondition(
        timeoutMs: Long = 3_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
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

    class TestWidgetProvider : AppWidgetProvider()
}
