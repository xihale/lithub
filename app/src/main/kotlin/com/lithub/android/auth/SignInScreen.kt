package com.lithub.android.auth
import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.BuildConfig
import com.lithub.android.ExternalBrowserLauncher
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copySensitiveTextToClipboard
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PasswordOutputTransformation =
    OutputTransformation {
        if (length > 0) {
            replace(0, length, "\u2022".repeat(length))
        }
    }

private enum class ClientIdSheetIntent {
    DEVICE_FLOW,
    PKCE,
}

private data class SignInStageState(
    val authState: AuthState,
    val isSubmitting: Boolean,
    val error: GitHubError?,
    val errorMessage: String?,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignInScreen(
    isAddingAccount: Boolean = false,
    onCancelAddAccount: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val enterpriseTokenFocusRequester = remember { FocusRequester() }
    val enterpriseFormBringIntoViewRequester = remember { BringIntoViewRequester() }

    var showMoreOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showPatSheet by rememberSaveable { mutableStateOf(false) }
    var useEnterpriseServer by rememberSaveable { mutableStateOf(false) }
    var enterpriseHost by rememberSaveable { mutableStateOf("") }
    var enterpriseToken by remember { mutableStateOf("") }
    var enterpriseTokenVisible by remember { mutableStateOf(false) }
    var enterpriseHostFocused by remember { mutableStateOf(false) }
    var enterpriseTokenFocused by remember { mutableStateOf(false) }
    var clientIdSheetIntent by remember { mutableStateOf<ClientIdSheetIntent?>(null) }

    val effectiveClientId = uiState.configuredClientId.ifBlank { BuildConfig.GITHUB_CLIENT_ID }
    val enterpriseFieldFocused = enterpriseHostFocused || enterpriseTokenFocused
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    LaunchedEffect(useEnterpriseServer) {
        if (useEnterpriseServer) {
            delay(220L)
            enterpriseFormBringIntoViewRequester.bringIntoView()
        } else {
            enterpriseHostFocused = false
            enterpriseTokenFocused = false
        }
    }

    LaunchedEffect(imeBottomPx, enterpriseFieldFocused) {
        if (imeBottomPx > 0 && enterpriseFieldFocused) {
            enterpriseFormBringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(isAddingAccount) {
        viewModel.clearError()
    }

    val noBrowserMessage = stringResource(R.string.signin_no_browser)
    val authStateError = (uiState.authState as? AuthState.Error)?.error
    val authStateErrorMessage =
        (uiState.authState as? AuthState.Error)?.let { state ->
            state.error?.asString() ?: state.message
        }
    val activeTypedError = authStateError ?: uiState.error
    val activeErrorMessage =
        activeTypedError?.asString()
            ?: authStateErrorMessage?.takeIf { it.isNotBlank() }
            ?: uiState.errorMessage

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    LitHubPredictiveBackContainer(
        enabled = isAddingAccount,
        dismissHandlesExit = true,
        showScrim = false,
        onBack = {
            viewModel.cancelDeviceFlow()
            viewModel.clearError()
            onCancelAddAccount()
        },
        modifier = modifier,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .systemBarsPadding(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .imePadding(),
            ) {
                if (isAddingAccount) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.cancelDeviceFlow()
                                viewModel.clearError()
                                onCancelAddAccount()
                            },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.ArrowBack,
                                contentDescription = stringResource(R.string.common_cancel),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.signin_add_account),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                BoxWithConstraints(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                ) {
                    val minScrollHeight = maxHeight
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .heightIn(min = minScrollHeight)
                                .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))

                        Column(
                            modifier = Modifier.widthIn(max = 380.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LitHubMark()

                            Spacer(modifier = Modifier.height(20.dp))

                            Text(
                                text = stringResource(R.string.app_name),
                                style =
                                    MaterialTheme.typography.headlineMedium.copy(
                                        platformStyle =
                                            PlatformTextStyle(
                                                includeFontPadding = false,
                                            ),
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = stringResource(R.string.signin_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(36.dp))

                            LitHubAnimatedContent(
                                targetState =
                                    SignInStageState(
                                        authState = uiState.authState,
                                        isSubmitting = uiState.isSubmitting,
                                        error = activeTypedError,
                                        errorMessage = activeErrorMessage,
                                    ),
                                transitionSpec = { reducedMotion ->
                                    LitHubMotion.skeletonToContentTransform(reducedMotion = reducedMotion)
                                },
                                contentKey = { stage ->
                                    when {
                                        stage.authState is AuthState.AwaitingDeviceApproval -> "device"
                                        stage.isSubmitting ||
                                            stage.authState == AuthState.RequestingCode ||
                                            stage.authState == AuthState.SigningIn ||
                                            (!isAddingAccount && stage.authState is AuthState.SignedIn) -> "loading"
                                        else -> "idle"
                                    }
                                },
                                label = "sign-in-state",
                            ) { stage ->
                                val authState = stage.authState
                                when {
                                    authState is AuthState.AwaitingDeviceApproval -> {
                                        DeviceApprovalCard(
                                            state = authState,
                                            onCopyCode = {
                                                copyToClipboard(context, authState.userCode)
                                            },
                                            onOpenGitHub = {
                                                if (!launchUrlInCustomTabs(context, authState.verificationUri)) {
                                                    viewModel.showMessage(noBrowserMessage)
                                                }
                                            },
                                            onCancel = viewModel::cancelDeviceFlow,
                                        )
                                    }

                                    stage.isSubmitting ||
                                        authState == AuthState.RequestingCode ||
                                        authState == AuthState.SigningIn ||
                                        (!isAddingAccount && authState is AuthState.SignedIn) -> {
                                        val label =
                                            if (authState == AuthState.RequestingCode) {
                                                stringResource(R.string.signin_connecting)
                                            } else {
                                                stringResource(R.string.signin_signing_in)
                                            }
                                        Row(
                                            modifier =
                                                Modifier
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

                                    else -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            val typedError = (authState as? AuthState.Error)?.error ?: stage.error
                                            val resolvedErrorMessage = typedError?.asString() ?: stage.errorMessage
                                            if (!resolvedErrorMessage.isNullOrBlank()) {
                                                val extended = LitHubTheme.extendedColors
                                                val isSessionExpired =
                                                    typedError == GitHubError.SessionExpired ||
                                                        resolvedErrorMessage.contains("expired", ignoreCase = true) ||
                                                        resolvedErrorMessage.contains("session", ignoreCase = true) ||
                                                        resolvedErrorMessage.contains(
                                                            "sign in again",
                                                            ignoreCase = true,
                                                        ) ||
                                                        resolvedErrorMessage.contains("401", ignoreCase = true)
                                                val bannerAccent =
                                                    if (isSessionExpired) {
                                                        extended.amber
                                                    } else {
                                                        MaterialTheme.colorScheme.error
                                                    }
                                                val bannerBg =
                                                    if (isSessionExpired) {
                                                        extended.amberContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                                    }
                                                Surface(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(0.dp),
                                                    color = bannerBg,
                                                ) {
                                                    Row(
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = LitHubIcons.ErrorOutline,
                                                            contentDescription = null,
                                                            tint = bannerAccent,
                                                            modifier =
                                                                Modifier
                                                                    .padding(top = 1.dp)
                                                                    .size(18.dp),
                                                        )
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                                        ) {
                                                            Text(
                                                                text =
                                                                    if (isSessionExpired) {
                                                                        stringResource(R.string.signin_session_expired)
                                                                    } else {
                                                                        stringResource(R.string.signin_needed)
                                                                    },
                                                                style =
                                                                    MaterialTheme.typography.labelLarge.copy(
                                                                        fontWeight = FontWeight.SemiBold,
                                                                    ),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                            )
                                                            Text(
                                                                text = resolvedErrorMessage,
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
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp),
                                                shape = RoundedCornerShape(0.dp),
                                                colors =
                                                    ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.signin_with_github),
                                                    style =
                                                        MaterialTheme.typography.titleSmall.copy(
                                                            platformStyle =
                                                                PlatformTextStyle(
                                                                    includeFontPadding = false,
                                                                ),
                                                        ),
                                                )
                                            }

                                            AnimatedVisibility(
                                                visible = useEnterpriseServer,
                                                enter = LitHubMotion.expandEnter(),
                                                exit = LitHubMotion.collapseExit(),
                                            ) {
                                                Surface(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .bringIntoViewRequester(
                                                                enterpriseFormBringIntoViewRequester,
                                                            ),
                                                    shape = RoundedCornerShape(0.dp),
                                                    color = LitHubTheme.extendedColors.cardSurface,
                                                ) {
                                                    Column(
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .padding(14.dp),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Text(
                                                                text =
                                                                    stringResource(
                                                                        R.string.signin_enterprise_title,
                                                                    ),
                                                                style =
                                                                    MaterialTheme.typography.labelLarge.copy(
                                                                        fontWeight = FontWeight.SemiBold,
                                                                    ),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                            )
                                                            TextButton(
                                                                onClick = { useEnterpriseServer = false },
                                                                contentPadding =
                                                                    PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            ) {
                                                                Text(
                                                                    text = stringResource(R.string.common_cancel),
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                        }
                                                        LitHubOutlinedTextField(
                                                            value = enterpriseHost,
                                                            onValueChange = { enterpriseHost = it },
                                                            label = {
                                                                Text(stringResource(R.string.signin_server_host_label))
                                                            },
                                                            placeholder = {
                                                                Text(
                                                                    stringResource(
                                                                        R.string.signin_server_host_placeholder,
                                                                    ),
                                                                )
                                                            },
                                                            singleLine = true,
                                                            keyboardOptions =
                                                                KeyboardOptions(
                                                                    keyboardType = KeyboardType.Uri,
                                                                    autoCorrectEnabled = false,
                                                                    imeAction = ImeAction.Next,
                                                                ),
                                                            keyboardActions =
                                                                KeyboardActions(
                                                                    onNext = {
                                                                        enterpriseTokenFocusRequester.requestFocus()
                                                                    },
                                                                ),
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxWidth()
                                                                    .onFocusEvent { focusState ->
                                                                        enterpriseHostFocused = focusState.isFocused
                                                                        if (focusState.isFocused) {
                                                                            coroutineScope.launch {
                                                                                enterpriseFormBringIntoViewRequester
                                                                                    .bringIntoView()
                                                                            }
                                                                        }
                                                                    },
                                                        )
                                                        LitHubOutlinedTextField(
                                                            value = enterpriseToken,
                                                            onValueChange = { enterpriseToken = it },
                                                            label = {
                                                                Text(stringResource(R.string.signin_pat_label))
                                                            },
                                                            placeholder = {
                                                                Text(stringResource(R.string.signin_pat_placeholder))
                                                            },
                                                            singleLine = true,
                                                            keyboardOptions =
                                                                KeyboardOptions(
                                                                    keyboardType = KeyboardType.Password,
                                                                    autoCorrectEnabled = false,
                                                                    imeAction = ImeAction.Done,
                                                                ),
                                                            keyboardActions =
                                                                KeyboardActions(
                                                                    onDone = {
                                                                        focusManager.clearFocus()
                                                                        if (enterpriseHost.isNotBlank() &&
                                                                            enterpriseToken.isNotBlank()
                                                                        ) {
                                                                            viewModel.signInWithEnterprisePat(
                                                                                host = enterpriseHost.trim(),
                                                                                token = enterpriseToken.trim(),
                                                                            )
                                                                        }
                                                                    },
                                                                ),
                                                            outputTransformation =
                                                                if (enterpriseTokenVisible) {
                                                                    null
                                                                } else {
                                                                    PasswordOutputTransformation
                                                                },
                                                            trailingIcon = {
                                                                IconButton(
                                                                    onClick =
                                                                        {
                                                                            enterpriseTokenVisible =
                                                                                !enterpriseTokenVisible
                                                                        },
                                                                ) {
                                                                    Icon(
                                                                        imageVector =
                                                                            if (enterpriseTokenVisible) {
                                                                                LitHubIcons.VisibilityOff
                                                                            } else {
                                                                                LitHubIcons.Visibility
                                                                            },
                                                                        contentDescription =
                                                                            if (enterpriseTokenVisible) {
                                                                                stringResource(
                                                                                    R.string.signin_hide_token_cd,
                                                                                )
                                                                            } else {
                                                                                stringResource(
                                                                                    R.string.signin_show_token_cd,
                                                                                )
                                                                            },
                                                                    )
                                                                }
                                                            },
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxWidth()
                                                                    .focusRequester(enterpriseTokenFocusRequester)
                                                                    .onFocusEvent { focusState ->
                                                                        enterpriseTokenFocused = focusState.isFocused
                                                                        if (focusState.isFocused) {
                                                                            coroutineScope.launch {
                                                                                enterpriseFormBringIntoViewRequester
                                                                                    .bringIntoView()
                                                                            }
                                                                        }
                                                                    },
                                                        )
                                                        Button(
                                                            onClick = {
                                                                viewModel.signInWithEnterprisePat(
                                                                    host = enterpriseHost.trim(),
                                                                    token = enterpriseToken.trim(),
                                                                )
                                                            },
                                                            enabled =
                                                                enterpriseHost.isNotBlank() &&
                                                                    enterpriseToken.isNotBlank(),
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxWidth()
                                                                    .height(44.dp),
                                                            shape = RoundedCornerShape(0.dp),
                                                            colors =
                                                                ButtonDefaults.buttonColors(
                                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                                ),
                                                        ) {
                                                            Text(
                                                                text =
                                                                    stringResource(
                                                                        R.string.signin_enterprise_submit,
                                                                    ),
                                                                style =
                                                                    MaterialTheme.typography.titleSmall.copy(
                                                                        platformStyle =
                                                                            PlatformTextStyle(
                                                                                includeFontPadding = false,
                                                                            ),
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

                        TextButton(
                            onClick = { showMoreOptionsSheet = true },
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.signin_more_options),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            LitHubSnackbarHost(
                hostState = snackbarHostState,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding(),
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
                            viewModel.showMessage(noBrowserMessage)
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
        ClientIdDialog(
            initialClientId = uiState.configuredClientId,
            onDismiss = { clientIdSheetIntent = null },
            onUsePersonalAccessToken = {
                clientIdSheetIntent = null
                showPatSheet = true
            },
            onSaveAndContinue = { enteredId ->
                clientIdSheetIntent = null
                viewModel.saveCustomClientId(enteredId) {
                    when (pendingIntent) {
                        ClientIdSheetIntent.DEVICE_FLOW -> viewModel.startDeviceFlow(enteredId)
                        ClientIdSheetIntent.PKCE ->
                            viewModel.launchPkceAuth(enteredId) { uri ->
                                if (!launchUrlInCustomTabs(context, uri)) {
                                    viewModel.showMessage(noBrowserMessage)
                                }
                            }
                    }
                }
            },
        )
    }

    if (showPatSheet) {
        PersonalAccessTokenDialog(
            onDismiss = { showPatSheet = false },
            onSubmit = { token ->
                showPatSheet = false
                viewModel.signInWithPersonalAccessToken(token)
            },
        )
    }
}

@Composable
internal fun LitHubMark(modifier: Modifier = Modifier) {
    val extended = LitHubTheme.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(0.dp)

    Box(
        modifier =
            modifier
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
    val wavyStroke =
        remember(density) {
            Stroke(
                width = with(density) { 2.dp.toPx() },
                cap = StrokeCap.Round,
            )
        }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val fastEffectsColorSpec = LitHubMotion.colorSpec()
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
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(0.dp))
                    .background(extended.codeWell)
                    .border(
                        width = 1.dp,
                        color = codeBorderColor,
                        shape = RoundedCornerShape(0.dp),
                    ).clickable(onClick = handleCopy),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = state.userCode,
                style =
                    MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = LitHubMonoFamily,
                        fontSize = 28.sp,
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle =
                            PlatformTextStyle(
                                includeFontPadding = false,
                            ),
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 20.dp, horizontal = 12.dp),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = copied,
                enter = LitHubMotion.fadeEnter(),
                exit = LitHubMotion.fadeExit(),
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.signin_copied),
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
                modifier =
                    Modifier
                        .weight(1f)
                        .height(48.dp),
                shape = RoundedCornerShape(0.dp),
                border = BorderStroke(0.5.dp, copyButtonBorderColor),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = extended.codeWell,
                        contentColor = copyButtonContentColor,
                    ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                LitHubAnimatedContent(
                    targetState = copied,
                    transitionSpec = { reducedMotion ->
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (
                                fadeIn(LitHubMotion.FastFloatEffectsSpec) +
                                    scaleIn(
                                        initialScale =
                                        0.85f,
                                        animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                    )
                            ) togetherWith
                                (
                                    fadeOut(LitHubMotion.ExitFloatEffectsSpec) +
                                        scaleOut(
                                            targetScale =
                                            0.85f,
                                            animationSpec = LitHubMotion.FastFloatSpatialSpec,
                                        )
                                )
                        }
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
                            text =
                                if (isCopied) {
                                    stringResource(R.string.signin_copied)
                                } else {
                                    stringResource(R.string.signin_copy)
                                },
                            style =
                                MaterialTheme.typography.titleSmall.copy(
                                    platformStyle =
                                        PlatformTextStyle(
                                            includeFontPadding = false,
                                        ),
                                ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Button(
                onClick = onOpenGitHub,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(48.dp),
                shape = RoundedCornerShape(0.dp),
                colors =
                    ButtonDefaults.buttonColors(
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
                    text = stringResource(R.string.signin_open_github),
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            platformStyle =
                                PlatformTextStyle(
                                    includeFontPadding = false,
                                ),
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
                shape = RoundedCornerShape(0.dp),
            ) {
                Text(
                    text = stringResource(R.string.common_cancel),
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
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.signin_more_options_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )

            LitHubGroupedCard {
                OptionRow(
                    icon = LitHubIcons.OpenInNew,
                    title = stringResource(R.string.signin_with_browser),
                    onClick = onBrowserPkce,
                )
                OptionRow(
                    icon = LitHubIcons.Key,
                    title = stringResource(R.string.signin_pat_label),
                    onClick = onPersonalAccessToken,
                )
                OptionRow(
                    icon = LitHubIcons.Business,
                    title = stringResource(R.string.signin_enterprise_title),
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
        modifier =
            Modifier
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

@Composable
private fun ClientIdDialog(
    initialClientId: String,
    onDismiss: () -> Unit,
    onUsePersonalAccessToken: () -> Unit,
    onSaveAndContinue: (String) -> Unit,
) {
    var clientId by rememberSaveable(initialClientId) { mutableStateOf(initialClientId) }

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.signin_client_id_title))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.signin_client_id_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LitHubOutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text(stringResource(R.string.signin_client_id_label)) },
                    placeholder = { Text(stringResource(R.string.signin_client_id_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = onUsePersonalAccessToken,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(0.dp),
                    border =
                        BorderStroke(
                            width = 0.5.dp,
                            color = LitHubTheme.extendedColors.cardBorder,
                        ),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.signin_with_pat),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSaveAndContinue(clientId.trim()) },
                enabled = clientId.isNotBlank(),
            ) {
                Text(stringResource(R.string.signin_save))
            }
        },
    )
}

@Composable
private fun PersonalAccessTokenDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var token by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.signin_pat_label))
        },
        text = {
            LitHubOutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text(stringResource(R.string.signin_github_token_label)) },
                placeholder = { Text(stringResource(R.string.signin_pat_placeholder)) },
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                outputTransformation = if (visible) null else PasswordOutputTransformation,
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            imageVector = if (visible) LitHubIcons.VisibilityOff else LitHubIcons.Visibility,
                            contentDescription =
                                if (visible) {
                                    stringResource(R.string.signin_hide_token_cd)
                                } else {
                                    stringResource(R.string.signin_show_token_cd)
                                },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(token.trim()) },
                enabled = token.isNotBlank(),
            ) {
                Text(stringResource(R.string.signin_action))
            }
        },
    )
}

private fun copyToClipboard(
    context: Context,
    text: String,
) {
    copySensitiveTextToClipboard(
        context = context,
        label = "GitHub device code",
        text = text,
    )
}

private fun launchUrlInCustomTabs(
    context: Context,
    url: String,
): Boolean =
    ExternalBrowserLauncher.openUrl(
        context = context,
        rawUrl = url,
        useCustomTabs = true,
        requireExplicitHttpScheme = true,
        sheetConfig = ExternalBrowserLauncher.SIGN_IN_SHEET_CONFIG,
    )
