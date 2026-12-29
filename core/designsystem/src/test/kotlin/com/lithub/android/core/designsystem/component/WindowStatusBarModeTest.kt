package com.lithub.android.core.designsystem.component

import android.app.Activity
import android.app.Application
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
class WindowStatusBarModeTest {
    @Test
    @Config(sdk = [35], application = Application::class)
    fun `applyWindowStatusBarMode toggles cutout mode and insets controller on Android R+`() {
        val window = createTestWindow()

        applyWindowStatusBarMode(window, hideStatusBar = true)

        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
            window.attributes.layoutInDisplayCutoutMode,
        )
        assertEquals(
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
            WindowCompat.getInsetsController(window, window.decorView).systemBarsBehavior,
        )

        applyWindowStatusBarMode(window, hideStatusBar = false)

        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT,
            window.attributes.layoutInDisplayCutoutMode,
        )
        assertEquals(
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
            WindowCompat.getInsetsController(window, window.decorView).systemBarsBehavior,
        )
    }

    @Test
    @Config(sdk = [28], application = Application::class)
    fun `applyWindowStatusBarMode toggles short edges cutout mode on Android P`() {
        val window = createTestWindow()

        applyWindowStatusBarMode(window, hideStatusBar = true)

        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES,
            window.attributes.layoutInDisplayCutoutMode,
        )
        @Suppress("DEPRECATION")
        val hiddenVisibility = window.decorView.systemUiVisibility
        @Suppress("DEPRECATION")
        assertTrue((hiddenVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN) != 0)
        @Suppress("DEPRECATION")
        assertTrue((hiddenVisibility and View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY) != 0)

        applyWindowStatusBarMode(window, hideStatusBar = false)

        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT,
            window.attributes.layoutInDisplayCutoutMode,
        )
        @Suppress("DEPRECATION")
        val shownVisibility = window.decorView.systemUiVisibility
        @Suppress("DEPRECATION")
        assertEquals(0, shownVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN)
    }

    @Test
    @Config(sdk = [35], application = Application::class)
    fun `applyWindowStatusBarMode skips redundant window attributes assignment on Android R+`() {
        val window = createTestWindow()
        var attributeChanges = 0
        observeWindowAttributesChanged(window) { attributeChanges++ }

        applyWindowStatusBarMode(window, hideStatusBar = true)
        assertEquals(1, attributeChanges)

        // Repeating the same mode should not reassign window.attributes.
        applyWindowStatusBarMode(window, hideStatusBar = true)
        assertEquals(1, attributeChanges)

        // Switching back to default should reassign window.attributes once.
        applyWindowStatusBarMode(window, hideStatusBar = false)
        assertEquals(2, attributeChanges)

        // Repeating default mode should not reassign window.attributes.
        applyWindowStatusBarMode(window, hideStatusBar = false)
        assertEquals(2, attributeChanges)
    }

    @Test
    @Config(sdk = [28], application = Application::class)
    fun `applyWindowStatusBarMode skips redundant cutout attribute assignment on Android P`() {
        val window = createTestWindow()
        val observedCutoutModes = mutableListOf<Int>()
        observeWindowAttributesChanged(window) { attrs ->
            observedCutoutModes += attrs.layoutInDisplayCutoutMode
        }

        // First hide updates cutout mode (1) and sets FLAG_FULLSCREEN (2).
        applyWindowStatusBarMode(window, hideStatusBar = true)
        val countAfterFirstHide = observedCutoutModes.size
        assertTrue(countAfterFirstHide >= 1)
        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES,
            window.attributes.layoutInDisplayCutoutMode,
        )

        // Repeating hide must not trigger any additional window attribute update for cutout mode.
        val countBeforeRepeatHide = observedCutoutModes.size
        applyWindowStatusBarMode(window, hideStatusBar = true)
        val countAfterRepeatHide = observedCutoutModes.size
        // On API 28, WindowInsetsControllerCompat.hide(statusBars) calls window.addFlags(FLAG_FULLSCREEN)
        // which only dispatches if the flag actually changed, so repeated hide triggers zero attribute updates.
        assertEquals(countBeforeRepeatHide, countAfterRepeatHide)
    }

    private fun createTestWindow(): Window =
        Robolectric
            .buildActivity(Activity::class.java)
            .setup()
            .get()
            .window

    private fun observeWindowAttributesChanged(
        window: Window,
        onChanged: (WindowManager.LayoutParams) -> Unit,
    ) {
        val delegate = window.callback
        val proxy =
            Proxy.newProxyInstance(
                Window.Callback::class.java.classLoader,
                arrayOf(Window.Callback::class.java),
            ) { _, method, args ->
                if (method.name == "onWindowAttributesChanged" && args != null && args.isNotEmpty()) {
                    onChanged(args[0] as WindowManager.LayoutParams)
                }
                if (delegate != null) {
                    method.invoke(delegate, *(args ?: emptyArray()))
                } else {
                    defaultReturnValue(method.returnType)
                }
            } as Window.Callback
        window.callback = proxy
    }

    private fun defaultReturnValue(returnType: Class<*>): Any? =
        when (returnType) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Float::class.javaPrimitiveType -> 0f
            Double::class.javaPrimitiveType -> 0.0
            else -> null
        }
}
