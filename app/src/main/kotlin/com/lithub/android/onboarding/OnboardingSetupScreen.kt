package com.lithub.android.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.R
import com.lithub.android.auth.LitHubMark
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.lithubPressScale
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.profile.settings.SettingsGroupCard
import com.lithub.android.profile.settings.SettingsGroupLabel
import com.lithub.android.profile.settings.SettingsSegmentedRow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingSetupScreen(
    modifier: Modifier = Modifier,
    viewModel: OnboardingSetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberLitHubHaptics()
    val reducedMotion = LitHubTheme.reducedMotion
    val density = LocalDensity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var permissionStatus by remember {
        mutableStateOf(OnboardingPermissionHelper.queryStatus(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    var hasPlayedEntrance by rememberSaveable { mutableStateOf(false) }
    var notificationDenyTick by remember { mutableIntStateOf(0) }

    val entranceTimeline = remember {
        Animatable(if (reducedMotion || hasPlayedEntrance) 1f else 0f)
    }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            entranceTimeline.snapTo(1f)
            hasPlayedEntrance = true
        } else if (!hasPlayedEntrance) {
            hasPlayedEntrance = true
            entranceTimeline.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = LinearEasing),
            )
        }
    }

    val notificationDeniedHint = stringResource(R.string.onboarding_notifications_denied_hint)
    val notificationManageInSettingsHint =
        stringResource(R.string.onboarding_notifications_manage_in_settings)
    val batteryManageInSettingsHint =
        stringResource(R.string.onboarding_battery_manage_in_settings)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionStatus = OnboardingPermissionHelper.queryStatus(context)
        if (granted) {
            haptics.confirm()
            if (!permissionStatus.notificationsGranted) {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        } else {
            haptics.reject()
            notificationDenyTick++
            coroutineScope.launch {
                snackbarHostState.showSnackbar(notificationDeniedHint)
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionStatus = OnboardingPermissionHelper.queryStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleNotificationToggle: (Boolean) -> Unit = { checked ->
        if (checked) {
            haptics.toggleOn()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasRuntime = OnboardingPermissionHelper.hasRuntimeNotificationPermission(context)
                if (!hasRuntime) {
                    val activity = OnboardingPermissionHelper.findActivity(context)
                    val shouldShowRationale = activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                            activity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                    if (hasRequestedNotificationOnce && !shouldShowRationale) {
                        OnboardingPermissionHelper.openNotificationSettings(context)
                    } else {
                        hasRequestedNotificationOnce = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else if (!permissionStatus.notificationsGranted) {
                    OnboardingPermissionHelper.openNotificationSettings(context)
                }
            } else if (!permissionStatus.notificationsGranted) {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        } else {
            haptics.toggleOff()
            if (permissionStatus.notificationsGranted) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(notificationManageInSettingsHint)
                }
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        }
    }

    val handlePromotedToggle: (Boolean) -> Unit = { checked ->
        if (checked) haptics.toggleOn() else haptics.toggleOff()
        val opened = OnboardingPermissionHelper.openPromotedNotificationSettings(context)
        if (!opened) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(notificationManageInSettingsHint)
            }
        }
    }

    val handleBatteryToggle: (Boolean) -> Unit = { checked ->
        if (checked) {
            haptics.toggleOn()
            OnboardingPermissionHelper.requestIgnoreBatteryOptimizations(context)
        } else {
            haptics.toggleOff()
            if (permissionStatus.ignoringBatteryOptimizations) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(batteryManageInSettingsHint)
                }
                OnboardingPermissionHelper.openBatteryOptimizationSettings(context)
            }
        }
    }

    val anyConfigured = permissionStatus.notificationsGranted ||
        uiState.backgroundSyncEnabled ||
        (permissionStatus.supportsBiometricLock && uiState.biometricLockEnabled)

    val primaryButtonContainer by animateColorAsState(
        targetValue = if (anyConfigured) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-cta-container",
    )
    val primaryButtonContent by animateColorAsState(
        targetValue = if (anyConfigured) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-cta-content",
    )
    val ctaInteractionSource = remember { MutableInteractionSource() }
    val maxSlidePx = with(density) { 16.dp.toPx() }
    val footerSlidePx = with(density) { 20.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(36.dp))

                LitHubMark(
                    modifier = Modifier.graphicsLayer {
                        val p = stageProgress(entranceTimeline.value, 0.00f, 0.50f)
                        alpha = p
                        val s = 0.86f + 0.14f * p
                        scaleX = s
                        scaleY = s
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.graphicsLayer {
                        val p = stageProgress(entranceTimeline.value, 0.10f, 0.58f)
                        alpha = p
                        translationY = (1f - p) * maxSlidePx * 0.85f
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.onboarding_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Notifications section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = stageProgress(entranceTimeline.value, 0.20f, 0.68f)
                            alpha = p
                            translationY = (1f - p) * maxSlidePx
                        },
                ) {
                    SettingsGroupLabel(
                        title = stringResource(R.string.onboarding_section_notifications),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SettingsGroupCard {
                        OnboardingPermissionRow(
                            icon = if (permissionStatus.notificationsGranted) {
                                LitHubIcons.NotificationsNone
                            } else {
                                LitHubIcons.NotificationsOff
                            },
                            title = stringResource(R.string.onboarding_notifications_title),
                            subtitle = stringResource(R.string.onboarding_notifications_subtitle),
                            isGranted = permissionStatus.notificationsGranted,
                            checked = permissionStatus.notificationsGranted,
                            onCheckedChange = handleNotificationToggle,
                            enabled = !uiState.isSaving,
                            denyTick = notificationDenyTick,
                        )

                        AnimatedVisibility(
                            visible = permissionStatus.supportsPromotedNotifications &&
                                permissionStatus.notificationsGranted,
                            enter = onboardingExpandEnter(reducedMotion),
                            exit = onboardingCollapseExit(reducedMotion),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                OnboardingPermissionRow(
                                    icon = LitHubIcons.Sync,
                                    title = stringResource(R.string.onboarding_live_updates_title),
                                    subtitle = stringResource(R.string.onboarding_live_updates_subtitle),
                                    isGranted = permissionStatus.promotedNotificationsGranted,
                                    checked = permissionStatus.promotedNotificationsGranted,
                                    onCheckedChange = handlePromotedToggle,
                                    enabled = !uiState.isSaving,
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = permissionStatus.promotedNotificationsUnavailableOnRom &&
                                permissionStatus.notificationsGranted,
                            enter = onboardingExpandEnter(reducedMotion),
                            exit = onboardingCollapseExit(reducedMotion),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                Text(
                                    text = stringResource(R.string.onboarding_live_updates_unavailable),
                                    style = LitHubMetaTextStyle,
                                    color = LitHubTheme.extendedColors.textTertiary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }

                // Background refresh section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = stageProgress(entranceTimeline.value, 0.32f, 0.80f)
                            alpha = p
                            translationY = (1f - p) * maxSlidePx
                        },
                ) {
                    SettingsGroupLabel(
                        title = stringResource(R.string.onboarding_section_background),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SettingsGroupCard {
                        OnboardingPermissionRow(
                            icon = LitHubIcons.Schedule,
                            title = stringResource(R.string.onboarding_bg_sync_title),
                            subtitle = stringResource(R.string.onboarding_bg_sync_subtitle),
                            isGranted = uiState.backgroundSyncEnabled,
                            checked = uiState.backgroundSyncEnabled,
                            onCheckedChange = { checked ->
                                if (checked) haptics.toggleOn() else haptics.toggleOff()
                                viewModel.setBackgroundSyncEnabled(checked)
                            },
                            enabled = !uiState.isSaving,
                        )

                        AnimatedVisibility(
                            visible = uiState.backgroundSyncEnabled,
                            enter = onboardingExpandEnter(reducedMotion),
                            exit = onboardingCollapseExit(reducedMotion),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.onboarding_bg_sync_interval_label),
                                        style = LitHubMetaTextStyle,
                                        color = LitHubTheme.extendedColors.textTertiary,
                                    )
                                    SettingsSegmentedRow(
                                        options = listOf(
                                            15 to stringResource(R.string.onboarding_interval_15m),
                                            30 to stringResource(R.string.onboarding_interval_30m),
                                            60 to stringResource(R.string.onboarding_interval_60m),
                                        ),
                                        selected = uiState.backgroundSyncIntervalMinutes,
                                        onSelect = { minutes ->
                                            haptics.segmentTick()
                                            viewModel.setBackgroundSyncIntervalMinutes(minutes)
                                        },
                                    )
                                }

                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

                                OnboardingPermissionRow(
                                    icon = LitHubIcons.Settings,
                                    title = stringResource(R.string.onboarding_battery_title),
                                    subtitle = stringResource(R.string.onboarding_battery_subtitle),
                                    isGranted = permissionStatus.ignoringBatteryOptimizations,
                                    checked = permissionStatus.ignoringBatteryOptimizations,
                                    onCheckedChange = handleBatteryToggle,
                                    enabled = !uiState.isSaving,
                                )
                            }
                        }
                    }
                }

                // Optional privacy & security section
                if (permissionStatus.supportsBiometricLock) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val p = stageProgress(entranceTimeline.value, 0.44f, 0.92f)
                                alpha = p
                                translationY = (1f - p) * maxSlidePx
                            },
                    ) {
                        SettingsGroupLabel(
                            title = stringResource(R.string.onboarding_section_privacy),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingsGroupCard {
                            OnboardingPermissionRow(
                                icon = LitHubIcons.Key,
                                title = stringResource(R.string.onboarding_biometric_title),
                                subtitle = stringResource(R.string.onboarding_biometric_subtitle),
                                isGranted = uiState.biometricLockEnabled,
                                checked = uiState.biometricLockEnabled,
                                onCheckedChange = { checked ->
                                    if (checked) haptics.toggleOn() else haptics.toggleOff()
                                    viewModel.setBiometricLockEnabled(checked)
                                },
                                enabled = !uiState.isSaving,
                            )
                        }
                    }
                }
            }

            // Bottom action bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .graphicsLayer {
                        val p = stageProgress(entranceTimeline.value, 0.24f, 0.72f)
                        alpha = p
                        translationY = (1f - p) * footerSlidePx
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LitHubHairlineDivider()
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            viewModel.completeSetup(
                                supportsBiometricLock = permissionStatus.supportsBiometricLock,
                            )
                        },
                        enabled = !uiState.isSaving,
                        interactionSource = ctaInteractionSource,
                        shape = LitHubControlShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryButtonContainer,
                            contentColor = primaryButtonContent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .lithubPressScale(ctaInteractionSource, pressedScale = 0.975f),
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = primaryButtonContent,
                            )
                        } else {
                            AnimatedContent(
                                targetState = anyConfigured,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                                    } else {
                                        ContentTransform(
                                            targetContentEnter = fadeIn(LitHubMotion.FastFloatEffectsSpec) +
                                                scaleIn(
                                                    initialScale = 0.94f,
                                                    animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                                ),
                                            initialContentExit = fadeOut(LitHubMotion.ExitFloatEffectsSpec) +
                                                scaleOut(
                                                    targetScale = 0.94f,
                                                    animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                                ),
                                            sizeTransform = null,
                                        )
                                    }
                                },
                                label = "onboarding-cta-label",
                            ) { configured ->
                                Text(
                                    text = stringResource(
                                        if (configured) {
                                            R.string.onboarding_action_finish
                                        } else {
                                            R.string.onboarding_action_get_started
                                        },
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            haptics.toggleOff()
                            viewModel.skipSetup()
                        },
                        enabled = !uiState.isSaving,
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_action_skip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 112.dp, start = 16.dp, end = 16.dp),
        )
    }
}

