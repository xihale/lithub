package com.lithub.android
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.auth.SignInScreen
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.RootThemeSnapshot
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubIconActionButton
import com.lithub.android.core.designsystem.component.LitHubImageViewerDialog
import com.lithub.android.core.designsystem.component.LitHubOfflineSyncBanner
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTransitionOrigin
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.LocalLitHubTransitionOriginTracker
import com.lithub.android.core.designsystem.component.LocalSvgAdaptationMode
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.SvgAdaptationMode
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.applyWindowStatusBarMode
import com.lithub.android.core.designsystem.component.copyTextToClipboard
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.extractMediaTitleFromUrl
import com.lithub.android.core.designsystem.component.isLikelyImageUrl
import com.lithub.android.core.designsystem.component.litHubContainerTransformLayer
import com.lithub.android.core.designsystem.component.lithubPressScale
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubTransitionOriginTracker
import com.lithub.android.core.designsystem.component.resolveGitHubBlobToRawImageUrl
import com.lithub.android.core.designsystem.component.trackLitHubTransitionOrigin
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalZenMode
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.feature.inbox.InboxScreen
import com.lithub.android.feature.pr.DiffReviewScreen
import com.lithub.android.feature.pr.IssueDetailScreen
import com.lithub.android.feature.pr.PrDetailInitialSection
import com.lithub.android.feature.pr.PrDetailScreen
import com.lithub.android.feature.repo.RepoInitialDestination
import com.lithub.android.feature.repo.RepoScreen
import com.lithub.android.feature.search.SearchScreen
import com.lithub.android.feature.today.TodayScreen
import com.lithub.android.feature.user.GistDetailScreen
import com.lithub.android.feature.user.UserProfileScreen
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import com.lithub.android.navigation.DetailPaneWidthPreference
import com.lithub.android.navigation.GistDetailRoute
import com.lithub.android.navigation.GitHubDeepLinkParser
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.PrInitialSection
import com.lithub.android.navigation.TabsHostKey
import com.lithub.android.navigation.UserProfileRoute
import com.lithub.android.navigation.defaultExpandedPanePreferenceFor
import com.lithub.android.profile.ProfileScreen
import com.lithub.android.profile.settings.SavedRepliesScreen
import com.lithub.android.profile.settings.SettingsCategory
import com.lithub.android.profile.settings.SettingsRouteScreen
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockOverlay
import com.lithub.android.security.AppLockState
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.roundToInt

