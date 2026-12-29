package com.lithub.android.feature.inbox

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InboxScreenLifecycleTest {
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

    private class MinimalInboxRepository : LitHubRepository by unimplementedRepo {
        private val itemsFlow = MutableStateFlow<List<NotificationItem>>(emptyList())
        private val promptDismissedFlow = MutableStateFlow(false)
        private val savedFiltersFlow = MutableStateFlow<List<SavedInboxFilter>>(emptyList())
        private val lastSelectedFilterFlow = MutableStateFlow<InboxFilterSelection?>(null)

        override fun observeNotifications(): Flow<List<NotificationItem>> = itemsFlow

        override fun observeInboxNotificationPromptDismissed(): Flow<Boolean> = promptDismissedFlow

        override fun observeSavedInboxFilters(): Flow<List<SavedInboxFilter>> = savedFiltersFlow

        override fun observeLastSelectedInboxFilter(): Flow<InboxFilterSelection?> = lastSelectedFilterFlow
    }

    @Test
    fun inboxScreen_queriesNotificationOnceAndResumesOnceOnEntry_andPreservesResumeAndStop() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            InboxViewModel(
                repository = MinimalInboxRepository(),
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
                timingConfig = InboxTimingConfig(undoTimeoutMs = 0L),
            )
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var notificationQueryCount = 0
        var resumedCount = 0
        var disposedCount = 0

        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    LitHubTheme {
                        InboxScreen(
                            viewModel = viewModel,
                            areNotificationsEnabled = {
                                notificationQueryCount++
                                true
                            },
                            onScreenResumed = {
                                resumedCount++
                                viewModel.onScreenResumed()
                            },
                            onScreenDisposed = {
                                disposedCount++
                                viewModel.onScreenDisposed()
                            },
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            assertEquals(1, notificationQueryCount)
            assertEquals(1, resumedCount)
            assertEquals(0, disposedCount)

            // Stopping the screen should invoke onScreenDisposed without querying notifications.
            composeRule.runOnIdle {
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
            composeRule.waitForIdle()

            assertEquals(1, notificationQueryCount)
            assertEquals(1, resumedCount)
            assertEquals(1, disposedCount)

            // Returning via ON_START -> ON_RESUME should refresh notifications and resume once.
            composeRule.runOnIdle {
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            composeRule.waitForIdle()

            assertEquals(2, notificationQueryCount)
            assertEquals(2, resumedCount)
            assertEquals(1, disposedCount)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call to ${method.name}")
            } as LitHubRepository
    }
}
