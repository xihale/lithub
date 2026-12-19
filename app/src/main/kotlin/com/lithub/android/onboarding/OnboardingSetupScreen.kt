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
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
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
import com.lithub.android.profile.settings.SYNC_INTERVAL_STOPS
import com.lithub.android.profile.settings.SettingsGroupCard
import com.lithub.android.profile.settings.SettingsGroupLabel
import com.lithub.android.profile.settings.SettingsMagneticDurationSliderRow
import com.lithub.android.profile.settings.nearestSyncIntervalIndex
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
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var permissionStatus by remember {
        mutableStateOf(OnboardingPermissionHelper.queryStatus(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    var notificationDenyTick by remember { mutableIntStateOf(0) }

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

                LitHubMark()

                Spacer(modifier = Modifier.height(16.dp))

                Column(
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
                Column(modifier = Modifier.fillMaxWidth()) {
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
                Column(modifier = Modifier.fillMaxWidth()) {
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
                                val committedIntervalIndex = remember(uiState.backgroundSyncIntervalMinutes) {
                                    nearestSyncIntervalIndex(uiState.backgroundSyncIntervalMinutes)
                                }
                                SettingsMagneticDurationSliderRow(
                                    title = stringResource(R.string.onboarding_bg_sync_interval_label),
                                    stops = SYNC_INTERVAL_STOPS,
                                    committedIndex = committedIntervalIndex,
                                    onCommitIndex = { index ->
                                        viewModel.setBackgroundSyncIntervalMinutes(SYNC_INTERVAL_STOPS[index].minutes)
                                    },
                                    accessibilityLabel = stringResource(R.string.onboarding_bg_sync_interval_label),
                                )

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
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                    .background(MaterialTheme.colorScheme.background),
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
                    OnboardingPrimaryButton(
                        anyConfigured = anyConfigured,
                        isSaving = uiState.isSaving,
                        reducedMotion = reducedMotion,
                        onClick = {
                            haptics.confirm()
                            viewModel.completeSetup(
                                supportsBiometricLock = permissionStatus.supportsBiometricLock,
                            )
                        },
                    )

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

@Composable
private fun OnboardingPrimaryButton(
    anyConfigured: Boolean,
    isSaving: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (anyConfigured) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-cta-container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (anyConfigured) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "onboarding-cta-content",
    )

    Button(
        onClick = onClick,
        enabled = !isSaving,
        interactionSource = interactionSource,
        shape = LitHubControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor,
            disabledContentColor = contentColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .lithubPressScale(interactionSource, pressedScale = 0.98f),
    ) {
        AnimatedContent(
            targetState = anyConfigured,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                } else {
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(130, easing = LitHubMotion.EmphasizedDecelerateEasing)),
                        initialContentExit = fadeOut(tween(80, easing = LitHubMotion.EmphasizedAccelerateEasing)),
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

private fun onboardingExpandEnter(reducedMotion: Boolean): EnterTransition =
    if (reducedMotion) {
        fadeIn(tween(100))
    } else {
        fadeIn(tween(durationMillis = 150, easing = LitHubMotion.EmphasizedDecelerateEasing)) +
            expandVertically(
                animationSpec = spring(dampingRatio = 1f, stiffness = 900f),
                expandFrom = Alignment.Top,
            )
    }

private fun onboardingCollapseExit(reducedMotion: Boolean): ExitTransition =
    if (reducedMotion) {
        fadeOut(tween(80))
    } else {
        fadeOut(tween(durationMillis = 90, easing = LitHubMotion.EmphasizedAccelerateEasing)) +
            shrinkVertically(
                animationSpec = spring(dampingRatio = 1f, stiffness = 1100f),
                shrinkTowards = Alignment.Top,
            )
    }

@Composable
private fun OnboardingIconBadge(
    icon: ImageVector,
    isGranted: Boolean,
    reducedMotion: Boolean,
    denyTick: Int,
) {
    val density = LocalDensity.current
    val cornerRadiusPx = remember(density) { with(density) { 11.dp.toPx() } }
    val shakeAmpPx = remember(density) { with(density) { 4.dp.toPx() } }

    val iconScale = remember { Animatable(1f) }
    val shakeOffsetPx = remember { Animatable(0f) }
    var previousGranted by remember { mutableStateOf(isGranted) }

    LaunchedEffect(isGranted, reducedMotion) {
        if (!reducedMotion && !previousGranted && isGranted) {
            iconScale.snapTo(0.90f)
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 750f),
            )
        }
        previousGranted = isGranted
    }

    LaunchedEffect(denyTick, reducedMotion) {
        if (!reducedMotion && denyTick > 0) {
            shakeOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 220
                    0f at 0
                    -shakeAmpPx at 40
                    shakeAmpPx * 0.75f at 95
                    -shakeAmpPx * 0.4f at 145
                    0f at 220
                },
            )
        }
    }

    val containerColorState = animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 160, easing = LitHubMotion.EmphasizedEasing),
        label = "onboarding-icon-bg",
    )
    val iconTintState = animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 160, easing = LitHubMotion.EmphasizedEasing),
        label = "onboarding-icon-tint",
    )
    val iconPainter = rememberVectorPainter(icon)
    val iconTintProducer = remember(iconTintState) { ColorProducer { iconTintState.value } }

    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = iconScale.value
                scaleY = iconScale.value
                translationX = shakeOffsetPx.value
            }
            .drawBehind {
                drawRoundRect(
                    color = containerColorState.value,
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = iconPainter,
            contentDescription = null,
            tint = iconTintProducer,
            modifier = Modifier.size(20.dp),
        )
    }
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
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .lithubPressScale(interactionSource, pressedScale = 0.99f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                role = Role.Switch,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingIconBadge(
            icon = icon,
            isGranted = isGranted,
            reducedMotion = reducedMotion,
            denyTick = denyTick,
        )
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
