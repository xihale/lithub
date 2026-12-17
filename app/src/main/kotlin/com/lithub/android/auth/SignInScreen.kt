package com.lithub.android.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.BuildConfig
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import kotlinx.coroutines.delay

private enum class ClientIdSheetIntent {
    DEVICE_FLOW,
    PKCE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInScreen(
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showMoreOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showPatSheet by rememberSaveable { mutableStateOf(false) }
    var clientIdSheetIntent by remember { mutableStateOf<ClientIdSheetIntent?>(null) }

    val effectiveClientId = uiState.configuredClientId.ifBlank { BuildConfig.GITHUB_CLIENT_ID }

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
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "A quiet GitHub client",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(40.dp))

                AnimatedContent(
                    targetState = uiState.authState,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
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
                                    .height(50.dp),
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
                                        .height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = "Sign in with GitHub",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }

                                if (authState is AuthState.Error) {
                                    Text(
                                        text = authState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1.25f))

            TextButton(
                onClick = { showMoreOptionsSheet = true },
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
            Snackbar(
                snackbarData = data,
                containerColor = LitHubTheme.extendedColors.cardSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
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
            .background(extended.cardSurface),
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
    val thingsBlue = Color(0xFF2B7DE9)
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

    LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(extended.codeWell)
                .then(
                    if (copied) {
                        Modifier.border(
                            width = 1.dp,
                            color = thingsBlue,
                            shape = RoundedCornerShape(12.dp),
                        )
                    } else {
                        Modifier
                    },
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
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 20.dp, horizontal = 12.dp),
            )
            if (copied) {
                Text(
                    text = "Copied",
                    style = MaterialTheme.typography.labelSmall,
                    color = thingsBlue,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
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
                shape = RoundedCornerShape(10.dp),
                border = if (copied) BorderStroke(1.dp, thingsBlue) else null,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = extended.codeWell,
                    contentColor = if (copied) thingsBlue else MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
            }

            Button(
                onClick = onOpenGitHub,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = thingsBlue,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Open GitHub",
                    style = MaterialTheme.typography.titleSmall,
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
            TextButton(onClick = onCancel) {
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
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LitHubTheme.extendedColors.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "More sign-in options",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            LitHubGroupedCard {
                OptionRow(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    title = "Browser OAuth (PKCE)",
                    onClick = onBrowserPkce,
                )
                LitHubHairlineDivider(startIndent = 48.dp)
                OptionRow(
                    icon = Icons.Outlined.Key,
                    title = "Personal Access Token",
                    onClick = onPersonalAccessToken,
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
                .navigationBarsPadding()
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
                shape = RoundedCornerShape(10.dp),
            )
            Button(
                onClick = { onSaveAndContinue(clientId.trim()) },
                enabled = clientId.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(text = "Continue")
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
    var token by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LitHubTheme.extendedColors.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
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
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (visible) "Hide token" else "Show token",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
            )
            Button(
                onClick = { onSubmit(token.trim()) },
                enabled = token.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(text = "Sign in")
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
    return runCatching {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(context, uri)
        true
    }.recoverCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
