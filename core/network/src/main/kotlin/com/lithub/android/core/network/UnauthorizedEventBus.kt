package com.lithub.android.core.network

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UnauthorizedEventBus internal constructor(
    private val debounceWindowMs: Long,
    private val clockMs: () -> Long,
) {
    @Inject
    constructor() : this(
        debounceWindowMs = DEFAULT_DEBOUNCE_WINDOW_MS,
        clockMs = System::currentTimeMillis,
    )

    private val lastEmitMs = AtomicLong(0L)
    private val _events =
        MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyUnauthorized() {
        val now = clockMs()
        while (true) {
            val last = lastEmitMs.get()
            if (last != 0L && now - last < debounceWindowMs) {
                return
            }
            if (lastEmitMs.compareAndSet(last, now)) {
                _events.tryEmit(Unit)
                return
            }
        }
    }

    companion object {
        const val DEFAULT_DEBOUNCE_WINDOW_MS: Long = 2_000L
    }
}
