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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import com.lithub.android.navigation.GistDetailRoute
import com.lithub.android.navigation.GitHubDeepLinkParser
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.PrInitialSection
import com.lithub.android.navigation.TabsHostKey
import com.lithub.android.navigation.UserProfileRoute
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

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

    private val pendingSnackbarMessageState = MutableStateFlow<String?>(null)
    private val pendingSnackbarMessage: StateFlow<String?> = pendingSnackbarMessageState.asStateFlow()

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val targetMode =
                if (hide) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
            if (window.attributes.layoutInDisplayCutoutMode != targetMode) {
                window.attributes =
                    window.attributes.apply {
                        layoutInDisplayCutoutMode = targetMode
                    }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val targetMode =
                if (hide) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
            if (window.attributes.layoutInDisplayCutoutMode != targetMode) {
                window.attributes =
                    window.attributes.apply {
                        layoutInDisplayCutoutMode = targetMode
                    }
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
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
                                    LaunchedEffect(pendingSnackbarMessage) {
                                        pendingSnackbarMessage.collect { message ->
                                            if (message == null) return@collect
                                            pendingSnackbarMessageState.value = null
                                            rootSnackbarHostState.showSnackbar(
                                                message = message,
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
                pendingSnackbarMessageState.value = NO_EXTERNAL_BROWSER_MESSAGE
            }
        }
    }
}

private const val NO_EXTERNAL_BROWSER_MESSAGE = "No external browser available to open this link"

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
        is LitHubRoute.DiffReview ->
            if (key.baseSha != null && key.headSha != null) {
                "$base/${key.repoFullName}/pull/${key.number}/changes/" +
                    "${GitHubUrlBuilder.encodeSegment(key.baseSha)}..${GitHubUrlBuilder.encodeSegment(key.headSha)}"
            } else {
                "$base/${key.repoFullName}/pull/${key.number}/files"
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
        is LitHubRoute.CommitDetail ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/commit/" +
                GitHubUrlBuilder.encodeSegment(key.sha)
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
            if (key.jobId != null && key.jobId > 0L) {
                "$repoUrl/actions/runs/${key.runId}/job/${key.jobId}"
            } else {
                "$repoUrl/actions/runs/${key.runId}"
            }
        }
        is LitHubRoute.RepoActions -> shareableRepoActionsUrl(key, webBaseUrl)
        is LitHubRoute.RepoIssues -> shareableRepoIssuesUrl(key, webBaseUrl)
        is LitHubRoute.RepoPullRequests ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/pulls"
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
        is LitHubRoute.RepoDiscussions -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            if (key.discussionNumber != null && key.discussionNumber > 0) {
                "$repoUrl/discussions/${key.discussionNumber}"
            } else {
                "$repoUrl/discussions"
            }
        }
        is LitHubRoute.RepoReleases -> {
            val repoUrl = GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)
            when {
                !key.tag.isNullOrBlank() ->
                    GitHubUrlBuilder.releaseTagUrl(key.owner, key.repo, key.tag, webBaseUrl = webBaseUrl)
                key.selectLatest -> "$repoUrl/releases/latest"
                else -> "$repoUrl/releases"
            }
        }
        is LitHubRoute.RepoSecurity ->
            "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/security"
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