private fun stageProgress(timeline: Float, start: Float, end: Float): Float {
    val raw = ((timeline - start) / (end - start)).coerceIn(0f, 1f)
    return LitHubMotion.EmphasizedDecelerateEasing.transform(raw)
}

private fun onboardingExpandEnter(reducedMotion: Boolean): EnterTransition =
    if (reducedMotion) {
        fadeIn(tween(100))
    } else {
        fadeIn(tween(durationMillis = 160, delayMillis = 30, easing = LitHubMotion.EmphasizedDecelerateEasing)) +
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 920f),
                initialOffsetY = { -it / 6 },
            ) +
            expandVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 920f),
                expandFrom = Alignment.Top,
            )
    }

private fun onboardingCollapseExit(reducedMotion: Boolean): ExitTransition =
    if (reducedMotion) {
        fadeOut(tween(80))
    } else {
        fadeOut(tween(durationMillis = 90, easing = LitHubMotion.EmphasizedAccelerateEasing)) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 110, easing = LitHubMotion.EmphasizedAccelerateEasing),
                targetOffsetY = { -it / 8 },
            ) +
            shrinkVertically(
                animationSpec = spring(dampingRatio = 0.94f, stiffness = 1100f),
                shrinkTowards = Alignment.Top,
            )
    }

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    denyTick: Int = 0,
) {
    val extended = LitHubTheme.extendedColors
    val reducedMotion = LitHubTheme.reducedMotion
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }

    val iconScale = remember { Animatable(1f) }
    val shakeOffsetPx = remember { Animatable(0f) }
    var previousGranted by remember { mutableStateOf(isGranted) }

    LaunchedEffect(isGranted, reducedMotion) {
        if (!reducedMotion && !previousGranted && isGranted) {
            iconScale.snapTo(0.86f)
            iconScale.animateTo(
                targetValue = 1.14f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 1400f),
            )
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 1100f),
            )
        }
        previousGranted = isGranted
    }

    LaunchedEffect(denyTick, reducedMotion) {
        if (!reducedMotion && denyTick > 0) {
            val amp = with(density) { 5.dp.toPx() }
            shakeOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 260
                    0f at 0
                    -amp at 45
                    amp * 0.85f at 105
                    -amp * 0.5f at 165
                    amp * 0.25f at 215
                    0f at 260
                },
            )
        }
    }

    val iconTint: Color by animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-icon-tint",
    )
    val iconContainer: Color by animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-icon-bg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .lithubPressScale(interactionSource, pressedScale = 0.985f)
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                role = Role.Switch,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                    translationX = shakeOffsetPx.value
                },
            shape = RoundedCornerShape(11.dp),
            color = iconContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                        } else {
                            ContentTransform(
                                targetContentEnter = fadeIn(LitHubMotion.FastFloatEffectsSpec) +
                                    scaleIn(
                                        initialScale = 0.78f,
                                        animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                    ),
                                initialContentExit = fadeOut(LitHubMotion.ExitFloatEffectsSpec) +
                                    scaleOut(
                                        targetScale = 0.78f,
                                        animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                    ),
                                sizeTransform = null,
                            )
                        }
                    },
                    label = "onboarding-row-icon",
                ) { currentIcon ->
                    Icon(
                        imageVector = currentIcon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
        )
    }
}
