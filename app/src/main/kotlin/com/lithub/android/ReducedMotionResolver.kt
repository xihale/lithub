package com.lithub.android

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal fun isSystemAnimatorScaleDisabled(animatorDurationScale: Float): Boolean =
    animatorDurationScale.isFinite() && animatorDurationScale <= 0f

internal fun resolveEffectiveReducedMotion(
    inAppReducedMotion: Boolean,
    systemAnimatorScaleZero: Boolean,
): Boolean = inAppReducedMotion || systemAnimatorScaleZero

internal fun readSystemAnimatorScaleZero(contentResolver: ContentResolver): Boolean {
    val scale =
        runCatching {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
    return isSystemAnimatorScaleDisabled(scale)
}

@Composable
internal fun rememberSystemAnimatorScaleZero(
    readAnimatorScaleZero: (ContentResolver) -> Boolean = ::readSystemAnimatorScaleZero,
): Boolean {
    val context = LocalContext.current
    val contentResolver = context.contentResolver
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentReadAnimatorScaleZero by rememberUpdatedState(readAnimatorScaleZero)
    var systemAnimatorScaleZero by remember(contentResolver) {
        mutableStateOf(currentReadAnimatorScaleZero(contentResolver))
    }

    DisposableEffect(contentResolver, lifecycleOwner) {
        val refresh = {
            systemAnimatorScaleZero = currentReadAnimatorScaleZero(contentResolver)
        }
        val contentObserver =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    refresh()
                }
            }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        if (uri != null) {
            runCatching {
                contentResolver.registerContentObserver(uri, false, contentObserver)
            }.getOrElse { }
        }
        var skipInitialResume = true
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    if (skipInitialResume) {
                        skipInitialResume = false
                    } else {
                        refresh()
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching {
                contentResolver.unregisterContentObserver(contentObserver)
            }.getOrElse { }
        }
    }

    return systemAnimatorScaleZero
}
