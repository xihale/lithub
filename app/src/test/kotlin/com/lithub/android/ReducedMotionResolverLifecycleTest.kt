package com.lithub.android

import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReducedMotionResolverLifecycleTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class FakeLifecycleOwner(
        initialState: Lifecycle.State = Lifecycle.State.RESUMED,
    ) : LifecycleOwner {
        val registry: LifecycleRegistry =
            LifecycleRegistry.createUnsafe(this).apply {
                currentState = initialState
            }

        override val lifecycle: Lifecycle
            get() = registry
    }

    @Test
    fun rememberSystemAnimatorScaleZero_readsOnceOnEntryAndRefreshesOnObserverAndResume() {
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var animatorScaleZero = false
        var readCount = 0
        var latestValue = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                latestValue =
                    rememberSystemAnimatorScaleZero(
                        readAnimatorScaleZero = {
                            readCount++
                            animatorScaleZero
                        },
                    )
            }
        }
        composeRule.waitForIdle()
        assertEquals(1, readCount)
        assertFalse(latestValue)

        // ContentObserver notification should refresh immediately.
        animatorScaleZero = true
        val app = ApplicationProvider.getApplicationContext<Application>()
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        composeRule.runOnIdle {
            shadowOf(app.contentResolver)
                .getContentObservers(uri)
                .forEach { observer -> observer.onChange(false) }
        }
        composeRule.waitForIdle()
        assertEquals(2, readCount)
        assertTrue(latestValue)

        // Subsequent ON_RESUME should refresh once.
        animatorScaleZero = false
        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(3, readCount)
        assertFalse(latestValue)
    }
}
