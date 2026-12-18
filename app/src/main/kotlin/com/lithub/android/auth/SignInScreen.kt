package com.lithub.android.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.BuildConfig
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import kotlinx.coroutines.delay

private enum class ClientIdSheetIntent {
    DEVICE_FLOW,
    PKCE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignInScreen(
    isAddingAccount: Boolean = false,
    onCancelAddAccount: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    var showMoreOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showPatSheet by rememberSaveable { mutableStateOf(false) }
    var useEnterpriseServer by rememberSaveable { mutableStateOf(false) }
    var enterpriseHost by rememberSaveable { mutableStateOf("") }
    var enterpriseToken by remember { mutableStateOf("") }
    var enterpriseTokenVisible by remember { mutableStateOf(false) }
    var clientIdSheetIntent by remember { mutableStateOf<ClientIdSheetIntent?>(null) }

    val effectiveClientId = uiState.configuredClientId.ifBlank { BuildConfig.GITHUB_CLIENT_ID }

    if (isAddingAccount) {
        BackHandler {
            viewModel.cancelDeviceFlow()
            onCancelAddAccount()
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        if (isAddingAccount) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        viewModel.cancelDeviceFlow()
                        onCancelAddAccount()
                    },
                ) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
                        contentDescription = "Cancel",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "Add account",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier.widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LitHubMark()

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "LitHub",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "A quiet GitHub client",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(36.dp))

