package com.lithub.android

import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.view.KeyEvent as AndroidKeyEvent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackAndObscuredLayerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun escapeKey_invokesNestedBackHandlerBeforePopBack() {
        var dispatcher: OnBackPressedDispatcher? = null
        var draftGuardTriggered = 0
        var popBackCalls = 0
        var zenExitCalls = 0

        composeRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LitHubBackHandler(enabled = true, onBack = { draftGuardTriggered++ })
            LitHubBackHandler(enabled = true, onBack = { zenExitCalls++ })
        }
        composeRule.waitForIdle()

        val callbacks =
            ShellKeyShortcutCallbacks(
                onOpenSearch = {},
                onSelectTab = {},
                onPopBack = { popBackCalls++ },
            )

        var handled = false
        composeRule.runOnIdle {
            handled =
                handleShellPreviewKeyEvent(
                    keyEvent = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ESCAPE)),
                    isAppLocked = false,
                    isShowingDetail = true,
                    backDispatcher = dispatcher,
                    callbacks = callbacks,
                )
        }
        composeRule.waitForIdle()

        assertTrue(handled)
        assertEquals(1, zenExitCalls)
        assertEquals(0, draftGuardTriggered)
        assertEquals(0, popBackCalls)
    }

    @Test
    fun escapeKey_invokesPredictiveBackContainerBeforePopBack() {
        var dispatcher: OnBackPressedDispatcher? = null
        var settingsSubScreenPopped = 0
        var popBackCalls = 0

        composeRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LitHubTheme {
                LitHubPredictiveBackContainer(
                    enabled = true,
                    onBack = { settingsSubScreenPopped++ },
                ) {
                    Text("Settings sub-screen")
                }
            }
        }
        composeRule.waitForIdle()

        var handled = false
        composeRule.runOnIdle {
            handled =
                handleShellPreviewKeyEvent(
                    keyEvent = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ESCAPE)),
                    isAppLocked = false,
                    isShowingDetail = true,
                    backDispatcher = dispatcher,
                    callbacks =
                        ShellKeyShortcutCallbacks(
                            onOpenSearch = {},
                            onSelectTab = {},
                            onPopBack = { popBackCalls++ },
                        ),
                )
        }
        composeRule.waitForIdle()

        assertTrue(handled)
        assertEquals(1, settingsSubScreenPopped)
        assertEquals(0, popBackCalls)
    }

    @Test
    fun shortcutsAndEscape_blockedWhenAppLocked_andPreservedWhenUnlocked() {
        val dispatcher = OnBackPressedDispatcher()
        var backCalls = 0
        dispatcher.addCallback(
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    backCalls++
                }
            },
        )
        var searchCalls = 0
        val selectedTabs = mutableListOf<TopLevelTab>()
        var popBackCalls = 0
        val callbacks =
            ShellKeyShortcutCallbacks(
                onOpenSearch = { searchCalls++ },
                onSelectTab = { selectedTabs.add(it) },
                onPopBack = { popBackCalls++ },
            )

        val ctrlK =
            KeyEvent(
                AndroidKeyEvent(
                    0L,
                    0L,
                    AndroidKeyEvent.ACTION_DOWN,
                    AndroidKeyEvent.KEYCODE_K,
                    0,
                    AndroidKeyEvent.META_CTRL_ON,
                ),
            )
        val ctrlOne =
            KeyEvent(
                AndroidKeyEvent(
                    0L,
                    0L,
                    AndroidKeyEvent.ACTION_DOWN,
                    AndroidKeyEvent.KEYCODE_1,
                    0,
                    AndroidKeyEvent.META_CTRL_ON,
                ),
            )
        val escape = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ESCAPE))

        assertFalse(
            handleShellPreviewKeyEvent(
                ctrlK,
                isAppLocked = true,
                isShowingDetail = true,
                dispatcher,
                callbacks,
            ),
        )
        assertFalse(
            handleShellPreviewKeyEvent(
                ctrlOne,
                isAppLocked = true,
                isShowingDetail = true,
                dispatcher,
                callbacks,
            ),
        )
        assertFalse(
            handleShellPreviewKeyEvent(
                escape,
                isAppLocked = true,
                isShowingDetail = true,
                dispatcher,
                callbacks,
            ),
        )
        assertEquals(0, searchCalls)
        assertTrue(selectedTabs.isEmpty())
        assertEquals(0, backCalls)
        assertEquals(0, popBackCalls)

        assertTrue(
            handleShellPreviewKeyEvent(
                ctrlK,
                isAppLocked = false,
                isShowingDetail = false,
                dispatcher,
                callbacks,
            ),
        )
        assertTrue(
            handleShellPreviewKeyEvent(
                ctrlOne,
                isAppLocked = false,
                isShowingDetail = false,
                dispatcher,
                callbacks,
            ),
        )
        assertEquals(1, searchCalls)
        assertEquals(listOf(TopLevelTab.TODAY), selectedTabs)
    }

    @Test
    fun escapeKey_notConsumedWhenNoBackCallbackAndNotShowingDetail() {
        val dispatcher = OnBackPressedDispatcher()
        var popBackCalls = 0
        val handled =
            handleShellPreviewKeyEvent(
                keyEvent = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ESCAPE)),
                isAppLocked = false,
                isShowingDetail = false,
                backDispatcher = dispatcher,
                callbacks =
                    ShellKeyShortcutCallbacks(
                        onOpenSearch = {},
                        onSelectTab = {},
                        onPopBack = { popBackCalls++ },
                    ),
            )

        assertFalse(handled)
        assertEquals(0, popBackCalls)
    }

    @Test
    fun obscuredContentGate_whenLocked_hidesSemanticsRejectsFocusBlocksClicksAndClampsLifecycle() {
        var isLocked by mutableStateOf(true)
        var clicks by mutableIntStateOf(0)
        var hasFocus by mutableStateOf(false)
        var observedLifecycle: Lifecycle? = null
        val focusRequester = FocusRequester()

        composeRule.setContent {
            LitHubTheme {
                ObscuredContentGate(
                    isObscured = isLocked,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .testTag("app_lock_gate"),
                ) {
                    observedLifecycle = LocalLifecycleOwner.current.lifecycle
                    Button(
                        onClick = { clicks++ },
                        modifier =
                            Modifier
                                .testTag("underlying_button")
                                .focusRequester(focusRequester)
                                .onFocusChanged { hasFocus = it.isFocused },
                    ) {
                        Text("Underlying action")
                    }
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(Lifecycle.State.CREATED, observedLifecycle?.currentState)
        composeRule
            .onNodeWithTag("app_lock_gate")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
        composeRule.runOnIdle {
            focusRequester.requestFocus()
        }
        composeRule.waitForIdle()
        assertFalse(hasFocus)
        composeRule.onNodeWithTag("underlying_button").performClick()
        assertEquals(0, clicks)

        isLocked = false
        composeRule.waitForIdle()

        assertEquals(Lifecycle.State.RESUMED, observedLifecycle?.currentState)
        composeRule
            .onNodeWithTag("app_lock_gate")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.HideFromAccessibility))
        composeRule.runOnIdle {
            focusRequester.requestFocus()
        }
        composeRule.waitForIdle()
        assertTrue(hasFocus)
        composeRule.onNodeWithTag("underlying_button").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun keepAliveTopLevelTabs_whenObscuredOnCompactDetail_clampsLifecycleHidesSemanticsRejectsFocusAndClicks() {
        var isObscured by mutableStateOf(true)
        var tabClicks by mutableIntStateOf(0)
        var hasFocus by mutableStateOf(false)
        var observedLifecycle: Lifecycle? = null
        val focusRequester = FocusRequester()

        composeRule.setContent {
            LitHubTheme {
                val saveableStateHolder = rememberSaveableStateHolder()
                KeepAliveTopLevelTabs(
                    selectedTab = TopLevelTab.TODAY,
                    saveableStateHolder = saveableStateHolder,
                    isObscured = isObscured,
                    modifier = Modifier.fillMaxSize(),
                ) { tab ->
                    if (tab == TopLevelTab.TODAY) {
                        observedLifecycle = LocalLifecycleOwner.current.lifecycle
                        Box(
                            modifier =
                                Modifier
                                    .size(120.dp)
                                    .testTag("today_tab_action")
                                    .focusRequester(focusRequester)
                                    .onFocusChanged { hasFocus = it.isFocused }
                                    .focusable()
                                    .clickable { tabClicks++ },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(Lifecycle.State.CREATED, observedLifecycle?.currentState)
        val hiddenNodes =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
                .fetchSemanticsNodes()
        assertTrue(
            "Expected obscured tab container to be hidden from accessibility",
            hiddenNodes.isNotEmpty(),
        )
        composeRule.runOnIdle {
            focusRequester.requestFocus()
        }
        composeRule.waitForIdle()
        assertFalse(hasFocus)
        composeRule.onNodeWithTag("today_tab_action").performClick()
        assertEquals(0, tabClicks)

        isObscured = false
        composeRule.waitForIdle()

        assertEquals(Lifecycle.State.RESUMED, observedLifecycle?.currentState)
        composeRule.runOnIdle {
            focusRequester.requestFocus()
        }
        composeRule.waitForIdle()
        assertTrue(hasFocus)
        composeRule.onNodeWithTag("today_tab_action").performClick()
        assertEquals(1, tabClicks)
    }

    @Test
    fun addAccountOverlay_escapeKeyDismissesOnlyWhenVisibleAndKeyDown() {
        var dismissCalls = 0
        val escapeDown = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ESCAPE))
        val escapeUp = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, AndroidKeyEvent.KEYCODE_ESCAPE))
        val enterDown = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_ENTER))

        assertFalse(
            handleAddAccountOverlayPreviewKeyEvent(
                keyEvent = escapeDown,
                showAddAccountOverlay = false,
                onDismiss = { dismissCalls++ },
            ),
        )
        assertFalse(
            handleAddAccountOverlayPreviewKeyEvent(
                keyEvent = escapeUp,
                showAddAccountOverlay = true,
                onDismiss = { dismissCalls++ },
            ),
        )
        assertFalse(
            handleAddAccountOverlayPreviewKeyEvent(
                keyEvent = enterDown,
                showAddAccountOverlay = true,
                onDismiss = { dismissCalls++ },
            ),
        )
        assertEquals(0, dismissCalls)

        assertTrue(
            handleAddAccountOverlayPreviewKeyEvent(
                keyEvent = escapeDown,
                showAddAccountOverlay = true,
                onDismiss = { dismissCalls++ },
            ),
        )
        assertEquals(1, dismissCalls)
    }
}