@Immutable
private data class RootThemeState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val codeTheme: CodeTheme = CodeTheme.VITESSE,
    val codeFontSizeSp: Int = RootThemeSnapshot.DEFAULT_CODE_FONT_SIZE_SP,
    val codeWordWrapDefault: Boolean = false,
    val dynamicColor: Boolean = false,
    val pureBlackDarkMode: Boolean = false,
    val hideStatusBar: Boolean = false,
    val themeContrast: String = UserPreferencesDataStore.CONTRAST_STANDARD,
    val reducedMotionEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val svgDarkModeAdaptation: String = UserPreferencesDataStore.SVG_ADAPTATION_AUTO,
    val openLinksInCustomTabs: Boolean = true,
    val defaultStartTab: String = UserPreferencesDataStore.START_TAB_TODAY,
    val zenMode: ZenModeConfig = ZenModeConfig.Default,
    val isLoaded: Boolean = false,
)

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var repository: Lazy<LitHubRepository>

    @Inject
    lateinit var authRepository: Lazy<AuthRepository>

    @Inject
    lateinit var userPreferencesDataStore: Lazy<UserPreferencesDataStore>

    @Inject
    lateinit var syncScheduler: Lazy<LitHubSyncScheduler>

    @Inject
    lateinit var appLockManager: AppLockManager

    private val pendingDeepLinkRouteState = MutableStateFlow<LitHubRoute?>(null)
    internal val pendingDeepLinkRoute: StateFlow<LitHubRoute?> = pendingDeepLinkRouteState.asStateFlow()

    private val pendingSnackbarMessageState = MutableStateFlow<UiText?>(null)
    private val pendingSnackbarMessage: StateFlow<UiText?> = pendingSnackbarMessageState.asStateFlow()

    private val screenshotEventsState = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val screenshotEvents: SharedFlow<Unit> = screenshotEventsState.asSharedFlow()

    private var appliedSystemBarDark: Boolean? = null
    private var hideStatusBar: Boolean = false

    private var screenCaptureCallback: Any? = null
    private var pendingUnlockedIntent: Intent? = null
    private var pendingPreloadJob: kotlinx.coroutines.Job? = null

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback =
                Activity.ScreenCaptureCallback {
                    screenshotEventsState.tryEmit(Unit)
                }
            screenCaptureCallback = callback
            runCatching { registerScreenCaptureCallback(mainExecutor, callback) }.getOrElse { }
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            (screenCaptureCallback as? Activity.ScreenCaptureCallback)?.let { callback ->
                runCatching { unregisterScreenCaptureCallback(callback) }.getOrElse { }
            }
            screenCaptureCallback = null
        }
        super.onStop()
    }

    private fun applyEdgeToEdge(isDark: Boolean) {
        if (appliedSystemBarDark == isDark) return
        appliedSystemBarDark = isDark
        enableEdgeToEdge(
            statusBarStyle =
                if (isDark) {
                    SystemBarStyle.dark(Color.Transparent.toArgb())
                } else {
                    SystemBarStyle.light(
                        Color.Transparent.toArgb(),
                        Color.Transparent.toArgb(),
                    )
                },
            navigationBarStyle =
                if (isDark) {
                    SystemBarStyle.dark(Color.Transparent.toArgb())
                } else {
                    SystemBarStyle.light(
                        Color.Transparent.toArgb(),
                        Color.Transparent.toArgb(),
                    )
                },
        )
        // enableEdgeToEdge can touch WindowInsetsController state; re-apply status bar mode.
        applyStatusBarMode(hideStatusBar)
    }

    private fun applyStatusBarMode(hide: Boolean) {
        hideStatusBar = hide
        applyWindowStatusBarMode(window, hideStatusBar = hide)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyStatusBarMode(hideStatusBar)
        }
    }

    private fun startPrivacyScreenObserver() {
        lifecycleScope.launch {
            userPreferencesDataStore
                .get()
                .privacyScreenEnabled
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
        }
    }

    private fun startAppLanguageObserver() {
        lifecycleScope.launch {
            userPreferencesDataStore
                .get()
                .appLanguageTag
                .distinctUntilChanged()
                .collect { appLanguageTag ->
                    val targetLocales =
                        if (appLanguageTag.isBlank()) {
                            LocaleListCompat.getEmptyLocaleList()
                        } else {
                            LocaleListCompat.forLanguageTags(appLanguageTag)
                        }
                    if (AppCompatDelegate.getApplicationLocales() != targetLocales) {
                        AppCompatDelegate.setApplicationLocales(targetLocales)
                    }
                }
        }
    }

    private fun observeAppLockForPendingIntent() {
        lifecycleScope.launch {
            appLockManager.lockState.collect { lockState ->
                if (lockState == AppLockState.Unlocked) {
                    drainPendingIncomingIntent()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLockManager.attachToProcessLifecycle()
        startPrivacyScreenObserver()
        observeAppLockForPendingIntent()
        hideStatusBar = userPreferencesDataStore
            .get()
            .getCachedRootThemeSnapshot()
            ?.hideStatusBar
            ?: false
        val initialSystemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        applyEdgeToEdge(initialSystemDark)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        applyStatusBarMode(hideStatusBar)
        handleIncomingIntent(intent)

        setContent {
            val prefs = remember { userPreferencesDataStore.get() }
            val initialThemeState =
                remember(prefs) {
                    prefs.getCachedRootThemeSnapshot()?.let { snap ->
                        RootThemeState(
                            themeMode = snap.themeMode,
                            codeTheme = snap.codeTheme,
                            codeFontSizeSp = RootThemeSnapshot.clampCodeFontSizeSp(snap.codeFontSizeSp),
                            codeWordWrapDefault = snap.codeWordWrapDefault,
                            dynamicColor = snap.dynamicColor,
                            pureBlackDarkMode = snap.pureBlackDarkMode,
                            hideStatusBar = snap.hideStatusBar,
                            themeContrast = snap.themeContrast,
                            reducedMotionEnabled = snap.reducedMotionEnabled,
                            hapticFeedbackEnabled = snap.hapticFeedbackEnabled,
                            svgDarkModeAdaptation = snap.svgDarkModeAdaptation,
                            openLinksInCustomTabs = snap.openLinksInCustomTabs,
                            defaultStartTab = snap.defaultStartTab,
                            zenMode = snap.zenMode,
                            isLoaded = true,
                        )
                    } ?: RootThemeState(themeMode = ThemeMode.SYSTEM)
                }
            val themeStateFlow =
                remember(prefs) {
                    prefs.rootThemeSnapshot
                        .map { snap ->
                            RootThemeState(
                                themeMode = snap.themeMode,
                                codeTheme = snap.codeTheme,
                                codeFontSizeSp = RootThemeSnapshot.clampCodeFontSizeSp(snap.codeFontSizeSp),
                                codeWordWrapDefault = snap.codeWordWrapDefault,
                                dynamicColor = snap.dynamicColor,
                                pureBlackDarkMode = snap.pureBlackDarkMode,
                                hideStatusBar = snap.hideStatusBar,
                                themeContrast = snap.themeContrast,
                                reducedMotionEnabled = snap.reducedMotionEnabled,
                                hapticFeedbackEnabled = snap.hapticFeedbackEnabled,
                                svgDarkModeAdaptation = snap.svgDarkModeAdaptation,
                                openLinksInCustomTabs = snap.openLinksInCustomTabs,
                                defaultStartTab = snap.defaultStartTab,
                                zenMode = snap.zenMode,
                                isLoaded = true,
                            )
                        }.distinctUntilChanged()
                }
            val themeState by themeStateFlow.collectAsStateWithLifecycle(
                initialValue = initialThemeState,
            )
            val isDark =
                when (themeState.themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }

            DisposableEffect(isDark) {
                applyEdgeToEdge(isDark)
                onDispose {}
            }

            DisposableEffect(themeState.hideStatusBar) {
                applyStatusBarMode(themeState.hideStatusBar)
                onDispose {}
            }

            val systemAnimatorScaleZero = rememberSystemAnimatorScaleZero()
            val effectiveReducedMotion =
                resolveEffectiveReducedMotion(
                    inAppReducedMotion = themeState.reducedMotionEnabled,
                    systemAnimatorScaleZero = systemAnimatorScaleZero,
                )

            LitHubTheme(
                darkTheme = isDark,
                dynamicColor = themeState.dynamicColor,
                pureBlackDarkMode = themeState.pureBlackDarkMode,
                themeContrast = ThemeContrast.fromStorageValue(themeState.themeContrast),
                reducedMotion = effectiveReducedMotion,
                hapticFeedbackEnabled = themeState.hapticFeedbackEnabled,
                codeTheme = themeState.codeTheme,
                codeFontSizeSp = themeState.codeFontSizeSp,
                codeWordWrapDefault = themeState.codeWordWrapDefault,
                zenMode = themeState.zenMode,
            ) {
                CompositionLocalProvider(
                    LocalSvgAdaptationMode provides
                        SvgAdaptationMode.fromStorageValue(
                            themeState.svgDarkModeAdaptation,
                        ),
                    LocalZenMode provides themeState.zenMode,
                    LocalZenStatusBarHidden provides themeState.hideStatusBar,
                    com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl provides
                        prefs.activeWebBaseUrl.collectAsStateWithLifecycle().value,
                ) {
                    val appLockState by appLockManager.lockState.collectAsStateWithLifecycle()
                    val appLockSaveableStateHolder = rememberSaveableStateHolder()
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .then(
                                    if (themeState.hideStatusBar) {
                                        Modifier.consumeWindowInsets(
                                            WindowInsets.statusBars.only(WindowInsetsSides.Top),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        when (appLockState) {
                            AppLockState.Loading -> {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background,
                                ) {}
                            }

                            AppLockState.Locked -> {
                                AppLockOverlay(
                                    activity = this@MainActivity,
                                    onUnlocked = { appLockManager.unlock() },
                                )
                            }

                            AppLockState.Unlocked -> {
                                appLockSaveableStateHolder.SaveableStateProvider("unlocked-app") {
                                    val rootSnackbarHostState = remember { SnackbarHostState() }
                                    val snackbarContext = LocalContext.current
                                    LaunchedEffect(pendingSnackbarMessage, snackbarContext) {
                                        pendingSnackbarMessage.collect { message ->
                                            if (message == null) return@collect
                                            pendingSnackbarMessageState.value = null
                                            rootSnackbarHostState.showSnackbar(
                                                message = message.resolve(snackbarContext),
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        LitHubApp(
                                            authRepository = authRepository,
                                            repository = repository,
                                            userPreferencesDataStore = userPreferencesDataStore,
                                            syncScheduler = syncScheduler,
                                            pendingDeepLinkRoute = pendingDeepLinkRoute,
                                            screenshotEvents = screenshotEvents,
                                            openLinksInCustomTabs = themeState.openLinksInCustomTabs,
                                            defaultStartTab = themeState.defaultStartTab,
                                            hasLoadedPrefs = themeState.isLoaded,
                                            isAppLocked = appLockState != AppLockState.Unlocked,
                                            onConsumeDeepLink = { pendingDeepLinkRouteState.value = null },
                                        )
                                        LitHubSnackbarHost(
                                            hostState = rootSnackbarHostState,
                                            modifier = Modifier.align(Alignment.BottomCenter),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        window.decorView.post {
            if (!isDestroyed && !isFinishing) {
                startAppLanguageObserver()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun hasActionableIncomingIntent(intent: Intent?): Boolean = intent?.data != null

    private fun isHttpOrHttpsIntent(intent: Intent?): Boolean {
        val scheme = intent?.data?.scheme?.lowercase()
        return scheme == "http" || scheme == "https"
    }

    private fun awaitPreloadForPendingIntent() {
        if (pendingPreloadJob?.isActive == true) return
        pendingPreloadJob =
            lifecycleScope.launch {
                userPreferencesDataStore.get().awaitPreload()
                drainPendingIncomingIntent()
            }
    }

    private fun drainPendingIncomingIntent() {
        val pending =
            if (appLockManager.lockState.value == AppLockState.Unlocked) {
                pendingUnlockedIntent
            } else {
                null
            } ?: return
        if (isHttpOrHttpsIntent(pending) && !userPreferencesDataStore.get().isPreloadComplete) {
            awaitPreloadForPendingIntent()
            return
        }
        pendingUnlockedIntent = null
        processIncomingIntent(pending)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (!hasActionableIncomingIntent(intent)) return
        val needsPreload = isHttpOrHttpsIntent(intent) && !userPreferencesDataStore.get().isPreloadComplete
        if (appLockManager.lockState.value != AppLockState.Unlocked || needsPreload) {
            pendingUnlockedIntent = intent
            if (needsPreload) {
                awaitPreloadForPendingIntent()
            }
            return
        }
        pendingUnlockedIntent = null
        processIncomingIntent(intent!!)
    }

    private fun processIncomingIntent(intent: Intent) {
        val uri = intent.data ?: return
        if (uri.scheme == "lithub" && uri.host == "oauth" && uri.path?.startsWith("/callback") == true) {
            val error = uri.getQueryParameter("error")
            val errorDescription = uri.getQueryParameter("error_description")
            val code = uri.getQueryParameter("code")
            val state = uri.getQueryParameter("state")
            intent.data = null
            lifecycleScope.launch {
                when {
                    !error.isNullOrBlank() -> {
                        authRepository.get().reportPkceCallbackError(
                            error = error,
                            errorDescription = errorDescription,
                        )
                    }
                    code.isNullOrBlank() || state.isNullOrBlank() -> {
                        authRepository.get().reportPkceCallbackError(
                            error = "invalid_callback",
                            errorDescription = null,
                        )
                    }
                    else -> {
                        authRepository.get().completePkceCallback(code = code, state = state)
                    }
                }
            }
            return
        }
        if (uri.scheme == "lithub" && uri.host == "tab") {
            intent.data = null
            val route =
                when (uri.path?.trim('/')) {
                    "today" -> LitHubRoute.Today
                    "inbox" -> LitHubRoute.Inbox
                    "explore" -> LitHubRoute.Explore
                    "profile" -> LitHubRoute.Profile
                    else -> null
                }
            if (route != null) {
                pendingDeepLinkRouteState.value = route
            }
            return
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return
        val rawUrl = uri.toString()
        intent.data = null
        val configuredWebBaseUrl = userPreferencesDataStore.get().webBaseUrl
        val parsedRoute =
            GitHubDeepLinkParser.parse(
                rawUrl = rawUrl,
                configuredWebBaseUrl = configuredWebBaseUrl,
            )
        if (parsedRoute != null) {
            pendingDeepLinkRouteState.value = parsedRoute
            return
        }
        val fallbackUrl =
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = rawUrl,
                configuredWebBaseUrl = configuredWebBaseUrl,
            ) ?: return
        if (appLockManager.lockState.value != AppLockState.Unlocked) return
        lifecycleScope.launch {
            val useCustomTabs =
                runCatching {
                    userPreferencesDataStore.get().openLinksInCustomTabs.first()
                }.getOrDefault(true)
            if (appLockManager.lockState.value != AppLockState.Unlocked) return@launch
            val opened =
                ExternalBrowserLauncher.openUrl(
                    context = this@MainActivity,
                    rawUrl = fallbackUrl,
                    useCustomTabs = useCustomTabs,
                )
            if (!opened) {
                pendingSnackbarMessageState.value = UiText.StringResource(R.string.main_no_external_browser)
            }
        }
    }
}

internal enum class TopLevelTab(
    @param:androidx.annotation.StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    TODAY(R.string.nav_today, LitHubIcons.WbSunny),
    INBOX(R.string.nav_inbox, LitHubIcons.Inbox),
    EXPLORE(R.string.nav_explore, LitHubIcons.Explore),
    PROFILE(R.string.nav_profile, LitHubIcons.Person),
}

private fun Scene<NavKey>.isTabsHost(): Boolean {
    val sceneKey = key
    return sceneKey == TabsHostKey || sceneKey == TabsHostKey.toString()
}

@Composable
private fun LitHubApp(
    authRepository: Lazy<AuthRepository>,
    repository: Lazy<LitHubRepository>,
    userPreferencesDataStore: Lazy<UserPreferencesDataStore>,
    syncScheduler: Lazy<LitHubSyncScheduler>,
    pendingDeepLinkRoute: StateFlow<LitHubRoute?>,
    screenshotEvents: SharedFlow<Unit>,
    openLinksInCustomTabs: Boolean,
    defaultStartTab: String,
    hasLoadedPrefs: Boolean,
    isAppLocked: Boolean,
    onConsumeDeepLink: () -> Unit,
) {
    val resolvedAuthRepository = remember(authRepository) { authRepository.get() }
    val resolvedPrefs = remember(userPreferencesDataStore) { userPreferencesDataStore.get() }
    val authState by resolvedAuthRepository.authState.collectAsStateWithLifecycle()
    val activeAccountKey by resolvedPrefs.activeAccountKey.collectAsStateWithLifecycle()
    val webBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current

    ReportDrawnWhen { authState !is AuthState.Restoring }

    var isAddingAccount by rememberSaveable { mutableStateOf(false) }
    var startingAccountKey by rememberSaveable { mutableStateOf<String?>(null) }
    var previousAuthState by remember { mutableStateOf<AuthState?>(null) }
    val appContext = LocalContext.current.applicationContext

    LaunchedEffect(authState) {
        val prev = previousAuthState
        previousAuthState = authState
        // Only trigger Glance widget IPC & sync scheduling on real post-startup auth transitions,
        // never during cold start (cold-start sync is scheduled by LitHubApplication).
        if (prev != null && prev !is AuthState.Restoring && prev != authState) {
            if (authState is AuthState.SignedIn || authState is AuthState.SignedOut) {
                withContext(Dispatchers.IO) {
                    LitHubWidgetUpdater.updateAll(appContext)
                    runCatching {
                        if (authState is AuthState.SignedIn) {
                            val enabled =
                                runCatching { resolvedPrefs.getBackgroundSyncEnabled() }
                                    .getOrDefault(true)
                            val intervalMinutes =
                                runCatching {
                                    resolvedPrefs.getBackgroundSyncIntervalMinutes()
                                }.getOrDefault(LitHubSyncScheduler.DEFAULT_INTERVAL_MINUTES)
                            if (enabled) {
                                syncScheduler.get().schedulePeriodicSync(
                                    intervalMinutes = intervalMinutes,
                                    replaceExisting = false,
                                )
                            } else {
                                syncScheduler.get().cancelPeriodicSync()
                            }
                        } else {
                            syncScheduler.get().cancelPeriodicSync()
                        }
                    }.getOrElse { }
                }
            }
        }
    }

    LaunchedEffect(isAddingAccount, resolvedAuthRepository) {
        if (!isAddingAccount) return@LaunchedEffect
        resolvedAuthRepository.signInCompletions.collect {
            isAddingAccount = false
            startingAccountKey = null
        }
    }

    LaunchedEffect(isAddingAccount, activeAccountKey, authState) {
        if (!isAddingAccount) return@LaunchedEffect
        if (authState is AuthState.SignedIn &&
            !activeAccountKey.isNullOrBlank() &&
            activeAccountKey != startingAccountKey
        ) {
            isAddingAccount = false
            startingAccountKey = null
        }
    }

    val screenKey =
        when {
            !hasLoadedPrefs -> "restoring"
            isAddingAccount -> "signed-in"
            authState is AuthState.Restoring -> "restoring"
            authState !is AuthState.SignedIn -> "signed-out"
            else -> "signed-in"
        }

    val showAddAccountOverlay = isAddingAccount && screenKey == "signed-in"
    val dismissAddAccountOverlay = {
        isAddingAccount = false
        startingAccountKey = null
    }
    val focusManager = LocalFocusManager.current
    val addAccountOverlayFocusRequester = remember { FocusRequester() }
    LaunchedEffect(showAddAccountOverlay) {
        if (showAddAccountOverlay) {
            focusManager.clearFocus(force = true)
            addAccountOverlayFocusRequester.requestFocus()
        }
    }

    val reducedMotion = LitHubTheme.reducedMotion
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    handleAddAccountOverlayPreviewKeyEvent(
                        keyEvent = keyEvent,
                        showAddAccountOverlay = showAddAccountOverlay,
                        onDismiss = dismissAddAccountOverlay,
                    )
                },
    ) {
        AnimatedContent(
            targetState = screenKey,
            modifier =
                Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = !showAddAccountOverlay }
                    .then(
                        if (showAddAccountOverlay) {
                            Modifier.pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                                            it.consume()
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ).semantics {
                        if (showAddAccountOverlay) {
                            hideFromAccessibility()
                        }
                    },
            contentKey = { it },
            transitionSpec = {
                if (!reducedMotion &&
                    initialState == "signed-out" &&
                    targetState == "signed-in"
                ) {
                    ContentTransform(
                        targetContentEnter = fadeIn(LitHubMotion.DefaultFloatEffectsSpec),
                        initialContentExit = fadeOut(LitHubMotion.ExitFloatEffectsSpec),
                        sizeTransform = null,
                    )
                } else {
                    LitHubMotion.skeletonToContentTransform(reducedMotion = reducedMotion)
                }
            },
            label = "root-screen-transition",
        ) { currentScreenKey ->
            when (currentScreenKey) {
                "restoring" -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                    )
                }

                "signed-in" -> {
                    LitHubAppShell(
                        repository = repository,
                        pendingDeepLinkRoute = pendingDeepLinkRoute,
                        screenshotEvents = screenshotEvents,
                        openLinksInCustomTabs = openLinksInCustomTabs,
                        defaultStartTab = defaultStartTab,
                        hasLoadedPrefs = hasLoadedPrefs,
                        isAppLocked = isAppLocked,
                        webBaseUrl = webBaseUrl,
                        onConsumeDeepLink = onConsumeDeepLink,
                        onAddAccount = {
                            startingAccountKey = activeAccountKey
                            isAddingAccount = true
                        },
                    )
                }

                else -> {
                    SignInScreen()
                }
            }
        }

        if (showAddAccountOverlay) {
            LitHubPredictiveBackContainer(
                enabled = true,
                onBack = dismissAddAccountOverlay,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .focusRequester(addAccountOverlayFocusRequester)
                            .focusable()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent()
                                    }
                                }
                            },
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SignInScreen(
                        isAddingAccount = true,
                        onCancelAddAccount = dismissAddAccountOverlay,
                    )
                }
            }
        }
    }
}

private val DIFF_ANCHOR_HASH_REGEX = Regex("^[0-9a-fA-F]{64}$|^[0-9a-fA-F]{32}$")

private fun formatDiffReviewAnchorFragment(route: LitHubRoute.DiffReview): String? {
    val hash =
        route.targetFileHash
            ?.trim()
            ?.takeIf { DIFF_ANCHOR_HASH_REGEX.matches(it) }
            ?.lowercase(java.util.Locale.ROOT)
            ?: return null
    val sideChar =
        when {
            route.targetDiffSide.equals("LEFT", ignoreCase = true) -> 'L'
            route.targetDiffSide.equals("RIGHT", ignoreCase = true) -> 'R'
            else -> null
        }
    val startLine = route.targetStartLine?.takeIf { it > 0 }
    val endLine = route.targetEndLine?.takeIf { it > 0 }
    return buildString {
        append("diff-")
        append(hash)
        if (sideChar != null && startLine != null) {
            append(sideChar)
            append(startLine)
            if (endLine != null) {
                append('-')
                append(sideChar)
                append(endLine)
            }
        }
    }
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
internal fun shareableGitHubUrlFor(
    key: NavKey?,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? {
    val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    return when (key) {
        is LitHubRoute.Repo -> GitHubUrlBuilder.repoUrl(key.owner, key.name, webBaseUrl = webBaseUrl)
        is LitHubRoute.PrDetail ->
            when (key.initialSection) {
                PrInitialSection.COMMITS -> "$base/${key.repoFullName}/pull/${key.number}/commits"
                PrInitialSection.CHECKS -> "$base/${key.repoFullName}/pull/${key.number}/checks"
                PrInitialSection.CONVERSATION -> "$base/${key.repoFullName}/pull/${key.number}"
            }
        is LitHubRoute.DiffReview -> {
            val baseDiffUrl =
                GitHubUrlBuilder.pullDiffUrl(
                    repoFullName = key.repoFullName,
                    prNumber = key.number,
                    baseSha = key.baseSha,
                    headSha = key.headSha,
                    webBaseUrl = webBaseUrl,
                )
            val diffFragment = formatDiffReviewAnchorFragment(key)
            baseDiffUrl?.let { url ->
                if (diffFragment != null) "$url#$diffFragment" else url
            }
        }
        is IssueDetailRoute ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/issues/${key.number}"
        is GistDetailRoute -> {
            val gistBase = GitHubUrlBuilder.gistBaseUrl(webBaseUrl)
            val encodedId = GitHubUrlBuilder.encodeSegment(key.gistId)
            val owner = key.owner?.trim()?.takeIf { it.isNotEmpty() }
            if (owner != null) {
                "$gistBase/${GitHubUrlBuilder.encodeSegment(owner)}/$encodedId"
            } else {
                "$gistBase/$encodedId"
            }
        }
        is UserProfileRoute -> GitHubUrlBuilder.userUrl(key.username, webBaseUrl = webBaseUrl)
        is LitHubRoute.CommitDetail -> {
            val commitUrl =
                "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/commit/" +
                    GitHubUrlBuilder.encodeSegment(key.sha)
            val validCommentId = key.targetCommentId?.takeIf { it > 0L }
            if (validCommentId != null) "$commitUrl#commitcomment-$validCommentId" else commitUrl
        }
        is LitHubRoute.CodeViewer ->
            GitHubUrlBuilder.blobUrl(
                owner = key.owner,
                repo = key.repo,
                ref = key.ref.ifBlank { "HEAD" },
                path = key.path,
                startLine = key.startLine,
                endLine = key.endLine,
                webBaseUrl = webBaseUrl,
            )
        is LitHubRoute.CodeBrowser ->
            GitHubUrlBuilder.treeUrl(
                owner = key.owner,
                repo = key.repo,
                ref = key.ref,
                path = key.path,
                webBaseUrl = webBaseUrl,
            )
        is LitHubRoute.WorkflowRunDetail -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            val attemptSegment =
                key.attemptNumber
                    ?.takeIf { it > 0 }
                    ?.let { "/attempts/$it" }
                    .orEmpty()
            if (key.jobId != null && key.jobId > 0L) {
                "$repoUrl/actions/runs/${key.runId}$attemptSegment/job/${key.jobId}"
            } else {
                "$repoUrl/actions/runs/${key.runId}$attemptSegment"
            }
        }
        is LitHubRoute.RepoActions -> shareableRepoActionsUrl(key, webBaseUrl)
        is LitHubRoute.RepoIssues -> shareableRepoIssuesUrl(key, webBaseUrl)
        is LitHubRoute.RepoPullRequests -> shareableRepoPullRequestsUrl(key, webBaseUrl)
        is LitHubRoute.RepoCompare -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            when {
                !key.base.isNullOrBlank() && !key.head.isNullOrBlank() ->
                    "$repoUrl/compare/" +
                        "${GitHubUrlBuilder.encodePathSegments(key.base)}..." +
                        GitHubUrlBuilder.encodePathSegments(key.head)
                !key.head.isNullOrBlank() ->
                    "$repoUrl/compare/${GitHubUrlBuilder.encodePathSegments(key.head)}"
                else -> "$repoUrl/compare"
            }
        }
        is LitHubRoute.RepoCommits -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            if (key.branch.isNullOrBlank()) {
                "$repoUrl/commits"
            } else {
                "$repoUrl/commits/${GitHubUrlBuilder.encodePathSegments(key.branch)}"
            }
        }
        is LitHubRoute.RepoDiscussions -> shareableRepoDiscussionsUrl(key, webBaseUrl)
        is LitHubRoute.RepoReleases -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            when {
                !key.tag.isNullOrBlank() ->
                    GitHubUrlBuilder.releaseTagUrl(key.owner, key.repo, key.tag, webBaseUrl = webBaseUrl)
                key.selectLatest -> "$repoUrl/releases/latest"
                else -> "$repoUrl/releases"
            }
        }
        is LitHubRoute.RepoSecurity -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            if (key.alertNumber != null && key.alertNumber > 0) {
                "$repoUrl/security/dependabot/${key.alertNumber}"
            } else {
                "$repoUrl/security"
            }
        }
        is LitHubRoute.RepoSettings ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/settings"
        is LitHubRoute.RepoForks ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/forks"
        is LitHubRoute.RepoPeople -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            if (key.initialTab == 1) "$repoUrl/stargazers" else "$repoUrl/graphs/contributors"
        }
        is LitHubRoute.Search -> shareableSearchUrl(key, base)
        else -> null
    }
}

private fun shareableRepoActionsUrl(
    key: LitHubRoute.RepoActions,
    webBaseUrl: String,
): String {
    val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
    val workflowFile = key.workflowFile?.trim()?.takeIf { it.isNotEmpty() }
    return if (workflowFile != null) {
        "$repoUrl/actions/workflows/${GitHubUrlBuilder.encodeSegment(workflowFile)}"
    } else {
        "$repoUrl/actions"
    }
}

private fun shareableRepoDiscussionsUrl(
    key: LitHubRoute.RepoDiscussions,
    webBaseUrl: String,
): String {
    val validNumber = key.discussionNumber?.takeIf { it > 0 }
    return if (validNumber == null && key.openComposer) {
        val baseDiscussionsUrl = GitHubUrlBuilder.discussionsUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
        val params =
            buildList {
                key.categorySlug?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    add("category=${GitHubUrlBuilder.encodeSegment(it)}")
                }
                key.initialTitle?.takeIf { it.isNotBlank() }?.let {
                    add("title=${GitHubUrlBuilder.encodeSegment(it)}")
                }
                key.initialBody?.takeIf { it.isNotBlank() }?.let {
                    add("body=${GitHubUrlBuilder.encodeSegment(it)}")
                }
            }
        if (params.isEmpty()) "$baseDiscussionsUrl/new" else "$baseDiscussionsUrl/new?${params.joinToString("&")}"
    } else {
        GitHubUrlBuilder.discussionsUrl(
            owner = key.owner,
            repo = key.repo,
            categorySlug = key.categorySlug,
            discussionNumber = key.discussionNumber,
            commentId = key.targetCommentId,
            webBaseUrl = webBaseUrl,
        )
    }
}

private fun shareableRepoIssuesUrl(
    key: LitHubRoute.RepoIssues,
    webBaseUrl: String,
): String {
    val baseIssuesUrl = "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/issues"
    return when {
        !key.openComposer -> {
            val query = key.initialQuery?.takeIf { it.isNotBlank() }
            if (query != null) {
                "$baseIssuesUrl?q=${GitHubUrlBuilder.encodeSegment(query)}"
            } else {
                baseIssuesUrl
            }
        }
        key.preferChooser -> "$baseIssuesUrl/new/choose"
        else -> {
            val params =
                buildList {
                    key.initialTemplate?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        add("template=${GitHubUrlBuilder.encodeSegment(it)}")
                    }
                    key.initialTitle?.takeIf { it.isNotBlank() }?.let {
                        add("title=${GitHubUrlBuilder.encodeSegment(it)}")
                    }
                    key.initialBody?.takeIf { it.isNotBlank() }?.let {
                        add("body=${GitHubUrlBuilder.encodeSegment(it)}")
                    }
                    val labels =
                        key.initialLabels
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                    if (labels.isNotEmpty()) {
                        add("labels=${labels.joinToString(",") { GitHubUrlBuilder.encodeSegment(it) }}")
                    }
                    val assignees =
                        key.initialAssignees
                            .map { it.trim().trimStart('@').trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                    if (assignees.isNotEmpty()) {
                        add("assignees=${assignees.joinToString(",") { GitHubUrlBuilder.encodeSegment(it) }}")
                    }
                    key.initialMilestone?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        add("milestone=${GitHubUrlBuilder.encodeSegment(it)}")
                    }
                }
            if (params.isEmpty()) {
                "$baseIssuesUrl/new"
            } else {
                "$baseIssuesUrl/new?${params.joinToString("&")}"
            }
        }
    }
}

private fun shareableRepoPullRequestsUrl(
    key: LitHubRoute.RepoPullRequests,
    webBaseUrl: String,
): String {
    val basePullsUrl = "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/pulls"
    val query = key.initialQuery?.takeIf { it.isNotBlank() }
    return if (query != null) {
        "$basePullsUrl?q=${GitHubUrlBuilder.encodeSegment(query)}"
    } else {
        basePullsUrl
    }
}

private fun shareableSearchUrl(
    key: LitHubRoute.Search,
    base: String,
): String {
    val params =
        buildList {
            key.query?.takeIf { it.isNotBlank() }?.let {
                add("q=${GitHubUrlBuilder.encodeSegment(it)}")
            }
            key.scope?.let { scope ->
                add("type=${searchScopeQueryParam(scope)}")
            }
        }
    return if (params.isEmpty()) {
        "$base/search"
    } else {
        "$base/search?${params.joinToString("&")}"
    }
}

private fun searchScopeQueryParam(scope: SearchScope): String =
    when (scope) {
        SearchScope.REPOSITORIES -> "repositories"
        SearchScope.USERS -> "users"
        SearchScope.ISSUES -> "issues"
        SearchScope.PULL_REQUESTS -> "pullrequests"
        SearchScope.CODE -> "code"
        SearchScope.COMMITS -> "commits"
    }

@Composable
private fun LitHubAppShell(
    repository: Lazy<LitHubRepository>,
    pendingDeepLinkRoute: StateFlow<LitHubRoute?>,
    screenshotEvents: SharedFlow<Unit>,
    openLinksInCustomTabs: Boolean,
    defaultStartTab: String,
    hasLoadedPrefs: Boolean,
    isAppLocked: Boolean,
    webBaseUrl: String,
    onConsumeDeepLink: () -> Unit,
    onAddAccount: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberLitHubHaptics()
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val zenMode = LitHubTheme.zenMode
    val shellSnackbarHostState = remember { SnackbarHostState() }
    val shellCoroutineScope = rememberCoroutineScope()
    val unreadNotificationCountFlow =
        remember(repository, shellCoroutineScope) {
            repository
                .get()
                .observeUnreadNotificationCount()
                .toShellUnreadCountStateFlow(shellCoroutineScope)
        }
    val shellOfflineCountsFlow =
        remember(repository, shellCoroutineScope) {
            repository
                .get()
                .observePendingActions()
                .toShellOfflineCountsStateFlow(shellCoroutineScope)
        }
    var hasAppliedInitialStartTab by rememberSaveable { mutableStateOf(hasLoadedPrefs) }
    var selectedTabName by rememberSaveable {
        mutableStateOf(
            if (hasLoadedPrefs && pendingDeepLinkRoute.value == null) {
                TopLevelTab.entries.find { it.name == defaultStartTab }?.name ?: TopLevelTab.TODAY.name
            } else {
                TopLevelTab.TODAY.name
            },
        )
    }
    val selectedTab = TopLevelTab.entries.find { it.name == selectedTabName } ?: TopLevelTab.TODAY
    val saveableStateHolder = rememberSaveableStateHolder()
    val detailBackStack = rememberNavBackStack(TabsHostKey)
    val isShowingDetail = detailBackStack.size > 1
    var isPostFirstFrame by remember { mutableStateOf(false) }
    var isNavReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        isPostFirstFrame = true
        delay(450)
        isNavReady = true
    }

    LaunchedEffect(defaultStartTab, hasLoadedPrefs) {
        if (hasLoadedPrefs && !hasAppliedInitialStartTab) {
            hasAppliedInitialStartTab = true
            if (pendingDeepLinkRoute.value == null) {
                selectedTabName = TopLevelTab.entries
                    .find { it.name == defaultStartTab }
                    ?.name
                    ?: TopLevelTab.TODAY.name
            }
        }
    }

    val extended = LitHubTheme.extendedColors

    val selectTab: (TopLevelTab) -> Unit =
        remember {
            { tab ->
                hasAppliedInitialStartTab = true
                selectedTabName = tab.name
            }
        }

    val transitionOriginTracker = rememberLitHubTransitionOriginTracker()

    val pushDetail: (LitHubRoute) -> Unit =
        remember(detailBackStack, transitionOriginTracker) {
            { route ->
                if (detailBackStack.lastOrNull() != route) {
                    transitionOriginTracker.captureFor(route)
                    detailBackStack.add(route)
                }
            }
        }

    val clearDetailStack: () -> Unit =
        remember(detailBackStack) {
            {
                while (detailBackStack.size > 1) {
                    detailBackStack.removeAt(detailBackStack.lastIndex)
                }
            }
        }

    val navigateToRoute: (LitHubRoute) -> Unit =
        remember(clearDetailStack, selectTab, pushDetail) {
            { route ->
                when (route) {
                    LitHubRoute.Today -> {
                        clearDetailStack()
                        selectTab(TopLevelTab.TODAY)
                    }
                    LitHubRoute.Inbox -> {
                        clearDetailStack()
                        selectTab(TopLevelTab.INBOX)
                    }
                    LitHubRoute.Explore -> {
                        clearDetailStack()
                        selectTab(TopLevelTab.EXPLORE)
                    }
                    is LitHubRoute.Search -> {
                        pushDetail(route)
                    }
                    LitHubRoute.Profile -> {
                        clearDetailStack()
                        selectTab(TopLevelTab.PROFILE)
                    }
                    else -> {
                        pushDetail(route)
                    }
                }
            }
        }

    LaunchedEffect(pendingDeepLinkRoute) {
        pendingDeepLinkRoute.collect { route ->
            if (route == null) return@collect
            navigateToRoute(route)
            onConsumeDeepLink()
        }
    }

    val popBack: () -> Unit =
        remember(detailBackStack) {
            {
                if (detailBackStack.size > 1) {
                    detailBackStack.removeAt(detailBackStack.lastIndex)
                }
            }
        }

    val onOpenRepo =
        remember(pushDetail) {
            { owner: String, name: String -> pushDetail(LitHubRoute.Repo(owner, name)) }
        }
    val onOpenPr =
        remember(pushDetail) {
            { repoFullName: String, number: Int -> pushDetail(LitHubRoute.PrDetail(repoFullName, number)) }
        }
    val onOpenDiff =
        remember(pushDetail) {
            { repoFullName: String, number: Int -> pushDetail(LitHubRoute.DiffReview(repoFullName, number)) }
        }
    val onOpenSearch =
        remember(pushDetail) {
            { pushDetail(LitHubRoute.Search()) }
        }
    val onOpenSavedSearch =
        remember(pushDetail) {
            { savedSearch: SavedSearch ->
                pushDetail(
                    LitHubRoute.Search(
                        query = savedSearch.query,
                        scope = savedSearch.scope,
                        issuePrStateFilter = savedSearch.issuePrStateFilter,
                        issuePrSort = savedSearch.issuePrSort,
                    ),
                )
            }
        }
    var settingsInitialCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var settingsCategoryNavToken by remember { mutableIntStateOf(0) }
    var activeSettingsCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    val onOpenSettings =
        remember(pushDetail) {
            {
                settingsInitialCategory = null
                pushDetail(LitHubRoute.Settings)
            }
        }
    val onOpenSyncSettings =
        remember(pushDetail) {
            {
                settingsInitialCategory = SettingsCategory.SYNC_STORAGE
                settingsCategoryNavToken++
                pushDetail(LitHubRoute.Settings)
            }
        }
    val onOpenSavedReplies =
        remember(pushDetail) {
            { pushDetail(LitHubRoute.SavedReplies) }
        }
    val onOpenInbox =
        remember(selectTab) {
            { selectTab(TopLevelTab.INBOX) }
        }
    val onOpenUser =
        remember(pushDetail) {
            { username: String ->
                val trimmed = username.trim()
                if (trimmed.isNotEmpty() && !trimmed.equals("ghost", ignoreCase = true)) {
                    pushDetail(UserProfileRoute(trimmed))
                }
            }
        }
    val onOpenIssue =
        remember(pushDetail) {
            { owner: String, repo: String, number: Int -> pushDetail(IssueDetailRoute(owner, repo, number)) }
        }
    val onOpenCommit =
        remember(pushDetail) {
            { owner: String, repo: String, sha: String ->
                val trimmedOwner = owner.trim()
                val trimmedRepo = repo.trim()
                val trimmedSha = sha.trim()
                if (trimmedOwner.isNotEmpty() && trimmedRepo.isNotEmpty() && trimmedSha.isNotEmpty()) {
                    pushDetail(LitHubRoute.CommitDetail(trimmedOwner, trimmedRepo, trimmedSha))
                }
            }
        }
    val onOpenTopic =
        remember(pushDetail) {
            { topic: String ->
                val trimmed = topic.trim()
                if (trimmed.isNotEmpty()) {
                    pushDetail(LitHubRoute.Search(query = "topic:$trimmed"))
                }
            }
        }
    val onOpenCodeBrowser =
        remember(pushDetail) {
            { owner: String, repo: String, ref: String ->
                val trimmedOwner = owner.trim()
                val trimmedRepo = repo.trim()
                val trimmedRef = ref.trim()
                if (trimmedOwner.isNotEmpty() && trimmedRepo.isNotEmpty() && trimmedRef.isNotEmpty()) {
                    pushDetail(LitHubRoute.CodeBrowser(owner = trimmedOwner, repo = trimmedRepo, ref = trimmedRef))
                }
            }
        }
    val onOpenCodeViewer =
        remember(pushDetail) {
            { owner: String, repo: String, ref: String, path: String, startLine: Int? ->
                pushDetail(
                    LitHubRoute.CodeViewer(
                        owner = owner,
                        repo = repo,
                        ref = ref,
                        path = path,
                        startLine = startLine,
                    ),
                )
            }
        }
    val onOpenPrComment =
        remember(pushDetail) {
            { repoFullName: String, number: Int, targetCommentId: Long? ->
                pushDetail(LitHubRoute.PrDetail(repoFullName, number, targetCommentId))
            }
        }
    val onOpenPrReviewComment =
        remember(pushDetail) {
            { repoFullName: String, number: Int, targetReviewCommentId: Long ->
                pushDetail(
                    LitHubRoute.DiffReview(
                        repoFullName = repoFullName,
                        number = number,
                        targetReviewCommentId = targetReviewCommentId,
                    ),
                )
            }
        }
    val onOpenIssueComment =
        remember(pushDetail) {
            { owner: String, repo: String, number: Int, targetCommentId: Long? ->
                pushDetail(IssueDetailRoute(owner, repo, number, targetCommentId))
            }
        }
    val onOpenRelease =
        remember(pushDetail) {
            { owner: String, repo: String, tag: String?, releaseId: Long? ->
                pushDetail(LitHubRoute.RepoReleases(owner, repo, tag = tag, releaseId = releaseId))
            }
        }
    val onOpenDiscussions =
        remember(pushDetail) {
            { owner: String, repo: String, discussionNumber: Int? ->
                pushDetail(LitHubRoute.RepoDiscussions(owner, repo, discussionNumber = discussionNumber))
            }
        }
    val onOpenGist =
        remember(pushDetail) {
            { gistId: String, owner: String? ->
                val cleanId = gistId.trim()
                if (cleanId.isNotEmpty()) {
                    pushDetail(
                        GistDetailRoute(
                            gistId = cleanId,
                            owner = owner?.trim()?.takeIf { it.isNotEmpty() },
                        ),
                    )
                }
            }
        }
    var gistMutationVersion by remember { mutableIntStateOf(0) }
    var activeImagePreview by remember { mutableStateOf<MediaPreviewRequest?>(null) }
    val openImagePreview: (MediaPreviewRequest) -> Unit =
        remember {
            { request -> activeImagePreview = request }
        }
    val noExternalBrowserMessage = stringResource(R.string.main_no_external_browser)
    val openExternalUrl: (String) -> Unit =
        remember(
            context,
            openLinksInCustomTabs,
            shellCoroutineScope,
            shellSnackbarHostState,
            noExternalBrowserMessage,
        ) {
            { url: String ->
                if (!ExternalBrowserLauncher.openUrl(context, url, useCustomTabs = openLinksInCustomTabs)) {
                    shellCoroutineScope.launch {
                        shellSnackbarHostState.showSnackbar(
                            message = noExternalBrowserMessage,
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            }
        }
    val onOpenUrl: (String) -> Unit =
        remember(
            context,
            navigateToRoute,
            openLinksInCustomTabs,
            openImagePreview,
            shellCoroutineScope,
            shellSnackbarHostState,
            webBaseUrl,
            noExternalBrowserMessage,
        ) {
            { rawUrl: String ->
                val trimmed = rawUrl.trim()
                val normalized =
                    when {
                        trimmed.isEmpty() || trimmed.startsWith("#") -> null
                        trimmed.startsWith("http://", ignoreCase = true) ||
                            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                        !trimmed.contains("://") && !trimmed.contains(":") -> "https://$trimmed"
                        else -> null
                    }
                val blobRawImageUrl = normalized?.let { resolveGitHubBlobToRawImageUrl(it, webBaseUrl = webBaseUrl) }
                if (blobRawImageUrl != null) {
                    openImagePreview(
                        MediaPreviewRequest(
                            imageUrl = blobRawImageUrl,
                            title = extractMediaTitleFromUrl(blobRawImageUrl),
                            sourceUrl = normalized,
                        ),
                    )
                } else if (normalized != null && isLikelyImageUrl(normalized)) {
                    openImagePreview(
                        MediaPreviewRequest(
                            imageUrl = normalized,
                            title = extractMediaTitleFromUrl(normalized),
                            sourceUrl = normalized,
                        ),
                    )
                } else {
                    val parsedRoute =
                        normalized?.let { url ->
                            GitHubDeepLinkParser.parse(url, configuredWebBaseUrl = webBaseUrl)
                        }
                    if (parsedRoute != null) {
                        navigateToRoute(parsedRoute)
                    } else if (normalized != null || trimmed.startsWith("mailto:", ignoreCase = true)) {
                        val opened =
                            ExternalBrowserLauncher.openUrl(
                                context,
                                rawUrl,
                                useCustomTabs = openLinksInCustomTabs,
                            )
                        if (!opened) {
                            shellCoroutineScope.launch {
                                shellSnackbarHostState.showSnackbar(
                                    message = noExternalBrowserMessage,
                                    duration = SnackbarDuration.Short,
                                )
                            }
                        }
                    }
                }
            }
        }
    val appUriHandler =
        remember(onOpenUrl) {
            object : UriHandler {
                override fun openUri(uri: String) {
                    onOpenUrl(uri)
                }
            }
        }
    val onOpenUserProfile =
        remember(pushDetail) {
            { username: String, initialTab: UserProfileTab, initialSocialSegment: UserSocialSegment ->
                if (username.isNotBlank()) {
                    pushDetail(
                        UserProfileRoute(
                            username = username,
                            initialTab = initialTab.ordinal,
                            initialSocialSegment = initialSocialSegment.ordinal,
                        ),
                    )
                }
            }
        }
    val baseLabelSmall = MaterialTheme.typography.labelSmall
    val navLabelStyle =
        remember(baseLabelSmall) {
            baseLabelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )
        }

    val screenshotCapturedMessage = stringResource(R.string.main_screenshot_captured)
    val copyLinkActionLabel = stringResource(R.string.main_action_copy_link)
    val githubLinkClipboardLabel = stringResource(R.string.main_clipboard_github_link)
    LaunchedEffect(
        screenshotEvents,
        webBaseUrl,
        screenshotCapturedMessage,
        copyLinkActionLabel,
        githubLinkClipboardLabel,
    ) {
        screenshotEvents.collect {
            val shareUrl = shareableGitHubUrlFor(detailBackStack.lastOrNull(), webBaseUrl) ?: return@collect
            val result =
                shellSnackbarHostState.showSnackbar(
                    message = screenshotCapturedMessage,
                    actionLabel = copyLinkActionLabel,
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                if (copyTextToClipboard(context, githubLinkClipboardLabel, shareUrl).copied && hapticFeedbackEnabled) {
                    haptics.confirm()
                }
            }
        }
    }

    val containerWidthDp =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val shellWidthClass = shellWidthClassFor(containerWidthDp)
    val isExpandedWidth = shellWidthClass == ShellWidthClass.EXPANDED
    val showBottomBar = shouldShowShellBottomBar(shellWidthClass, isShowingDetail)
    val topDetailRoute = detailBackStack.lastOrNull()
    val expandedPaneOverrides = remember { mutableStateMapOf<Any, DetailPaneWidthPreference>() }
    LaunchedEffect(detailBackStack.size, topDetailRoute) {
        val activeKeys = detailBackStack.toSet()
        expandedPaneOverrides.keys.toList().forEach { key ->
            if (key !in activeKeys) {
                expandedPaneOverrides.remove(key)
            }
        }
    }
    val effectiveDetailPreference =
        if (isShowingDetail) {
            topDetailRoute?.let { expandedPaneOverrides[it] } ?: defaultExpandedPanePreferenceFor(topDetailRoute)
        } else {
            DetailPaneWidthPreference.SPLIT
        }
    val isDetailFullWidth = isShowingDetail && effectiveDetailPreference == DetailPaneWidthPreference.FULL_WIDTH
    val onToggleDetailFullWidth: () -> Unit =
        remember(detailBackStack, expandedPaneOverrides, hapticFeedbackEnabled, haptics) {
            {
                val route = detailBackStack.lastOrNull()
                if (route != null && route != TabsHostKey) {
                    val current =
                        expandedPaneOverrides[route] ?: defaultExpandedPanePreferenceFor(route)
                    expandedPaneOverrides[route] =
                        if (current == DetailPaneWidthPreference.FULL_WIDTH) {
                            DetailPaneWidthPreference.SPLIT
                        } else {
                            DetailPaneWidthPreference.FULL_WIDTH
                        }
                    if (hapticFeedbackEnabled) {
                        haptics.segmentTick()
                    }
                }
            }
        }
    val onBackPressedDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val onSelectPrimaryTab: (TopLevelTab) -> Boolean =
        remember(
            detailBackStack,
            onBackPressedDispatcher,
            clearDetailStack,
            selectTab,
        ) {
            { tab ->
                selectPrimaryTabWithGuard(
                    tab = tab,
                    detailStackSize = { detailBackStack.size },
                    backDispatcher = onBackPressedDispatcher,
                    clearDetailStack = clearDetailStack,
                    selectTab = selectTab,
                )
            }
        }
    val keyShortcutCallbacks =
        remember(pushDetail, onSelectPrimaryTab, popBack) {
            ShellKeyShortcutCallbacks(
                onOpenSearch = { pushDetail(LitHubRoute.Search()) },
                onSelectTab = { tab ->
                    if (onSelectPrimaryTab(tab)) Unit
                },
                onPopBack = popBack,
            )
        }

    CompositionLocalProvider(
        LocalUriHandler provides appUriHandler,
        LocalExternalUrlOpener provides openExternalUrl,
        LocalImagePreviewer provides openImagePreview,
        LocalLitHubTransitionOriginTracker provides transitionOriginTracker,
    ) {
        activeImagePreview?.let { request ->
            LitHubImageViewerDialog(
                request = request,
                onDismiss = { activeImagePreview = null },
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .trackLitHubTransitionOrigin(transitionOriginTracker)
                    .onPreviewKeyEvent { keyEvent ->
                        handleShellPreviewKeyEvent(
                            keyEvent = keyEvent,
                            isAppLocked = isAppLocked,
                            isShowingDetail = isShowingDetail,
                            backDispatcher = onBackPressedDispatcher,
                            callbacks = keyShortcutCallbacks,
                        )
                    },
        ) {
            val reducedMotion = LitHubTheme.reducedMotion
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    ShellSnackbarHost(
                        hostState = shellSnackbarHostState,
                        isPostFirstFrame = isPostFirstFrame,
                        showBottomBar = showBottomBar,
                        offlineCountsFlow = shellOfflineCountsFlow,
                        selectedTab = selectedTab,
                        isShowingDetail = isShowingDetail,
                        isExpandedWidth = isExpandedWidth,
                        topDetailRoute = topDetailRoute,
                        activeSettingsCategory = activeSettingsCategory,
                        isDetailFullWidth = isDetailFullWidth,
                    )
                },
                bottomBar = {
                    val bottomBarReducedMotion = LitHubTheme.reducedMotion
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ShellOfflineSyncBannerHost(
                            offlineCountsFlow = shellOfflineCountsFlow,
                            showBottomBar = showBottomBar,
                            selectedTab = selectedTab,
                            isShowingDetail = isShowingDetail,
                            isExpandedWidth = isExpandedWidth,
                            topDetailRoute = topDetailRoute,
                            activeSettingsCategory = activeSettingsCategory,
                            isDetailFullWidth = isDetailFullWidth,
                            onOpenSyncSettings = onOpenSyncSettings,
                        )
                        AnimatedVisibility(
                            visible = showBottomBar,
                            enter = LitHubMotion.bottomBarEnter(reducedMotion = bottomBarReducedMotion),
                            exit = LitHubMotion.bottomBarExit(reducedMotion = bottomBarReducedMotion),
                        ) {
                            ShellCompactBottomBar(
                                selectedTab = selectedTab,
                                unreadNotificationCountFlow = unreadNotificationCountFlow,
                                hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                                reducedMotion = reducedMotion,
                                navLabelStyle = navLabelStyle,
                                onTabClick = { tab ->
                                    if (selectedTab != tab &&
                                        onSelectPrimaryTab(tab) &&
                                        hapticFeedbackEnabled
                                    ) {
                                        haptics.segmentTick()
                                    }
                                },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                val bottomBarPadding = innerPadding.calculateBottomPadding()
                val navTransitionKindHolder = remember { NavTransitionKindHolder() }
                val currentSelectedTab by rememberUpdatedState(selectedTab)
                val currentIsSplitPaneVisible by rememberUpdatedState(
                    shellWidthClass == ShellWidthClass.EXPANDED && isShowingDetail && !isDetailFullWidth,
                )
                val currentIsShowingDetail by rememberUpdatedState(isShowingDetail)
                val currentOnOpenUrl by rememberUpdatedState(onOpenUrl)
                val currentOnAddAccount by rememberUpdatedState(onAddAccount)

                val tabsPaneContent =
                    remember {
                        movableContentOf<Modifier> { paneModifier ->
                            KeepAliveTopLevelTabs(
                                selectedTab = currentSelectedTab,
                                saveableStateHolder = saveableStateHolder,
                                isObscured = currentIsShowingDetail && !currentIsSplitPaneVisible,
                                modifier = paneModifier,
                            ) { tab ->
                                when (tab) {
                                    TopLevelTab.TODAY ->
                                        TodayScreen(
                                            onOpenRepo = onOpenRepo,
                                            onOpenPr = onOpenPr,
                                            onOpenPrComment = onOpenPrComment,
                                            onOpenPrReviewComment = onOpenPrReviewComment,
                                            onOpenIssue = onOpenIssue,
                                            onOpenIssueComment = onOpenIssueComment,
                                            onOpenRelease = onOpenRelease,
                                            onOpenCommit = onOpenCommit,
                                            onOpenDiscussions = onOpenDiscussions,
                                            onOpenCodeBrowser = onOpenCodeBrowser,
                                            onOpenSearch = onOpenSearch,
                                            onOpenSavedSearch = onOpenSavedSearch,
                                            onUserClick = onOpenUser,
                                        )
                                    TopLevelTab.INBOX ->
                                        InboxScreen(
                                            onOpenPr = onOpenPr,
                                            onOpenPrComment = onOpenPrComment,
                                            onOpenPrReviewComment = onOpenPrReviewComment,
                                            onOpenRepo = onOpenRepo,
                                            onOpenRelease = { owner, repo, releaseId ->
                                                onOpenRelease(owner, repo, null, releaseId)
                                            },
                                            onOpenCommit = onOpenCommit,
                                            onOpenActions = { owner, repo ->
                                                pushDetail(LitHubRoute.RepoActions(owner, repo))
                                            },
                                            onOpenWorkflowRun = { owner, repo, runId ->
                                                pushDetail(LitHubRoute.WorkflowRunDetail(owner, repo, runId))
                                            },
                                            onOpenDiscussion = { owner, repo, number ->
                                                pushDetail(
                                                    LitHubRoute.RepoDiscussions(
                                                        owner = owner,
                                                        repo = repo,
                                                        discussionNumber = number,
                                                    ),
                                                )
                                            },
                                            onOpenUrl = currentOnOpenUrl,
                                            onIssueClick = onOpenIssue,
                                            onIssueCommentClick = onOpenIssueComment,
                                            onOpenSyncSettings = onOpenSyncSettings,
                                        )
                                    TopLevelTab.EXPLORE ->
                                        SearchScreen(
                                            onOpenRepo = onOpenRepo,
                                            onOpenPr = onOpenPr,
                                            onUserClick = onOpenUser,
                                            onIssueClick = onOpenIssue,
                                            onOpenCommit = onOpenCommit,
                                            onOpenCodeViewer = onOpenCodeViewer,
                                        )
                                    TopLevelTab.PROFILE ->
                                        ProfileScreen(
                                            onOpenUserProfile = onOpenUserProfile,
                                            onOpenRepo = onOpenRepo,
                                            onOpenPr = onOpenPr,
                                            onOpenPrComment = onOpenPrComment,
                                            onOpenPrReviewComment = onOpenPrReviewComment,
                                            onOpenIssue = onOpenIssueComment,
                                            onOpenRelease = onOpenRelease,
                                            onOpenCommit = onOpenCommit,
                                            onOpenDiscussions = onOpenDiscussions,
                                            onOpenCodeBrowser = onOpenCodeBrowser,
                                            onOpenInbox = onOpenInbox,
                                            onOpenUrl = currentOnOpenUrl,
                                            onAddAccount = currentOnAddAccount,
                                            onOpenSettings = onOpenSettings,
                                        )
                                }
                            }
                        }
                    }

                val topSafeInsets = defaultLitHubTopAppBarWindowInsets()

                val repoRouteCallbacks =
                    remember(
                        popBack,
                        onOpenPr,
                        onOpenCodeBrowser,
                        onOpenTopic,
                        onOpenUser,
                        onOpenIssue,
                        onOpenRepo,
                        onOpenSavedReplies,
                    ) {
                        RepoRouteCallbacks(
                            content =
                                RepoContentCallbacks(
                                    onOpenPr = onOpenPr,
                                    onOpenCodeBrowser = onOpenCodeBrowser,
                                    onIssueClick = onOpenIssue,
                                    onOpenRepo = onOpenRepo,
                                ),
                            navigation =
                                RepoNavigationCallbacks(
                                    onBack = popBack,
                                    onOpenTopic = onOpenTopic,
                                    onUserClick = onOpenUser,
                                    onOpenUrl = { url -> currentOnOpenUrl(url) },
                                    onOpenSavedReplies = onOpenSavedReplies,
                                ),
                        )
                    }

                val detailNavDisplay =
                    remember {
                        movableContentOf<Modifier> { navModifier ->
                            val detailReducedMotion = LitHubTheme.reducedMotion
                            val detailTopSafeInsets = defaultLitHubTopAppBarWindowInsets()
                            CompositionLocalProvider(
                                LocalNavTransitionKindHolder provides navTransitionKindHolder,
                            ) {
                                NavDisplay(
                                    backStack = detailBackStack,
                                    onBack = popBack,
                                    modifier = navModifier,
                                    entryDecorators =
                                        listOf(
                                            rememberSaveableStateHolderNavEntryDecorator(),
                                            rememberViewModelStoreNavEntryDecorator(),
                                        ),
                                    transitionSpec = {
                                        navTransitionKindHolder.kind = NavTransitionKind.PUSH
                                        LitHubMotion.screenPushTransform(
                                            fromTabsHost = initialState.isTabsHost(),
                                            reducedMotion = detailReducedMotion,
                                        )
                                    },
                                    popTransitionSpec = {
                                        navTransitionKindHolder.kind = NavTransitionKind.POP
                                        LitHubMotion.screenPopTransform(
                                            toTabsHost = targetState.isTabsHost(),
                                            reducedMotion = detailReducedMotion,
                                        )
                                    },
                                    predictivePopTransitionSpec = { _ ->
                                        navTransitionKindHolder.kind = NavTransitionKind.PREDICTIVE_POP
                                        LitHubMotion.predictivePopTransform(
                                            toTabsHost = targetState.isTabsHost(),
                                            reducedMotion = detailReducedMotion,
                                        )
                                    },
                                    entryProvider =
                                        entryProvider {
                                            entry<TabsHostKey> {
                                                // Transparent root so the tab content behind NavDisplay stays mounted
                                                // and interactive, with a 1:1 synchronized scrim rendered during
                                                // detail -> tabs pop and predictive pop.
                                                TabsHostPopScrim(reducedMotion = detailReducedMotion)
                                            }
                                            entry<LitHubRoute.Repo> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.name,
                                                    callbacks = repoRouteCallbacks,
                                                )
                                            }
                                            entry<LitHubRoute.CommitDetail> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.CommitDetail(
                                                            sha = route.sha,
                                                            targetCommentId = route.targetCommentId,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.CodeViewer> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.CodeViewer(
                                                            ref = route.ref,
                                                            path = route.path,
                                                            startLine = route.startLine,
                                                            endLine = route.endLine,
                                                            refAndPath =
                                                                route.refAndPath.takeIf { it.isNotBlank() },
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.CodeBrowser> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.CodeBrowser(
                                                            ref = route.ref.takeIf { it.isNotBlank() },
                                                            path = route.path.takeIf { it.isNotBlank() },
                                                            refAndPath =
                                                                route.refAndPath.takeIf { it.isNotBlank() },
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.WorkflowRunDetail> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Actions(
                                                            runId = route.runId,
                                                            jobId = route.jobId,
                                                            attemptNumber = route.attemptNumber,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoActions> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Actions(
                                                            workflowFile = route.workflowFile,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoIssues> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Issues(
                                                            openComposer = route.openComposer,
                                                            preferChooser = route.preferChooser,
                                                            initialTitle = route.initialTitle,
                                                            initialBody = route.initialBody,
                                                            initialLabels = route.initialLabels,
                                                            initialTemplate = route.initialTemplate,
                                                            initialAssignees = route.initialAssignees,
                                                            initialMilestone = route.initialMilestone,
                                                            initialQuery = route.initialQuery,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoPullRequests> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.PullRequests(
                                                            initialQuery = route.initialQuery,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoCommits> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Commits(
                                                            branch = route.branch,
                                                            refAndPath = route.refAndPath,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoCompare> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Compare(
                                                            base = route.base,
                                                            head = route.head,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoDiscussions> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Discussions(
                                                            discussionNumber = route.discussionNumber,
                                                            categorySlug = route.categorySlug,
                                                            openComposer = route.openComposer,
                                                            initialTitle = route.initialTitle,
                                                            initialBody = route.initialBody,
                                                            targetCommentId = route.targetCommentId,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoReleases> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Releases(
                                                            tag = route.tag,
                                                            releaseId = route.releaseId,
                                                            selectLatest = route.selectLatest,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoSecurity> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.Security(
                                                            alertNumber = route.alertNumber,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.RepoSettings> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination = RepoInitialDestination.Settings,
                                                )
                                            }
                                            entry<LitHubRoute.RepoForks> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination = RepoInitialDestination.Forks,
                                                )
                                            }
                                            entry<LitHubRoute.RepoPeople> { route ->
                                                RepoRouteDetailHost(
                                                    routeKey = route,
                                                    owner = route.owner,
                                                    name = route.repo,
                                                    callbacks = repoRouteCallbacks,
                                                    initialDestination =
                                                        RepoInitialDestination.People(
                                                            initialTab = route.initialTab,
                                                        ),
                                                )
                                            }
                                            entry<LitHubRoute.PrDetail> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    PrDetailScreen(
                                                        repoFullName = route.repoFullName,
                                                        prNumber = route.number,
                                                        targetCommentId = route.targetCommentId,
                                                        initialSection =
                                                            when (route.initialSection) {
                                                                PrInitialSection.CONVERSATION ->
                                                                    PrDetailInitialSection.CONVERSATION
                                                                PrInitialSection.COMMITS ->
                                                                    PrDetailInitialSection.COMMITS
                                                                PrInitialSection.CHECKS ->
                                                                    PrDetailInitialSection.CHECKS
                                                            },
                                                        onBack = popBack,
                                                        onRepoClick = onOpenRepo,
                                                        onOpenDiff = onOpenDiff,
                                                        onCommitClick = onOpenCommit,
                                                        onIssueClick = onOpenIssue,
                                                        onUserClick = onOpenUser,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.DiffReview> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    DiffReviewScreen(
                                                        repoFullName = route.repoFullName,
                                                        prNumber = route.number,
                                                        baseSha = route.baseSha,
                                                        headSha = route.headSha,
                                                        targetReviewCommentId = route.targetReviewCommentId,
                                                        targetFileHash = route.targetFileHash,
                                                        targetDiffSide = route.targetDiffSide,
                                                        targetStartLine = route.targetStartLine,
                                                        targetEndLine = route.targetEndLine,
                                                        onBack = popBack,
                                                        onUserClick = onOpenUser,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<IssueDetailRoute> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    IssueDetailScreen(
                                                        owner = route.owner,
                                                        repo = route.repo,
                                                        issueNumber = route.number,
                                                        targetCommentId = route.targetCommentId,
                                                        onBack = popBack,
                                                        onUserClick = onOpenUser,
                                                        onRepoClick = onOpenRepo,
                                                        onIssueClick = onOpenIssue,
                                                        onPrClick = onOpenPr,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSyncSettings = onOpenSyncSettings,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                        onRedirectToPullRequest = { repoFullName, number, commentId ->
                                                            replaceIssueRouteWithPrDetail(
                                                                backStack = detailBackStack,
                                                                issueRoute = route,
                                                                prRoute =
                                                                    LitHubRoute.PrDetail(
                                                                        repoFullName = repoFullName,
                                                                        number = number,
                                                                        targetCommentId = commentId,
                                                                    ),
                                                            )
                                                        },
                                                        onIssueTransferred = { newOwner, newRepo, newNumber ->
                                                            replaceIssueRouteWithTransferredIssue(
                                                                backStack = detailBackStack,
                                                                issueRoute = route,
                                                                transferredRoute =
                                                                    IssueDetailRoute(
                                                                        owner = newOwner,
                                                                        repo = newRepo,
                                                                        number = newNumber,
                                                                    ),
                                                            )
                                                        },
                                                    )
                                                }
                                            }
                                            entry<UserProfileRoute> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    UserProfileScreen(
                                                        username = route.username,
                                                        initialTab =
                                                            UserProfileTab.entries.getOrElse(route.initialTab) {
                                                                UserProfileTab.OVERVIEW
                                                            },
                                                        initialSocialSegment =
                                                            UserSocialSegment.entries.getOrElse(
                                                                route.initialSocialSegment,
                                                            ) {
                                                                UserSocialSegment.FOLLOWERS
                                                            },
                                                        onBack = popBack,
                                                        onRepoClick = onOpenRepo,
                                                        onOpenPr = onOpenPrComment,
                                                        onOpenPrReviewComment = onOpenPrReviewComment,
                                                        onOpenIssue = onOpenIssueComment,
                                                        onOpenRelease = onOpenRelease,
                                                        onOpenCommit = onOpenCommit,
                                                        onOpenDiscussions = onOpenDiscussions,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenGist = onOpenGist,
                                                        gistMutationVersion = gistMutationVersion,
                                                        onUserClick = { username ->
                                                            if (username.isNotBlank() &&
                                                                !username.equals(
                                                                    route.username,
                                                                    ignoreCase = true,
                                                                )
                                                            ) {
                                                                pushDetail(UserProfileRoute(username))
                                                            }
                                                        },
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<GistDetailRoute> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    GistDetailScreen(
                                                        gistId = route.gistId,
                                                        owner = route.owner,
                                                        onBack = popBack,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onUserClick = onOpenUser,
                                                        onGistMutated = { gistMutationVersion++ },
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.Search> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    SearchScreen(
                                                        initialQuery = route.query,
                                                        initialScope = route.scope,
                                                        initialIssuePrStateFilter = route.issuePrStateFilter,
                                                        initialIssuePrSort = route.issuePrSort,
                                                        autoFocusSearch = route.query.isNullOrBlank(),
                                                        isStandaloneSearch = true,
                                                        onBack = popBack,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenPr = onOpenPr,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenCommit = onOpenCommit,
                                                        onOpenCodeViewer = onOpenCodeViewer,
                                                        modifier =
                                                            Modifier
                                                                .fillMaxSize()
                                                                .windowInsetsPadding(detailTopSafeInsets)
                                                                .navigationBarsPadding()
                                                                .imePadding(),
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.Settings> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    SettingsRouteScreen(
                                                        onBack = popBack,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onAddAccount = currentOnAddAccount,
                                                        initialCategory = settingsInitialCategory,
                                                        categoryNavigationToken = settingsCategoryNavToken,
                                                        onActiveCategoryChanged = { activeSettingsCategory = it },
                                                        modifier =
                                                            Modifier
                                                                .fillMaxSize()
                                                                .windowInsetsPadding(detailTopSafeInsets)
                                                                .navigationBarsPadding(),
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.SavedReplies> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    SavedRepliesScreen(
                                                        onBack = popBack,
                                                    )
                                                }
                                            }
                                        },
                                )
                            }
                        }
                    }

                AdaptiveShellBody(
                    shellWidthClass = shellWidthClass,
                    isShowingDetail = isShowingDetail,
                    isDetailFullWidth = isDetailFullWidth,
                    isNavReady = isNavReady,
                    selectedTab = selectedTab,
                    unreadNotificationCountFlow = unreadNotificationCountFlow,
                    hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                    navLabelStyle = navLabelStyle,
                    topSafeInsets = topSafeInsets,
                    bottomBarPadding = bottomBarPadding,
                    onRailTabClick = { tab ->
                        val switched = onSelectPrimaryTab(tab)
                        if (switched && selectedTab != tab && hapticFeedbackEnabled) {
                            haptics.segmentTick()
                        }
                    },
                    onToggleDetailFullWidth = onToggleDetailFullWidth,
                    tabsPaneContent = tabsPaneContent,
                    detailNavDisplay = detailNavDisplay,
                )
            }
        }
    }
}

internal val MEDIUM_WIDTH_BREAKPOINT = 600.dp
internal val EXPANDED_WIDTH_BREAKPOINT = 840.dp

internal enum class ShellWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

internal fun shellWidthClassFor(width: Dp): ShellWidthClass =
    when {
        width >= EXPANDED_WIDTH_BREAKPOINT -> ShellWidthClass.EXPANDED
        width >= MEDIUM_WIDTH_BREAKPOINT -> ShellWidthClass.MEDIUM
        else -> ShellWidthClass.COMPACT
    }

internal fun shouldShowShellBottomBar(
    shellWidthClass: ShellWidthClass,
    isShowingDetail: Boolean,
): Boolean = shellWidthClass == ShellWidthClass.COMPACT && !isShowingDetail

private class RepoContentCallbacks(
    val onOpenPr: (repoFullName: String, number: Int) -> Unit,
    val onOpenCodeBrowser: (owner: String, repo: String, ref: String) -> Unit,
    val onIssueClick: (owner: String, repo: String, number: Int) -> Unit,
    val onOpenRepo: (owner: String, name: String) -> Unit,
)

private class RepoNavigationCallbacks(
    val onBack: () -> Unit,
    val onOpenTopic: (String) -> Unit,
    val onUserClick: (String) -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onOpenSavedReplies: () -> Unit,
)

private class RepoRouteCallbacks(
    val content: RepoContentCallbacks,
    val navigation: RepoNavigationCallbacks,
)

@Composable
private fun RepoRouteDetailHost(
    routeKey: NavKey,
    owner: String,
    name: String,
    callbacks: RepoRouteCallbacks,
    initialDestination: RepoInitialDestination = RepoInitialDestination.Overview,
) {
    DetailScreenContainer(routeKey = routeKey) {
        RepoScreen(
            owner = owner,
            name = name,
            initialDestination = initialDestination,
            onBack = callbacks.navigation.onBack,
            onOpenPr = callbacks.content.onOpenPr,
            onOpenCodeBrowser = callbacks.content.onOpenCodeBrowser,
            onOpenTopic = callbacks.navigation.onOpenTopic,
            onUserClick = callbacks.navigation.onUserClick,
            onIssueClick = callbacks.content.onIssueClick,
            onOpenRepo = callbacks.content.onOpenRepo,
            onOpenUrl = callbacks.navigation.onOpenUrl,
            onOpenSavedReplies = callbacks.navigation.onOpenSavedReplies,
        )
    }
}

internal val MEDIUM_SINGLE_PANE_MAX_WIDTH = 640.dp
internal val EXPANDED_SINGLE_PANE_MAX_WIDTH = 840.dp
internal const val DETAIL_PANE_EXPAND_TOGGLE_TEST_TAG = "detail_pane_expand_toggle"
private const val EXPANDED_LIST_PANE_WEIGHT = 0.42f
private const val EXPANDED_DETAIL_PANE_WEIGHT = 0.58f
private const val PANE_VISIBILITY_EPSILON = 0.001f
private val RAIL_TOP_SPACER_HEIGHT = 12.dp
private val RAIL_BOTTOM_SPACER_HEIGHT = 12.dp
private val PANE_DIVIDER_THICKNESS = 0.5.dp

internal fun replaceIssueRouteWithPrDetail(
    backStack: MutableList<NavKey>,
    issueRoute: IssueDetailRoute,
    prRoute: LitHubRoute.PrDetail,
): Boolean {
    val index = backStack.lastIndexOf(issueRoute)
    if (index < 0) return false
    backStack[index] = prRoute
    return true
}

internal fun replaceIssueRouteWithTransferredIssue(
    backStack: MutableList<NavKey>,
    issueRoute: IssueDetailRoute,
    transferredRoute: IssueDetailRoute,
): Boolean {
    val index = backStack.lastIndexOf(issueRoute)
    if (index < 0) return false
    backStack[index] = transferredRoute
    return true
}

internal fun selectPrimaryTabWithGuard(
    tab: TopLevelTab,
    detailStackSize: () -> Int,
    backDispatcher: OnBackPressedDispatcher?,
    clearDetailStack: () -> Unit,
    selectTab: (TopLevelTab) -> Unit,
): Boolean {
    val sizeBefore = detailStackSize()
    if (sizeBefore <= 1) {
        selectTab(tab)
        return true
    }
    if (backDispatcher?.hasEnabledCallbacks() == true) {
        backDispatcher.onBackPressed()
        if (detailStackSize() >= sizeBefore) {
            return false
        }
    }
    clearDetailStack()
    selectTab(tab)
    return true
}

@Composable
internal fun AdaptiveShellBody(
    shellWidthClass: ShellWidthClass,
    isShowingDetail: Boolean,
    isNavReady: Boolean,
    selectedTab: TopLevelTab,
    unreadNotificationCount: Int,
    hideSocialMetrics: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    topSafeInsets: WindowInsets,
    bottomBarPadding: Dp,
    onRailTabClick: (TopLevelTab) -> Unit,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
    isDetailFullWidth: Boolean = false,
    onToggleDetailFullWidth: (() -> Unit)? = null,
    startCutoutInsets: WindowInsets = WindowInsets.displayCutout.only(WindowInsetsSides.Start),
) {
    val unreadNotificationCountFlow = remember { MutableStateFlow(unreadNotificationCount) }
    SideEffect {
        unreadNotificationCountFlow.value = unreadNotificationCount
    }
    AdaptiveShellBody(
        shellWidthClass = shellWidthClass,
        isShowingDetail = isShowingDetail,
        isNavReady = isNavReady,
        selectedTab = selectedTab,
        unreadNotificationCountFlow = unreadNotificationCountFlow,
        hideSocialMetrics = hideSocialMetrics,
        navLabelStyle = navLabelStyle,
        topSafeInsets = topSafeInsets,
        bottomBarPadding = bottomBarPadding,
        onRailTabClick = onRailTabClick,
        tabsPaneContent = tabsPaneContent,
        detailNavDisplay = detailNavDisplay,
        isDetailFullWidth = isDetailFullWidth,
        onToggleDetailFullWidth = onToggleDetailFullWidth,
        startCutoutInsets = startCutoutInsets,
    )
}

@Composable
internal fun AdaptiveShellBody(
    shellWidthClass: ShellWidthClass,
    isShowingDetail: Boolean,
    isNavReady: Boolean,
    selectedTab: TopLevelTab,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    topSafeInsets: WindowInsets,
    bottomBarPadding: Dp,
    onRailTabClick: (TopLevelTab) -> Unit,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
    isDetailFullWidth: Boolean = false,
    onToggleDetailFullWidth: (() -> Unit)? = null,
    startCutoutInsets: WindowInsets = WindowInsets.displayCutout.only(WindowInsetsSides.Start),
) {
    if (shellWidthClass == ShellWidthClass.COMPACT) {
        CompactAdaptiveShellBody(
            isShowingDetail = isShowingDetail,
            isNavReady = isNavReady,
            topSafeInsets = topSafeInsets,
            bottomBarPadding = bottomBarPadding,
            tabsPaneContent = tabsPaneContent,
            detailNavDisplay = detailNavDisplay,
        )
        return
    }
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomBarPadding)
                .consumeWindowInsets(PaddingValues(bottom = bottomBarPadding)),
    ) {
        AdaptiveShellNavigationRail(
            selectedTab = selectedTab,
            unreadNotificationCountFlow = unreadNotificationCountFlow,
            hideSocialMetrics = hideSocialMetrics,
            navLabelStyle = navLabelStyle,
            topSafeInsets = topSafeInsets,
            startCutoutInsets = startCutoutInsets,
            showDetailExpandToggle = shellWidthClass == ShellWidthClass.EXPANDED && isShowingDetail,
            isDetailFullWidth = isDetailFullWidth,
            onRailTabClick = onRailTabClick,
            onToggleDetailFullWidth = onToggleDetailFullWidth,
        )
        if (shellWidthClass == ShellWidthClass.MEDIUM) {
            MediumAdaptiveShellPanes(
                isShowingDetail = isShowingDetail,
                isNavReady = isNavReady,
                topSafeInsets = topSafeInsets,
                tabsPaneContent = tabsPaneContent,
                detailNavDisplay = detailNavDisplay,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        } else {
            ExpandedAdaptiveShellPanes(
                isShowingDetail = isShowingDetail,
                isDetailFullWidth = isDetailFullWidth,
                isNavReady = isNavReady,
                topSafeInsets = topSafeInsets,
                tabsPaneContent = tabsPaneContent,
                detailNavDisplay = detailNavDisplay,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun CompactAdaptiveShellBody(
    isShowingDetail: Boolean,
    isNavReady: Boolean,
    topSafeInsets: WindowInsets,
    bottomBarPadding: Dp,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        tabsPaneContent(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(topSafeInsets)
                .padding(bottom = bottomBarPadding)
                .consumeWindowInsets(PaddingValues(bottom = bottomBarPadding)),
        )
        if (isNavReady || isShowingDetail) {
            detailNavDisplay(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomBarPadding)
                    .consumeWindowInsets(PaddingValues(bottom = bottomBarPadding)),
            )
        }
    }
}

@Composable
private fun AdaptiveShellNavigationRail(
    selectedTab: TopLevelTab,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    topSafeInsets: WindowInsets,
    startCutoutInsets: WindowInsets,
    showDetailExpandToggle: Boolean,
    isDetailFullWidth: Boolean,
    onRailTabClick: (TopLevelTab) -> Unit,
    onToggleDetailFullWidth: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    NavigationRail(
        containerColor = extended.cardSurface,
        modifier =
            Modifier
                .fillMaxHeight()
                .windowInsetsPadding(topSafeInsets)
                .windowInsetsPadding(startCutoutInsets)
                .navigationBarsPadding(),
    ) {
        Spacer(modifier = Modifier.height(RAIL_TOP_SPACER_HEIGHT))
        TopLevelTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = selectedTab == tab,
                onClick = { onRailTabClick(tab) },
                icon = {
                    AdaptiveShellRailTabIcon(
                        tab = tab,
                        unreadNotificationCountFlow = unreadNotificationCountFlow,
                        hideSocialMetrics = hideSocialMetrics,
                        cutoutColor = extended.cardSurface,
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = navLabelStyle,
                        maxLines = 1,
                    )
                },
            )
        }
        if (onToggleDetailFullWidth != null) {
            Spacer(modifier = Modifier.weight(1f))
            DetailPaneExpandToggle(
                visible = showDetailExpandToggle,
                isDetailFullWidth = isDetailFullWidth,
                onClick = onToggleDetailFullWidth,
            )
            Spacer(modifier = Modifier.height(RAIL_BOTTOM_SPACER_HEIGHT))
        }
    }
}

@Composable
private fun DetailPaneExpandToggle(
    visible: Boolean,
    isDetailFullWidth: Boolean,
    onClick: () -> Unit,
) {
    val reducedMotion = LitHubTheme.reducedMotion
    AnimatedVisibility(
        visible = visible,
        enter = LitHubMotion.fadeEnter(reducedMotion = reducedMotion),
        exit = LitHubMotion.fadeExit(reducedMotion = reducedMotion),
    ) {
        LitHubIconActionButton(
            imageVector = if (isDetailFullWidth) LitHubIcons.CloseFullscreen else LitHubIcons.OpenInFull,
            contentDescription =
                stringResource(
                    if (isDetailFullWidth) {
                        R.string.shell_collapse_detail_pane
                    } else {
                        R.string.shell_expand_detail_pane
                    },
                ),
            onClick = onClick,
            modifier = Modifier.testTag(DETAIL_PANE_EXPAND_TOGGLE_TEST_TAG),
        )
    }
}

@Composable
private fun MediumAdaptiveShellPanes(
    isShowingDetail: Boolean,
    isNavReady: Boolean,
    topSafeInsets: WindowInsets,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(topSafeInsets)
                    .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            tabsPaneContent(
                Modifier
                    .fillMaxHeight()
                    .widthIn(max = MEDIUM_SINGLE_PANE_MAX_WIDTH)
                    .fillMaxWidth(),
            )
        }
        if (isNavReady || isShowingDetail) {
            detailNavDisplay(Modifier.fillMaxSize())
        }
    }
}

private data class ExpandedPaneLayoutSpec(
    val showTabs: Boolean,
    val showDivider: Boolean,
    val showDetail: Boolean,
    val tabsMeasureWidth: Int,
    val tabsPlacedWidth: Int,
    val dividerWidth: Int,
    val detailWidth: Int,
)

private fun computeExpandedPaneLayout(
    totalWidth: Int,
    detailFraction: Float,
    isShowingDetail: Boolean,
    dividerThicknessPx: Int,
): ExpandedPaneLayoutSpec {
    val clampedDetail = detailFraction.coerceIn(0f, 1f)
    val tabsFraction = (1f - clampedDetail).coerceIn(0f, 1f)
    val showTabs = tabsFraction > PANE_VISIBILITY_EPSILON
    val showDetail = isShowingDetail || clampedDetail > PANE_VISIBILITY_EPSILON
    val showDivider = showTabs && showDetail
    val dividerWidth = if (showDivider) dividerThicknessPx.coerceAtLeast(1) else 0
    val availableWidth = (totalWidth - dividerWidth).coerceAtLeast(0)
    val detailWidth =
        if (showDetail) (availableWidth * clampedDetail).roundToInt().coerceIn(0, availableWidth) else 0
    val tabsWidth = if (showTabs) (availableWidth - detailWidth).coerceAtLeast(0) else 0
    val fallbackTabsWidth = (totalWidth * EXPANDED_LIST_PANE_WEIGHT).roundToInt().coerceAtLeast(0)
    return ExpandedPaneLayoutSpec(
        showTabs = showTabs,
        showDivider = showDivider,
        showDetail = showDetail && detailWidth > 0,
        tabsMeasureWidth = if (showTabs) tabsWidth else fallbackTabsWidth,
        tabsPlacedWidth = tabsWidth,
        dividerWidth = dividerWidth,
        detailWidth = detailWidth,
    )
}

@Composable
private fun rememberExpandedPaneMotionState(
    isShowingDetail: Boolean,
    isDetailFullWidth: Boolean,
): Pair<androidx.compose.runtime.State<Float>, androidx.compose.runtime.State<Float>> {
    val reducedMotion = LitHubTheme.reducedMotion
    val targetDetailFraction =
        when {
            !isShowingDetail -> 0f
            isDetailFullWidth -> 1f
            else -> EXPANDED_DETAIL_PANE_WEIGHT
        }
    val detailFractionState =
        animateFloatAsState(
            targetValue = targetDetailFraction,
            animationSpec = LitHubMotion.spatialSpec(reducedMotion = reducedMotion),
            label = "expanded-detail-pane-fraction",
        )
    val detailAlphaState =
        animateFloatAsState(
            targetValue = if (isShowingDetail) 1f else 0f,
            animationSpec = LitHubMotion.effectsSpec(fast = false, reducedMotion = reducedMotion),
            label = "expanded-detail-pane-alpha",
        )
    return detailFractionState to detailAlphaState
}

@Composable
private fun ExpandedAdaptiveShellPanes(
    isShowingDetail: Boolean,
    isDetailFullWidth: Boolean,
    isNavReady: Boolean,
    topSafeInsets: WindowInsets,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val (detailFractionState, detailAlphaState) =
        rememberExpandedPaneMotionState(isShowingDetail, isDetailFullWidth)
    val tabsContentModifier =
        if (isShowingDetail && !isDetailFullWidth) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxHeight().widthIn(max = EXPANDED_SINGLE_PANE_MAX_WIDTH).fillMaxWidth()
        }
    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier.windowInsetsPadding(topSafeInsets).navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                tabsPaneContent(tabsContentModifier)
            }
            VerticalDivider(thickness = PANE_DIVIDER_THICKNESS, color = extended.hairline)
            Box(modifier = Modifier.clipToBounds().graphicsLayer { alpha = detailAlphaState.value }) {
                if (isNavReady || isShowingDetail) {
                    detailNavDisplay(Modifier.fillMaxSize())
                }
            }
        },
    ) { measurables, constraints ->
        val totalHeight = constraints.maxHeight
        val spec =
            computeExpandedPaneLayout(
                totalWidth = constraints.maxWidth,
                detailFraction = detailFractionState.value,
                isShowingDetail = isShowingDetail,
                dividerThicknessPx = PANE_DIVIDER_THICKNESS.roundToPx(),
            )
        val tabsPlaceable = measurables[0].measure(Constraints.fixed(spec.tabsMeasureWidth, totalHeight))
        val dividerPlaceable = measurables[1].measure(Constraints.fixed(spec.dividerWidth, totalHeight))
        val detailPlaceable = measurables[2].measure(Constraints.fixed(spec.detailWidth, totalHeight))
        layout(constraints.maxWidth, totalHeight) {
            if (spec.showTabs) tabsPlaceable.placeRelative(0, 0)
            if (spec.showDivider) dividerPlaceable.placeRelative(spec.tabsPlacedWidth, 0)
            if (spec.showDetail) detailPlaceable.placeRelative(spec.tabsPlacedWidth + spec.dividerWidth, 0)
        }
    }
}

@Composable
private fun AdaptiveShellRailTabIcon(
    tab: TopLevelTab,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    cutoutColor: Color,
) {
    val unreadCount =
        if (tab == TopLevelTab.INBOX) {
            unreadNotificationCountFlow.collectAsStateWithLifecycle().value
        } else {
            0
        }
    NavTabIconWithBadge(
        tab = tab,
        tint = null,
        unreadCount = unreadCount,
        hideSocialMetrics = hideSocialMetrics,
        cutoutColor = cutoutColor,
        accessibilityLabel =
            navTabContentDescription(
                tab = tab,
                unreadCount = unreadCount,
                hideSocialMetrics = hideSocialMetrics,
            ),
    )
}

private const val SHELL_FLOW_STOP_TIMEOUT_MS = 5_000L

@Immutable
internal data class ShellOfflineCounts(
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
)

internal fun Flow<List<OfflinePendingAction>>.toShellOfflineCountsStateFlow(
    scope: CoroutineScope,
): StateFlow<ShellOfflineCounts> =
    map { actions ->
        ShellOfflineCounts(
            pendingCount = actions.count { it.status == OfflinePendingAction.STATUS_PENDING },
            failedCount = actions.count { it.status == OfflinePendingAction.STATUS_FAILED },
        )
    }.distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(SHELL_FLOW_STOP_TIMEOUT_MS),
            initialValue = ShellOfflineCounts(),
        )

internal fun Flow<Int>.toShellUnreadCountStateFlow(scope: CoroutineScope): StateFlow<Int> =
    distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(SHELL_FLOW_STOP_TIMEOUT_MS),
            initialValue = 0,
        )

@Composable
internal fun ShellSnackbarHost(
    hostState: SnackbarHostState,
    isPostFirstFrame: Boolean,
    showBottomBar: Boolean,
    offlineCountsFlow: StateFlow<ShellOfflineCounts>,
    selectedTab: TopLevelTab,
    isShowingDetail: Boolean,
    isExpandedWidth: Boolean,
    topDetailRoute: Any?,
    activeSettingsCategory: SettingsCategory?,
    isDetailFullWidth: Boolean,
) {
    if (!isPostFirstFrame) return
    val offlineCounts by offlineCountsFlow.collectAsStateWithLifecycle()
    val showShellOfflineBanner =
        shouldShowShellOfflineSyncBanner(
            ShellOfflineSyncBannerContext(
                pendingCount = offlineCounts.pendingCount,
                failedCount = offlineCounts.failedCount,
                selectedTab = selectedTab,
                isShowingDetail = isShowingDetail,
                isExpandedWidth = isExpandedWidth,
                topDetailRoute = topDetailRoute,
                activeSettingsCategory = activeSettingsCategory,
                isDetailFullWidth = isDetailFullWidth,
            ),
        )
    LitHubSnackbarHost(
        hostState = hostState,
        windowInsets =
            if (showBottomBar || showShellOfflineBanner) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.navigationBars
            },
    )
}

@Composable
internal fun ShellOfflineSyncBannerHost(
    offlineCountsFlow: StateFlow<ShellOfflineCounts>,
    showBottomBar: Boolean,
    selectedTab: TopLevelTab,
    isShowingDetail: Boolean,
    isExpandedWidth: Boolean,
    topDetailRoute: Any?,
    activeSettingsCategory: SettingsCategory?,
    isDetailFullWidth: Boolean,
    onOpenSyncSettings: () -> Unit,
) {
    val offlineCounts by offlineCountsFlow.collectAsStateWithLifecycle()
    val showShellOfflineBanner =
        shouldShowShellOfflineSyncBanner(
            ShellOfflineSyncBannerContext(
                pendingCount = offlineCounts.pendingCount,
                failedCount = offlineCounts.failedCount,
                selectedTab = selectedTab,
                isShowingDetail = isShowingDetail,
                isExpandedWidth = isExpandedWidth,
                topDetailRoute = topDetailRoute,
                activeSettingsCategory = activeSettingsCategory,
                isDetailFullWidth = isDetailFullWidth,
            ),
        )
    LitHubOfflineSyncBanner(
        pendingCount = if (showShellOfflineBanner) offlineCounts.pendingCount else 0,
        failedCount = if (showShellOfflineBanner) offlineCounts.failedCount else 0,
        onOpenSyncSettings = onOpenSyncSettings,
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (showShellOfflineBanner && !showBottomBar) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    },
                ),
    )
}

@Composable
internal fun ShellCompactBottomBar(
    selectedTab: TopLevelTab,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    reducedMotion: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    onTabClick: (TopLevelTab) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        color = extended.cardSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopLevelTab.entries.forEach { tab ->
                    CompactBottomBarTabItem(
                        tab = tab,
                        selected = selectedTab == tab,
                        unreadNotificationCountFlow = unreadNotificationCountFlow,
                        hideSocialMetrics = hideSocialMetrics,
                        reducedMotion = reducedMotion,
                        navLabelStyle = navLabelStyle,
                        onClick = { onTabClick(tab) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun RowScope.CompactBottomBarTabItem(
    tab: TopLevelTab,
    selected: Boolean,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    reducedMotion: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val interactionSource = remember { MutableInteractionSource() }
    val itemColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                extended.textTertiary
            },
        animationSpec = if (reducedMotion) snap() else LitHubMotion.ColorSpec,
        label = "bottom-nav-item-color",
    )
    val unreadCount =
        if (tab == TopLevelTab.INBOX) {
            unreadNotificationCountFlow.collectAsStateWithLifecycle().value
        } else {
            0
        }
    val tabContentDescription =
        navTabContentDescription(
            tab = tab,
            unreadCount = unreadCount,
            hideSocialMetrics = hideSocialMetrics,
        )
    Column(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .lithubPressScale(interactionSource, pressedScale = 0.94f)
                .semantics(mergeDescendants = true) {
                    contentDescription = tabContentDescription
                }.selectable(
                    selected = selected,
                    onClick = onClick,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NavTabIconWithBadge(
            tab = tab,
            tint = itemColor,
            unreadCount = unreadCount,
            hideSocialMetrics = hideSocialMetrics,
            cutoutColor = extended.cardSurface,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = stringResource(tab.labelRes),
            style = navLabelStyle,
            color = itemColor,
            maxLines = 1,
        )
    }
}

internal data class ShellOfflineSyncBannerContext(
    val pendingCount: Int,
    val failedCount: Int,
    val selectedTab: TopLevelTab,
    val isShowingDetail: Boolean,
    val isExpandedWidth: Boolean,
    val topDetailRoute: Any?,
    val activeSettingsCategory: SettingsCategory?,
    val isDetailFullWidth: Boolean = false,
)

internal fun shouldShowShellOfflineSyncBanner(context: ShellOfflineSyncBannerContext): Boolean {
    val hasQueuedActions = context.pendingCount > 0 || context.failedCount > 0
    val isOnIssueDetail = context.isShowingDetail && context.topDetailRoute is IssueDetailRoute
    val isOnSyncSettings =
        context.isShowingDetail &&
            context.topDetailRoute is LitHubRoute.Settings &&
            context.activeSettingsCategory == SettingsCategory.SYNC_STORAGE
    val isInboxVisible =
        (!context.isShowingDetail || (context.isExpandedWidth && !context.isDetailFullWidth)) &&
            context.selectedTab == TopLevelTab.INBOX
    return hasQueuedActions && !isOnIssueDetail && !isOnSyncSettings && !isInboxVisible
}

internal data class ShellKeyShortcutCallbacks(
    val onOpenSearch: () -> Unit,
    val onSelectTab: (TopLevelTab) -> Unit,
    val onPopBack: () -> Unit,
)

internal fun handleAddAccountOverlayPreviewKeyEvent(
    keyEvent: KeyEvent,
    showAddAccountOverlay: Boolean,
    onDismiss: () -> Unit,
): Boolean {
    val shouldDismiss =
        showAddAccountOverlay &&
            keyEvent.type == KeyEventType.KeyDown &&
            keyEvent.key == Key.Escape
    if (shouldDismiss) {
        onDismiss()
    }
    return shouldDismiss
}

internal fun handleShellPreviewKeyEvent(
    keyEvent: KeyEvent,
    isAppLocked: Boolean,
    isShowingDetail: Boolean,
    backDispatcher: OnBackPressedDispatcher?,
    callbacks: ShellKeyShortcutCallbacks,
): Boolean {
    if (keyEvent.type != KeyEventType.KeyDown || isAppLocked) return false
    val hasMod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
    return when {
        hasMod && keyEvent.key == Key.K -> {
            callbacks.onOpenSearch()
            true
        }
        hasMod && keyEvent.key == Key.One -> {
            callbacks.onSelectTab(TopLevelTab.TODAY)
            true
        }
        hasMod && keyEvent.key == Key.Two -> {
            callbacks.onSelectTab(TopLevelTab.INBOX)
            true
        }
        hasMod && keyEvent.key == Key.Three -> {
            callbacks.onSelectTab(TopLevelTab.EXPLORE)
            true
        }
        hasMod && keyEvent.key == Key.Four -> {
            callbacks.onSelectTab(TopLevelTab.PROFILE)
            true
        }
        keyEvent.key == Key.Escape -> {
            when {
                backDispatcher?.hasEnabledCallbacks() == true -> {
                    backDispatcher.onBackPressed()
                    true
                }
                isShowingDetail -> {
                    callbacks.onPopBack()
                    true
                }
                else -> false
            }
        }
        else -> false
    }
}

@Composable
internal fun KeepAliveTopLevelTabs(
    selectedTab: TopLevelTab,
    saveableStateHolder: androidx.compose.runtime.saveable.SaveableStateHolder,
    modifier: Modifier = Modifier,
    isObscured: Boolean = false,
    content: @Composable (TopLevelTab) -> Unit,
) {
    val mountedTabs = remember { mutableStateListOf<TopLevelTab>().apply { add(selectedTab) } }
    LaunchedEffect(selectedTab) {
        if (selectedTab !in mountedTabs) {
            mountedTabs.add(selectedTab)
        }
    }
    val parentLifecycleOwner = LocalLifecycleOwner.current
    val backgroundColor = MaterialTheme.colorScheme.background
    val reducedMotion = LitHubTheme.reducedMotion

    var lastDisplayedTab by remember { mutableStateOf(selectedTab) }
    var outgoingTab by remember { mutableStateOf<TopLevelTab?>(null) }
    var transitionDirection by remember { mutableIntStateOf(0) }
    val slideProgress = remember { Animatable(1f) }
    val alphaProgress = remember { Animatable(1f) }

    val hasPendingSwitch = lastDisplayedTab != selectedTab
    val effectiveOutgoingTab = if (hasPendingSwitch) lastDisplayedTab else outgoingTab
    val effectiveDirection =
        if (hasPendingSwitch) {
            if (selectedTab.ordinal >= lastDisplayedTab.ordinal) 1 else -1
        } else {
            transitionDirection
        }

    LaunchedEffect(selectedTab, reducedMotion) {
        val fromTab = lastDisplayedTab
        if (fromTab == selectedTab) return@LaunchedEffect
        val dir = if (selectedTab.ordinal >= fromTab.ordinal) 1 else -1
        outgoingTab = fromTab
        transitionDirection = dir
        lastDisplayedTab = selectedTab
        if (reducedMotion) {
            slideProgress.snapTo(1f)
            alphaProgress.snapTo(0f)
            alphaProgress.animateTo(
                targetValue = 1f,
                animationSpec = LitHubMotion.FastFloatEffectsSpec,
            )
        } else {
            slideProgress.snapTo(0f)
            alphaProgress.snapTo(0f)
            coroutineScope {
                launch {
                    slideProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = LitHubMotion.DefaultFloatSpatialSpec,
                    )
                }
                launch {
                    alphaProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = LitHubMotion.DefaultFloatEffectsSpec,
                    )
                }
            }
        }
        outgoingTab = null
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds(),
    ) {
        mountedTabs.forEach { tab ->
            key(tab) {
                val isSelected = tab == selectedTab
                val isInteractive = isSelected && !isObscured
                val isOutgoing = !isSelected && tab == effectiveOutgoingTab
                val tabLifecycleOwner = remember { TabLifecycleOwner() }

                DisposableEffect(parentLifecycleOwner, isInteractive) {
                    val parentLifecycle = parentLifecycleOwner.lifecycle
                    tabLifecycleOwner.syncState(parentLifecycle.currentState, isInteractive)
                    val observer =
                        LifecycleEventObserver { _, _ ->
                            tabLifecycleOwner.syncState(parentLifecycle.currentState, isInteractive)
                        }
                    parentLifecycle.addObserver(observer)
                    onDispose {
                        parentLifecycle.removeObserver(observer)
                    }
                }

                DisposableEffect(tabLifecycleOwner) {
                    onDispose {
                        tabLifecycleOwner.syncState(Lifecycle.State.DESTROYED, isActive = false)
                    }
                }

                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .zIndex(
                                when {
                                    isSelected -> 1f
                                    isOutgoing -> 0f
                                    else -> -1f
                                },
                            ).graphicsLayer {
                                scaleX = 1f
                                scaleY = 1f
                                clip = false
                                shadowElevation = 0f
                                val slide =
                                    if (hasPendingSwitch) {
                                        if (reducedMotion) 1f else 0f
                                    } else {
                                        slideProgress.value
                                    }
                                val progressAlpha = if (hasPendingSwitch) 0f else alphaProgress.value
                                val width = size.width
                                when {
                                    isSelected -> {
                                        alpha = progressAlpha
                                        translationX =
                                            if (reducedMotion || effectiveDirection == 0) {
                                                0f
                                            } else {
                                                effectiveDirection * width * 0.22f * (1f - slide)
                                            }
                                    }
                                    isOutgoing -> {
                                        alpha = (1f - progressAlpha * 1.5f).coerceIn(0f, 1f)
                                        translationX =
                                            if (reducedMotion || effectiveDirection == 0) {
                                                0f
                                            } else {
                                                -effectiveDirection * width * 0.14f * slide
                                            }
                                    }
                                    else -> {
                                        alpha = 0f
                                        translationX = 0f
                                    }
                                }
                            }.background(backgroundColor)
                            .focusProperties { canFocus = isInteractive }
                            .then(
                                if (!isInteractive) {
                                    Modifier.pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                                                    it.consume()
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ).semantics {
                                if (!isInteractive) {
                                    hideFromAccessibility()
                                }
                            },
                ) {
                    CompositionLocalProvider(LocalLifecycleOwner provides tabLifecycleOwner) {
                        saveableStateHolder.SaveableStateProvider(key = tab.name) {
                            content(tab)
                        }
                    }
                }
            }
        }
    }
}

private class TabLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle
        get() = registry

    fun syncState(
        parentState: Lifecycle.State,
        isActive: Boolean,
    ) {
        val current = registry.currentState
        if (current == Lifecycle.State.DESTROYED) return
        val target =
            when {
                parentState == Lifecycle.State.DESTROYED -> Lifecycle.State.DESTROYED
                isActive -> parentState
                parentState.isAtLeast(Lifecycle.State.CREATED) -> Lifecycle.State.CREATED
                else -> parentState
            }
        if (current == Lifecycle.State.INITIALIZED && target == Lifecycle.State.DESTROYED) {
            return
        }
        if (current != target) {
            registry.currentState = target
        }
    }
}

@Composable
private fun NavTabIconWithBadge(
    tab: TopLevelTab,
    tint: Color?,
    unreadCount: Int,
    hideSocialMetrics: Boolean,
    cutoutColor: Color,
    accessibilityLabel: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    val showInboxBadge = tab == TopLevelTab.INBOX && unreadCount > 0
    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = tab.icon,
            contentDescription = accessibilityLabel,
            tint = tint ?: androidx.compose.material3.LocalContentColor.current,
            modifier = Modifier.size(22.dp),
        )
        if (showInboxBadge) {
            if (hideSocialMetrics) {
                // Quiet 6dp Things Blue dot with 1.5dp cutout ring (no red, no count)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-1).dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(cutoutColor)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                )
            } else {
                val badgeText = if (unreadCount > 99) "99+" else unreadCount.toString()
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 9.dp, y = (-4).dp)
                            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                            .clip(CircleShape)
                            .background(extended.coral)
                            .border(width = 1.dp, color = cutoutColor, shape = CircleShape)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        style =
                            MaterialTheme.typography.labelSmall.tabularNumbers().copy(
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        color = MaterialTheme.colorScheme.onError,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun navTabContentDescription(
    tab: TopLevelTab,
    unreadCount: Int,
    hideSocialMetrics: Boolean,
): String {
    val label = stringResource(tab.labelRes)
    return when {
        tab == TopLevelTab.INBOX && unreadCount > 0 && hideSocialMetrics ->
            stringResource(R.string.main_nav_new_notifications_cd, label)
        tab == TopLevelTab.INBOX && unreadCount > 0 ->
            "$label, $unreadCount"
        else -> label
    }
}

private enum class NavTransitionKind {
    PUSH,
    POP,
    PREDICTIVE_POP,
}

private class NavTransitionKindHolder {
    var kind by mutableStateOf(NavTransitionKind.PUSH)
}

private val LocalNavTransitionKindHolder = staticCompositionLocalOf<NavTransitionKindHolder?> { null }

@Composable
private fun TabsHostPopScrim(reducedMotion: Boolean) {
    val animScope = LocalNavAnimatedContentScope.current
    val transitionKindHolder = LocalNavTransitionKindHolder.current
    val transitionProgress by animScope.transition.animateFloat(
        transitionSpec = {
            when (transitionKindHolder?.kind) {
                NavTransitionKind.PUSH ->
                    tween(
                        durationMillis = LitHubMotion.ContainerTransformEnterDurationMs,
                        easing = LitHubMotion.EmphasizedDecelerateEasing,
                    )
                NavTransitionKind.POP ->
                    tween(
                        durationMillis = LitHubMotion.ContainerTransformExitDurationMs,
                        easing = LitHubMotion.EmphasizedAccelerateEasing,
                    )
                else ->
                    tween(
                        durationMillis = LitHubMotion.PredictiveBackDurationMs,
                        easing = LinearEasing,
                    )
            }
        },
        label = "tabs-host-scrim",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> 2f
        }
    }
    if (!reducedMotion) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val p = transitionProgress
                        val scrimAlpha =
                            when {
                                p < 0.999f -> (1f - p.coerceIn(0f, 1f)) * LitHubMotion.ContainerTransformScrimAlpha
                                p > 1.001f -> (p - 1f).coerceIn(0f, 1f) * LitHubMotion.ContainerTransformScrimAlpha
                                else -> 0f
                            }
                        if (scrimAlpha > 0.001f) {
                            drawRect(Color.Black.copy(alpha = scrimAlpha))
                        }
                    },
        )
    }
}