                AnimatedContent(
                    targetState = uiState.authState,
                    transitionSpec = {
                        LitHubMotion.skeletonToContentTransform()
                    },
                    contentKey = { state ->
                        when (state) {
                            is AuthState.AwaitingDeviceApproval -> "device"
                            AuthState.RequestingCode, AuthState.SigningIn -> "loading"
                            else -> "idle"
                        }
                    },
                    label = "sign-in-state",
                ) { authState ->
                    when (authState) {
                        is AuthState.AwaitingDeviceApproval -> {
                            DeviceApprovalCard(
                                state = authState,
                                onCopyCode = {
                                    copyToClipboard(context, authState.userCode)
                                },
                                onOpenGitHub = {
                                    if (!launchUrlInCustomTabs(context, authState.verificationUri)) {
                                        viewModel.showMessage("No browser found")
                                    }
                                },
                                onCancel = viewModel::cancelDeviceFlow,
                            )
                        }

                        AuthState.RequestingCode, AuthState.SigningIn -> {
                            val label = if (authState == AuthState.RequestingCode) {
                                "Connecting…"
                            } else {
                                "Signing in…"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.size(12.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        AuthState.SignedOut,
                        AuthState.Restoring,
                        is AuthState.SignedIn,
                        is AuthState.Error,
                        -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (authState is AuthState.Error) {
                                    val extended = LitHubTheme.extendedColors
                                    val isSessionExpired = authState.message.contains("expired", ignoreCase = true) ||
                                        authState.message.contains("session", ignoreCase = true) ||
                                        authState.message.contains("sign in again", ignoreCase = true) ||
                                        authState.message.contains("401", ignoreCase = true)
                                    val bannerAccent = if (isSessionExpired) extended.amber else MaterialTheme.colorScheme.error
                                    val bannerBg = if (isSessionExpired) {
                                        extended.amberContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = bannerBg,
                                        border = BorderStroke(0.5.dp, bannerAccent.copy(alpha = 0.35f)),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = LitHubIcons.ErrorOutline,
                                                contentDescription = null,
                                                tint = bannerAccent,
                                                modifier = Modifier
                                                    .padding(top = 1.dp)
                                                    .size(18.dp),
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = if (isSessionExpired) "Session expired" else "Sign-in needed",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = authState.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (effectiveClientId.isNotBlank()) {
                                            viewModel.startDeviceFlow()
                                        } else {
                                            clientIdSheetIntent = ClientIdSheetIntent.DEVICE_FLOW
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = "Sign in with GitHub",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                    )
                                }

                                OutlinedButton(
                                    onClick = { useEnterpriseServer = !useEnterpriseServer },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        width = 0.5.dp,
                                        color = if (useEnterpriseServer) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            LitHubTheme.extendedColors.cardBorder
                                        },
                                    ),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Business,
                                        contentDescription = null,
                                        tint = if (useEnterpriseServer) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        text = if (useEnterpriseServer) "Hide Enterprise Server" else "Enterprise Server",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        color = if (useEnterpriseServer) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }

                                AnimatedVisibility(
                                    visible = useEnterpriseServer,
                                    enter = LitHubMotion.expandEnter(),
                                    exit = LitHubMotion.collapseExit(),
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = LitHubTheme.extendedColors.cardSurface,
                                        border = BorderStroke(0.5.dp, LitHubTheme.extendedColors.cardBorder),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = "GitHub Enterprise Server",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            OutlinedTextField(
                                                value = enterpriseHost,
                                                onValueChange = { enterpriseHost = it },
                                                label = { Text("Server host") },
                                                placeholder = { Text("github.company.com") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Uri,
                                                    autoCorrectEnabled = false,
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            OutlinedTextField(
                                                value = enterpriseToken,
                                                onValueChange = { enterpriseToken = it },
                                                label = { Text("Personal Access Token") },
                                                placeholder = { Text("ghp_... or github_pat_...") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    autoCorrectEnabled = false,
                                                ),
                                                visualTransformation = if (enterpriseTokenVisible) {
                                                    VisualTransformation.None
                                                } else {
                                                    PasswordVisualTransformation()
                                                },
                                                trailingIcon = {
                                                    IconButton(onClick = { enterpriseTokenVisible = !enterpriseTokenVisible }) {
                                                        Icon(
                                                            imageVector = if (enterpriseTokenVisible) {
                                                                LitHubIcons.VisibilityOff
                                                            } else {
                                                                LitHubIcons.Visibility
                                                            },
                                                            contentDescription = if (enterpriseTokenVisible) {
                                                                "Hide token"
                                                            } else {
                                                                "Show token"
                                                            },
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            Button(
                                                onClick = {
                                                    viewModel.signInWithEnterprisePat(
                                                        host = enterpriseHost.trim(),
                                                        token = enterpriseToken.trim(),
                                                    )
                                                },
                                                enabled = enterpriseHost.isNotBlank() && enterpriseToken.isNotBlank(),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(44.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
                                            ) {
                                                Text(
                                                    text = "Sign in to Enterprise",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1.25f))

            TextButton(
                onClick = { showMoreOptionsSheet = true },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                Text(
                    text = "More options",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }

    if (showMoreOptionsSheet) {
        MoreSignInOptionsSheet(
            onDismiss = { showMoreOptionsSheet = false },
            onBrowserPkce = {
                showMoreOptionsSheet = false
                if (effectiveClientId.isNotBlank()) {
                    viewModel.launchPkceAuth { uri ->
                        if (!launchUrlInCustomTabs(context, uri)) {
                            viewModel.showMessage("No browser found")
                        }
                    }
                } else {
                    clientIdSheetIntent = ClientIdSheetIntent.PKCE
                }
            },
            onPersonalAccessToken = {
                showMoreOptionsSheet = false
                showPatSheet = true
            },
            onEnterpriseServer = {
                showMoreOptionsSheet = false
                useEnterpriseServer = true
            },
        )
    }

    val pendingIntent = clientIdSheetIntent
    if (pendingIntent != null) {
        ClientIdBottomSheet(
            initialClientId = uiState.configuredClientId,
            onDismiss = { clientIdSheetIntent = null },
            onSaveAndContinue = { enteredId ->
                clientIdSheetIntent = null
                viewModel.saveCustomClientId(enteredId) {
                    when (pendingIntent) {
                        ClientIdSheetIntent.DEVICE_FLOW -> viewModel.startDeviceFlow(enteredId)
                        ClientIdSheetIntent.PKCE -> viewModel.launchPkceAuth(enteredId) { uri ->
                            if (!launchUrlInCustomTabs(context, uri)) {
                                viewModel.showMessage("No browser found")
                            }
                        }
                    }
                }
            },
        )
    }

    if (showPatSheet) {
        PersonalAccessTokenBottomSheet(
            onDismiss = { showPatSheet = false },
            onSubmit = { token ->
                showPatSheet = false
                viewModel.signInWithPersonalAccessToken(token)
            },
        )
    }
}

@Composable
private fun LitHubMark(modifier: Modifier = Modifier) {
    val extended = LitHubTheme.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .size(56.dp)
            .clip(shape)
            .background(extended.cardSurface)
            .border(0.5.dp, extended.cardBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val strokePx = 2.4.dp.toPx()
            val nodeRadius = 3.2.dp.toPx()
            val leftX = size.width * 0.30f
            val rightX = size.width * 0.72f
            val topY = size.height * 0.22f
            val midY = size.height * 0.56f
            val botY = size.height * 0.80f

            // Main vertical trunk
            drawLine(
                color = primary,
                start = Offset(leftX, topY + nodeRadius),
                end = Offset(leftX, botY - nodeRadius),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )

            // Branch curve from right node into main trunk
            drawLine(
                color = primary,
                start = Offset(rightX, topY + nodeRadius),
                end = Offset(rightX, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = primary,
                start = Offset(rightX, midY),
                end = Offset(leftX, botY - nodeRadius),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )

            // Three clean commit nodes
            drawCircle(color = primary, radius = nodeRadius, center = Offset(leftX, topY))
            drawCircle(color = primary, radius = nodeRadius, center = Offset(rightX, topY))
            drawCircle(color = primary, radius = nodeRadius, center = Offset(leftX, botY))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceApprovalCard(
    state: AuthState.AwaitingDeviceApproval,
    onCopyCode: () -> Unit,
    onOpenGitHub: () -> Unit,
    onCancel: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val density = LocalDensity.current
    val wavyStroke = remember(density) {
        Stroke(
            width = with(density) { 2.dp.toPx() },
            cap = StrokeCap.Round,
        )
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val motionScheme = MaterialTheme.motionScheme
    val fastEffectsColorSpec = motionScheme.fastEffectsSpec<Color>()
    val fastEffectsFloatSpec = motionScheme.fastEffectsSpec<Float>()
    val fastSpatialFloatSpec = motionScheme.fastSpatialSpec<Float>()
    var copied by remember(state.userCode) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    val handleCopy = {
        onCopyCode()
        copied = true
    }

    val codeBorderColor by animateColorAsState(
        targetValue = if (copied) primary else Color.Transparent,
        animationSpec = fastEffectsColorSpec,
        label = "code-border-color",
    )
    val copyButtonBorderColor by animateColorAsState(
        targetValue = if (copied) primary else Color.Transparent,
        animationSpec = fastEffectsColorSpec,
        label = "copy-button-border-color",
    )
    val copyButtonContentColor by animateColorAsState(
        targetValue = if (copied) primary else MaterialTheme.colorScheme.onSurface,
        animationSpec = fastEffectsColorSpec,
        label = "copy-button-content-color",
    )

    LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(extended.codeWell)
                .border(
                    width = 1.dp,
                    color = codeBorderColor,
                    shape = RoundedCornerShape(8.dp),
                )
                .clickable(onClick = handleCopy),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = state.userCode,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = LitHubMonoFamily,
                    fontSize = 28.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 20.dp, horizontal = 12.dp),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = copied,
                enter = fadeIn(LitHubMotion.FastFloatEffectsSpec),
                exit = fadeOut(LitHubMotion.ExitFloatEffectsSpec),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Copied",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = handleCopy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, copyButtonBorderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = extended.codeWell,
                    contentColor = copyButtonContentColor,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                AnimatedContent(
                    targetState = copied,
                    transitionSpec = {
                        (fadeIn(LitHubMotion.FastFloatEffectsSpec) + scaleIn(initialScale = 0.85f, animationSpec = LitHubMotion.FastFloatSpatialSpec)) togetherWith
                            (fadeOut(LitHubMotion.ExitFloatEffectsSpec) + scaleOut(targetScale = 0.85f, animationSpec = LitHubMotion.FastFloatSpatialSpec))
                    },
                    label = "copy-button-content",
                ) { isCopied ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isCopied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.titleSmall.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Button(
                onClick = onOpenGitHub,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Open GitHub",
                    style = MaterialTheme.typography.titleSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LinearWavyProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = extended.hairline,
            stroke = wavyStroke,
            trackStroke = wavyStroke,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(
                onClick = onCancel,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreSignInOptionsSheet(
    onDismiss: () -> Unit,
    onBrowserPkce: () -> Unit,
    onPersonalAccessToken: () -> Unit,
    onEnterpriseServer: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "More sign-in options",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )

            LitHubGroupedCard {
                OptionRow(
                    icon = LitHubIcons.OpenInNew,
                    title = "Browser OAuth (PKCE)",
                    onClick = onBrowserPkce,
                )
                LitHubHairlineDivider(startIndent = 48.dp)
                OptionRow(
                    icon = LitHubIcons.Key,
                    title = "Personal Access Token",
                    onClick = onPersonalAccessToken,
                )
                LitHubHairlineDivider(startIndent = 48.dp)
                OptionRow(
                    icon = LitHubIcons.Business,
                    title = "Enterprise Server (GHES)",
                    onClick = onEnterpriseServer,
                )
            }
        }
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientIdBottomSheet(
    initialClientId: String,
    onDismiss: () -> Unit,
    onSaveAndContinue: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var clientId by rememberSaveable(initialClientId) { mutableStateOf(initialClientId) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LitHubTheme.extendedColors.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "GitHub Client ID",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = clientId,
                onValueChange = { clientId = it },
                label = { Text("Client ID") },
                placeholder = { Text("Ov23li...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
            )
            Button(
                onClick = { onSaveAndContinue(clientId.trim()) },
                enabled = clientId.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.titleSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalAccessTokenBottomSheet(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var token by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LitHubTheme.extendedColors.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Personal Access Token",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("GitHub Token") },
                placeholder = { Text("ghp_... or github_pat_...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            imageVector = if (visible) LitHubIcons.VisibilityOff else LitHubIcons.Visibility,
                            contentDescription = if (visible) "Hide token" else "Show token",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
            )
            Button(
                onClick = { onSubmit(token.trim()) },
                enabled = token.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = "Sign in",
                    style = MaterialTheme.typography.titleSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("GitHub device code", text))
}

private fun launchUrlInCustomTabs(context: Context, url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val sheetHeightPx = (context.resources.displayMetrics.heightPixels * 0.82f).toInt().coerceAtLeast(640)
    return runCatching {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .setToolbarCornerRadiusDp(16)
            .setInitialActivityHeightPx(sheetHeightPx, CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE)
            .build()
        customTabsIntent.launchUrl(context, uri)
        true
    }.recoverCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