private fun shareableRepoIssuesUrl(
    key: LitHubRoute.RepoIssues,
    webBaseUrl: String,
): String {
    val baseIssuesUrl = "${GitHubUrlBuilder.repoUrl(key.owner, key.repo, webBaseUrl = webBaseUrl)}/issues"
    return when {
        !key.openComposer -> baseIssuesUrl
        key.preferChooser -> "$baseIssuesUrl/new/choose"
        else -> {
            val params =
                buildList {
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
                }
            if (params.isEmpty()) {
                "$baseIssuesUrl/new"
            } else {
                "$baseIssuesUrl/new?${params.joinToString("&")}"
            }
        }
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
    val unreadCountFlow =
        remember(repository) {
            repository
                .get()
                .observeUnreadNotificationCount()
        }
    val unreadNotificationCount by unreadCountFlow.collectAsStateWithLifecycle(initialValue = 0)
    val pendingActionsFlow =
        remember(repository) {
            repository
                .get()
                .observePendingActions()
        }
    val pendingOfflineActions by pendingActionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val shellPendingOfflineCount =
        remember(pendingOfflineActions) {
            pendingOfflineActions.count { it.status == OfflinePendingAction.STATUS_PENDING }
        }
    val shellFailedOfflineCount =
        remember(pendingOfflineActions) {
            pendingOfflineActions.count { it.status == OfflinePendingAction.STATUS_FAILED }
        }
    val shellSnackbarHostState = remember { SnackbarHostState() }
    val shellCoroutineScope = rememberCoroutineScope()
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
    var activeImagePreview by remember { mutableStateOf<MediaPreviewRequest?>(null) }
    val openImagePreview: (MediaPreviewRequest) -> Unit =
        remember {
            { request -> activeImagePreview = request }
        }
    val openExternalUrl: (String) -> Unit =
        remember(
            context,
            openLinksInCustomTabs,
            shellCoroutineScope,
            shellSnackbarHostState,
        ) {
            { url: String ->
                if (!ExternalBrowserLauncher.openUrl(context, url, useCustomTabs = openLinksInCustomTabs)) {
                    shellCoroutineScope.launch {
                        shellSnackbarHostState.showSnackbar(
                            message = NO_EXTERNAL_BROWSER_MESSAGE,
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
                                    message = NO_EXTERNAL_BROWSER_MESSAGE,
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
    val onOpenCodeFile =
        remember(pushDetail) {
            { owner: String, repo: String, path: String, lineNumber: Int? ->
                val cleanPath = path.trim().trim('/')
                if (owner.isNotBlank() && repo.isNotBlank() && cleanPath.isNotEmpty()) {
                    val targetLine = lineNumber?.takeIf { it > 0 }
                    pushDetail(
                        LitHubRoute.CodeViewer(
                            owner = owner,
                            repo = repo,
                            ref = "",
                            path = cleanPath,
                            startLine = targetLine,
                            endLine = targetLine,
                        ),
                    )
                }
            }
        }
    val onOpenCode =
        remember(detailBackStack, selectTab) {
            { _: String, _: String ->
                while (detailBackStack.size > 1) {
                    detailBackStack.removeAt(detailBackStack.lastIndex)
                }
                selectTab(TopLevelTab.EXPLORE)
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

    LaunchedEffect(screenshotEvents, webBaseUrl) {
        screenshotEvents.collect {
            val shareUrl = shareableGitHubUrlFor(detailBackStack.lastOrNull(), webBaseUrl) ?: return@collect
            val result =
                shellSnackbarHostState.showSnackbar(
                    message = "Screenshot captured",
                    actionLabel = "Copy link",
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                if (copyTextToClipboard(context, "GitHub link", shareUrl).copied && hapticFeedbackEnabled) {
                    haptics.confirm()
                }
            }
        }
    }

    val isExpandedWidth =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        } >= EXPANDED_WIDTH_BREAKPOINT
    val showBottomBar = !isExpandedWidth && !isShowingDetail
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
            val topDetailRoute = detailBackStack.lastOrNull()
            val showShellOfflineBanner =
                shouldShowShellOfflineSyncBanner(
                    ShellOfflineSyncBannerContext(
                        pendingCount = shellPendingOfflineCount,
                        failedCount = shellFailedOfflineCount,
                        selectedTab = selectedTab,
                        isShowingDetail = isShowingDetail,
                        isExpandedWidth = isExpandedWidth,
                        topDetailRoute = topDetailRoute,
                        activeSettingsCategory = activeSettingsCategory,
                    ),
                )
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    if (isPostFirstFrame) {
                        LitHubSnackbarHost(
                            hostState = shellSnackbarHostState,
                            windowInsets =
                                if (showBottomBar || showShellOfflineBanner) {
                                    WindowInsets(0, 0, 0, 0)
                                } else {
                                    WindowInsets.navigationBars
                                },
                        )
                    }
                },
                bottomBar = {
                    val bottomBarReducedMotion = LitHubTheme.reducedMotion
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LitHubOfflineSyncBanner(
                            pendingCount = if (showShellOfflineBanner) shellPendingOfflineCount else 0,
                            failedCount = if (showShellOfflineBanner) shellFailedOfflineCount else 0,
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
                        AnimatedVisibility(
                            visible = showBottomBar,
                            enter = LitHubMotion.bottomBarEnter(reducedMotion = bottomBarReducedMotion),
                            exit = LitHubMotion.bottomBarExit(reducedMotion = bottomBarReducedMotion),
                        ) {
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
                                            val selected = selectedTab == tab
                                            val interactionSource = remember { MutableInteractionSource() }
                                            val itemColor by animateColorAsState(
                                                targetValue =
                                                    if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        extended.textTertiary
                                                    },
                                                animationSpec =
                                                    if (reducedMotion) snap() else LitHubMotion.ColorSpec,
                                                label = "bottom-nav-item-color",
                                            )
                                            val tabContentDescription =
                                                navTabContentDescription(
                                                    tab = tab,
                                                    unreadCount = unreadNotificationCount,
                                                    hideSocialMetrics = zenMode.isHideSocialMetricsActive,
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
                                                            onClick = {
                                                                if (!selected &&
                                                                    onSelectPrimaryTab(tab) &&
                                                                    hapticFeedbackEnabled
                                                                ) {
                                                                    haptics.segmentTick()
                                                                }
                                                            },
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
                                                    unreadCount = unreadNotificationCount,
                                                    hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                                                    cutoutColor = extended.cardSurface,
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text =
                                                        androidx.compose.ui.res
                                                            .stringResource(tab.labelRes),
                                                    style = navLabelStyle,
                                                    color = itemColor,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                val bottomBarPadding = innerPadding.calculateBottomPadding()
                val navTransitionKindHolder = remember { NavTransitionKindHolder() }
                val currentSelectedTab by rememberUpdatedState(selectedTab)
                val currentIsExpandedWidth by rememberUpdatedState(isExpandedWidth)
                val currentIsShowingDetail by rememberUpdatedState(isShowingDetail)
                val currentOnOpenUrl by rememberUpdatedState(onOpenUrl)
                val currentOnAddAccount by rememberUpdatedState(onAddAccount)

                val tabsPaneContent =
                    remember {
                        movableContentOf<Modifier> { paneModifier ->
                            KeepAliveTopLevelTabs(
                                selectedTab = currentSelectedTab,
                                saveableStateHolder = saveableStateHolder,
                                isObscured = !currentIsExpandedWidth && currentIsShowingDetail,
                                modifier = paneModifier,
                            ) { tab ->
                                when (tab) {
                                    TopLevelTab.TODAY ->
                                        TodayScreen(
                                            onOpenRepo = onOpenRepo,
                                            onOpenPr = onOpenPr,
                                            onOpenPrComment = onOpenPrComment,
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
                                            onOpenCodeFile = onOpenCodeFile,
                                        )
                                    TopLevelTab.PROFILE ->
                                        ProfileScreen(
                                            onOpenUserProfile = onOpenUserProfile,
                                            onOpenRepo = onOpenRepo,
                                            onOpenPr = onOpenPr,
                                            onOpenPrComment = onOpenPrComment,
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
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.name,
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.CommitDetail> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.CommitDetail(
                                                                sha = route.sha,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.CodeViewer> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.CodeViewer(
                                                                ref = route.ref,
                                                                path = route.path,
                                                                startLine = route.startLine,
                                                                endLine = route.endLine,
                                                                refAndPath =
                                                                    route.refAndPath.takeIf { it.isNotBlank() },
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.CodeBrowser> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.CodeBrowser(
                                                                ref = route.ref.takeIf { it.isNotBlank() },
                                                                path = route.path.takeIf { it.isNotBlank() },
                                                                refAndPath =
                                                                    route.refAndPath.takeIf { it.isNotBlank() },
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.WorkflowRunDetail> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Actions(
                                                                runId = route.runId,
                                                                jobId = route.jobId,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoActions> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Actions(
                                                                workflowFile = route.workflowFile,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoIssues> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Issues(
                                                                openComposer = route.openComposer,
                                                                preferChooser = route.preferChooser,
                                                                initialTitle = route.initialTitle,
                                                                initialBody = route.initialBody,
                                                                initialLabels = route.initialLabels,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoPullRequests> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.PullRequests,
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoCommits> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Commits(
                                                                branch = route.branch,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoCompare> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Compare(
                                                                base = route.base,
                                                                head = route.head,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoDiscussions> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Discussions(
                                                                discussionNumber = route.discussionNumber,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoReleases> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.Releases(
                                                                tag = route.tag,
                                                                releaseId = route.releaseId,
                                                                selectLatest = route.selectLatest,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
                                                        onOpenTopic = onOpenTopic,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoSecurity> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination = RepoInitialDestination.Security,
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoSettings> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination = RepoInitialDestination.Settings,
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoForks> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination = RepoInitialDestination.Forks,
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                    )
                                                }
                                            }
                                            entry<LitHubRoute.RepoPeople> { route ->
                                                DetailScreenContainer(routeKey = route) {
                                                    RepoScreen(
                                                        owner = route.owner,
                                                        name = route.repo,
                                                        initialDestination =
                                                            RepoInitialDestination.People(
                                                                initialTab = route.initialTab,
                                                            ),
                                                        onBack = popBack,
                                                        onOpenPr = onOpenPr,
                                                        onOpenCode = onOpenCode,
                                                        onUserClick = onOpenUser,
                                                        onIssueClick = onOpenIssue,
                                                        onOpenRepo = onOpenRepo,
                                                        onOpenUrl = currentOnOpenUrl,
                                                        onOpenSavedReplies = onOpenSavedReplies,
                                                    )
                                                }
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
                                                        onOpenIssue = onOpenIssueComment,
                                                        onOpenRelease = onOpenRelease,
                                                        onOpenCommit = onOpenCommit,
                                                        onOpenDiscussions = onOpenDiscussions,
                                                        onOpenCodeBrowser = onOpenCodeBrowser,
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
                                                        onOpenCodeFile = onOpenCodeFile,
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
                    isExpandedWidth = isExpandedWidth,
                    isShowingDetail = isShowingDetail,
                    isNavReady = isNavReady,
                    selectedTab = selectedTab,
                    unreadNotificationCount = unreadNotificationCount,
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
                    tabsPaneContent = tabsPaneContent,
                    detailNavDisplay = detailNavDisplay,
                )
            }
        }
    }
}

internal val EXPANDED_WIDTH_BREAKPOINT = 840.dp
internal val EXPANDED_SINGLE_PANE_MAX_WIDTH = 840.dp
private const val EXPANDED_LIST_PANE_WEIGHT = 0.42f
private const val EXPANDED_DETAIL_PANE_WEIGHT = 0.58f
private val RAIL_TOP_SPACER_HEIGHT = 12.dp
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
    isExpandedWidth: Boolean,
    isShowingDetail: Boolean,
    isNavReady: Boolean,
    selectedTab: TopLevelTab,
    unreadNotificationCount: Int,
    hideSocialMetrics: Boolean,
    navLabelStyle: androidx.compose.ui.text.TextStyle,
    topSafeInsets: WindowInsets,
    bottomBarPadding: androidx.compose.ui.unit.Dp,
    onRailTabClick: (TopLevelTab) -> Unit,
    tabsPaneContent: @Composable (Modifier) -> Unit,
    detailNavDisplay: @Composable (Modifier) -> Unit,
    startCutoutInsets: WindowInsets = WindowInsets.displayCutout.only(WindowInsetsSides.Start),
) {
    val extended = LitHubTheme.extendedColors
    if (isExpandedWidth) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomBarPadding)
                    .consumeWindowInsets(PaddingValues(bottom = bottomBarPadding)),
        ) {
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
                    val selected = selectedTab == tab
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onRailTabClick(tab) },
                        icon = {
                            NavTabIconWithBadge(
                                tab = tab,
                                tint = null,
                                unreadCount = unreadNotificationCount,
                                hideSocialMetrics = hideSocialMetrics,
                                cutoutColor = extended.cardSurface,
                                accessibilityLabel =
                                    navTabContentDescription(
                                        tab = tab,
                                        unreadCount = unreadNotificationCount,
                                        hideSocialMetrics = hideSocialMetrics,
                                    ),
                            )
                        },
                        label = {
                            Text(
                                text =
                                    androidx.compose.ui.res
                                        .stringResource(tab.labelRes),
                                style = navLabelStyle,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .weight(if (isShowingDetail) EXPANDED_LIST_PANE_WEIGHT else 1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(topSafeInsets)
                        .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                tabsPaneContent(
                    if (isShowingDetail) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = EXPANDED_SINGLE_PANE_MAX_WIDTH)
                            .fillMaxWidth()
                    },
                )
            }
            if (isShowingDetail) {
                VerticalDivider(
                    thickness = PANE_DIVIDER_THICKNESS,
                    color = extended.hairline,
                )
                detailNavDisplay(
                    Modifier
                        .weight(EXPANDED_DETAIL_PANE_WEIGHT)
                        .fillMaxHeight(),
                )
            }
        }
    } else {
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
}

internal data class ShellOfflineSyncBannerContext(
    val pendingCount: Int,
    val failedCount: Int,
    val selectedTab: TopLevelTab,
    val isShowingDetail: Boolean,
    val isExpandedWidth: Boolean,
    val topDetailRoute: Any?,
    val activeSettingsCategory: SettingsCategory?,
)

internal fun shouldShowShellOfflineSyncBanner(context: ShellOfflineSyncBannerContext): Boolean {
    val hasQueuedActions = context.pendingCount > 0 || context.failedCount > 0
    val isOnIssueDetail = context.isShowingDetail && context.topDetailRoute is IssueDetailRoute
    val isOnSyncSettings =
        context.isShowingDetail &&
            context.topDetailRoute is LitHubRoute.Settings &&
            context.activeSettingsCategory == SettingsCategory.SYNC_STORAGE
    val isInboxVisible =
        (!context.isShowingDetail || context.isExpandedWidth) &&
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
internal fun ObscuredContentGate(
    isObscured: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val parentLifecycleOwner = LocalLifecycleOwner.current
    val contentLifecycleOwner = remember { TabLifecycleOwner() }
    val isInteractive = !isObscured

    DisposableEffect(parentLifecycleOwner, isInteractive) {
        val parentLifecycle = parentLifecycleOwner.lifecycle
        contentLifecycleOwner.syncState(parentLifecycle.currentState, isInteractive)
        val observer =
            LifecycleEventObserver { _, _ ->
                contentLifecycleOwner.syncState(parentLifecycle.currentState, isInteractive)
            }
        parentLifecycle.addObserver(observer)
        onDispose {
            parentLifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(contentLifecycleOwner) {
        onDispose {
            contentLifecycleOwner.syncState(Lifecycle.State.DESTROYED, isActive = false)
        }
    }

    Box(
        modifier =
            modifier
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
        CompositionLocalProvider(LocalLifecycleOwner provides contentLifecycleOwner) {
            content()
        }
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
                        color = Color.White,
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
    val label =
        androidx.compose.ui.res
            .stringResource(tab.labelRes)
    return when {
        tab == TopLevelTab.INBOX && unreadCount > 0 && hideSocialMetrics ->
            "$label, new notifications"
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