@Composable
private fun DetailScreenContainer(
    routeKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val animScope = LocalNavAnimatedContentScope.current
    val transitionKindHolder = LocalNavTransitionKindHolder.current
    val originTracker = LocalLitHubTransitionOriginTracker.current
    val origin =
        remember(routeKey, originTracker) {
            originTracker?.getOrigin(routeKey) ?: LitHubTransitionOrigin()
        }
    val reducedMotion = LitHubTheme.reducedMotion
    val density = LocalDensity.current
    val containerCornerPx = with(density) { LitHubMotion.ContainerTransformCornerRadius.toPx() }
    val containerShadowPx = with(density) { LitHubMotion.ContainerTransformShadowElevation.toPx() }

    val transitionProgress by animScope.transition.animateFloat(
        transitionSpec = {
            when (transitionKindHolder?.kind) {
                NavTransitionKind.PUSH ->
                    tween(
                        durationMillis = LitHubMotion.ContainerTransformEnterDurationMs,
                        easing = LitHubMotion.EmphasizedDecelerateEasing,
                    )
                NavTransitionKind.POP ->
                    tween(
                        durationMillis = LitHubMotion.ContainerTransformExitDurationMs,
                        easing = LitHubMotion.EmphasizedAccelerateEasing,
                    )
                else ->
                    tween(
                        durationMillis = LitHubMotion.PredictiveBackDurationMs,
                        easing = LinearEasing,
                    )
            }
        },
        label = "nav-detail-card-progress",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> 2f
        }
    }

    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .litHubContainerTransformLayer(
                    progress = {
                        val activeKind = transitionKindHolder?.kind ?: NavTransitionKind.PUSH
                        val p = transitionProgress
                        when {
                            activeKind == NavTransitionKind.PUSH && p < 1f -> p.coerceIn(0f, 1f)
                            (
                                activeKind == NavTransitionKind.POP ||
                                    activeKind == NavTransitionKind.PREDICTIVE_POP
                            ) &&
                                p > 1f ->
                                (2f - p).coerceIn(0f, 1f)
                            else -> 1f
                        }
                    },
                    origin = { origin },
                    density = density,
                    cornerRadiusPx = containerCornerPx,
                    shadowElevationPx = containerShadowPx,
                    reducedMotion = reducedMotion,
                ).drawWithContent {
                    drawContent()
                    val activeKind = transitionKindHolder?.kind ?: NavTransitionKind.PUSH
                    val p = transitionProgress
                    if (!reducedMotion) {
                        val scrimAlpha =
                            when {
                                activeKind == NavTransitionKind.PUSH && p > 1.001f ->
                                    (p - 1f).coerceIn(0f, 1f) * LitHubMotion.ContainerTransformScrimAlpha
                                (
                                    activeKind == NavTransitionKind.POP ||
                                        activeKind == NavTransitionKind.PREDICTIVE_POP
                                ) &&
                                    p < 0.999f ->
                                    (1f - p.coerceIn(0f, 1f)) * LitHubMotion.PredictiveBackScrimAlpha
                                else -> 0f
                            }
                        if (scrimAlpha > 0.001f) {
                            drawRect(Color.Black.copy(alpha = scrimAlpha))
                        }
                    }
                },
        color = MaterialTheme.colorScheme.background,
    ) {
        content()
    }
}
