package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class ThreadSubscriptionCoordinatorTest {
    private class FakeSubscriptionCoordinatorRepo : LitHubRepository by unimplementedRepo {
        var loadGate: CompletableDeferred<Result<ThreadSubscriptionStatus>>? = null
        var updateGate: CompletableDeferred<Result<ThreadSubscriptionState>>? = null
        var trackedResult = true
        val toggledKeys = mutableListOf<TrackedItemKey>()

        override suspend fun getThreadSubscription(
            owner: String,
            repo: String,
            number: Int,
            isPullRequest: Boolean,
        ): Result<ThreadSubscriptionStatus> =
            loadGate?.await()
                ?: Result.success(
                    ThreadSubscriptionStatus(
                        state = ThreadSubscriptionState.UNSUBSCRIBED,
                        viewerCanSubscribe = true,
                    ),
                )

        override suspend fun updateThreadSubscription(
            subscribableId: String,
            state: ThreadSubscriptionState,
        ): Result<ThreadSubscriptionState> = updateGate?.await() ?: Result.success(state)

        override suspend fun toggleManualTrackedItem(item: TrackedItemKey): Boolean {
            toggledKeys += item
            return trackedResult
        }
    }

    @Test
    fun loadToggleAndRollback_respectsMutationVersionAndSignOut() {
        val repo = FakeSubscriptionCoordinatorRepo()
        val updateGate = CompletableDeferred<Result<ThreadSubscriptionState>>()
        repo.updateGate = updateGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadSubscriptionCoordinator(repo, scope)
        val messages = mutableListOf<UiText>()
        val errors = mutableListOf<GitHubError>()
        try {
            coordinator.loadThreadSubscription(
                ThreadSubscriptionLoadRequest(
                    owner = "acme",
                    repo = "lithub",
                    number = 10,
                    isPullRequest = false,
                    isSignedIn = true,
                    isActiveThread = { true },
                ),
            )
            assertEquals(ThreadSubscriptionState.UNSUBSCRIBED, coordinator.state.value.subscriptionState)
            assertTrue(coordinator.state.value.viewerCanSubscribe)

            // Optimistic toggle to SUBSCRIBED, then fail -> rolls back to UNSUBSCRIBED
            coordinator.toggleSubscription(
                request =
                    ThreadSubscriptionToggleRequest(
                        subscribableId = "I_10",
                        canToggle = true,
                        isActiveThread = { true },
                    ),
                onSuccess = { messages += it },
                onError = { errors += it },
            )
            assertEquals(ThreadSubscriptionState.SUBSCRIBED, coordinator.state.value.subscriptionState)
            assertTrue(coordinator.state.value.isUpdatingSubscription)

            updateGate.complete(Result.failure(IOException("network error")))
            assertEquals(ThreadSubscriptionState.UNSUBSCRIBED, coordinator.state.value.subscriptionState)
            assertFalse(coordinator.state.value.isUpdatingSubscription)
            assertEquals(1, errors.size)
            assertTrue(messages.isEmpty())

            // Sign out invalidates in-flight mutation version and clears state
            val lateGate = CompletableDeferred<Result<ThreadSubscriptionState>>()
            repo.updateGate = lateGate
            coordinator.toggleSubscription(
                request =
                    ThreadSubscriptionToggleRequest(
                        subscribableId = "I_10",
                        canToggle = true,
                        isActiveThread = { true },
                    ),
                onSuccess = { messages += it },
                onError = { errors += it },
            )
            coordinator.onSignedOut()
            lateGate.complete(Result.success(ThreadSubscriptionState.SUBSCRIBED))
            assertNull(coordinator.state.value.subscriptionState)
            assertFalse(coordinator.state.value.viewerCanSubscribe)
            assertTrue(messages.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun toggleTracked_formatsIssueAndPrMessages() {
        val repo = FakeSubscriptionCoordinatorRepo()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadSubscriptionCoordinator(repo, scope)
        val events = mutableListOf<Pair<Boolean, UiText>>()
        try {
            repo.trackedResult = true
            coordinator.toggleTracked("acme", "lithub", 5, isPullRequest = false) { tracked, msg ->
                events += tracked to msg
            }
            repo.trackedResult = false
            coordinator.toggleTracked("acme", "lithub", 9, isPullRequest = true) { tracked, msg ->
                events += tracked to msg
            }

            assertEquals(
                listOf(
                    true to UiText.StringResource(R.string.pr_tracking_issue, 5),
                    false to UiText.StringResource(R.string.pr_stopped_tracking_pr, 9),
                ),
                events,
            )
            assertEquals(2, repo.toggledKeys.size)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository
    }
}
