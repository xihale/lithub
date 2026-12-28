package com.lithub.android.core.data.cache

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe access-ordered LRU cache with per-cache TTL, optional byte-weight budgeting,
 * and stale fallback support.
 */
class TtlLruCache<K : Any, V : Any>(
    private val maxSize: Int,
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxWeightBytes: Long = Long.MAX_VALUE,
    private val weightOf: (V) -> Long = { 1L },
) {
    private data class Entry<V>(
        val value: V,
        val storedAtMs: Long,
        val weightBytes: Long,
    )

    private val lock = Any()
    private var currentWeightBytes: Long = 0L
    private val map = LinkedHashMap<K, Entry<V>>(16, 0.75f, true)

    /** Returns the cached value if present and within [ttlMs], otherwise null. */
    fun getFresh(key: K): V? =
        synchronized(lock) {
            val entry = map[key] ?: return null
            if (clock() - entry.storedAtMs <= ttlMs) {
                entry.value
            } else {
                null
            }
        }

    /** Snapshot of a cached entry including storage timestamp and TTL freshness. */
    data class CachedValue<V>(
        val value: V,
        val storedAtMs: Long,
        val isFresh: Boolean,
    )

    /** Returns the cached value with timestamp and freshness if present, otherwise null. */
    fun getSnapshot(key: K): CachedValue<V>? =
        synchronized(lock) {
            val entry = map[key] ?: return null
            CachedValue(
                value = entry.value,
                storedAtMs = entry.storedAtMs,
                isFresh = clock() - entry.storedAtMs <= ttlMs,
            )
        }

    /** Returns the cached value regardless of TTL (used for stale-while-revalidate / offline fallback). */
    fun getStale(key: K): V? =
        synchronized(lock) {
            map[key]?.value
        }

    fun put(
        key: K,
        value: V,
    ) {
        synchronized(lock) {
            val weight = weightOf(value).coerceAtLeast(1L)
            if (weight > maxWeightBytes) {
                map.remove(key)?.let { removed -> currentWeightBytes -= removed.weightBytes }
                return
            }
            val previous = map.put(key, Entry(value = value, storedAtMs = clock(), weightBytes = weight))
            if (previous != null) {
                currentWeightBytes -= previous.weightBytes
            }
            currentWeightBytes += weight
            trimLocked(maxEntries = maxSize, maxWeight = maxWeightBytes)
        }
    }

    fun invalidate(key: K) {
        synchronized(lock) {
            map.remove(key)?.let { removed -> currentWeightBytes -= removed.weightBytes }
        }
    }

    fun invalidateIf(predicate: (K) -> Boolean) =
        synchronized(lock) {
            val iterator = map.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (predicate(entry.key)) {
                    currentWeightBytes -= entry.value.weightBytes
                    iterator.remove()
                }
            }
        }

    fun invalidateWhere(predicate: (K, V) -> Boolean): List<K> =
        synchronized(lock) {
            val removedKeys = mutableListOf<K>()
            val iterator = map.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (predicate(entry.key, entry.value.value)) {
                    currentWeightBytes -= entry.value.weightBytes
                    removedKeys += entry.key
                    iterator.remove()
                }
            }
            removedKeys
        }

    fun trimToRatio(keepRatio: Double) {
        synchronized(lock) {
            val clamped = keepRatio.coerceIn(0.0, 1.0)
            if (clamped <= 0.0) {
                map.clear()
                currentWeightBytes = 0L
                return
            }
            val targetEntries = (map.size * clamped).toInt()
            val targetWeight =
                if (maxWeightBytes == Long.MAX_VALUE) {
                    Long.MAX_VALUE
                } else {
                    (maxWeightBytes * clamped).toLong().coerceAtLeast(1L)
                }
            trimLocked(maxEntries = targetEntries, maxWeight = targetWeight)
        }
    }

    fun clear() =
        synchronized(lock) {
            map.clear()
            currentWeightBytes = 0L
        }

    fun size(): Int = synchronized(lock) { map.size }

    fun weightBytes(): Long = synchronized(lock) { currentWeightBytes }

    private fun trimLocked(
        maxEntries: Int,
        maxWeight: Long,
    ) {
        val now = clock()
        val purgeIterator = map.entries.iterator()
        while (purgeIterator.hasNext()) {
            val entry = purgeIterator.next()
            if (now - entry.value.storedAtMs > ttlMs) {
                currentWeightBytes -= entry.value.weightBytes
                purgeIterator.remove()
            }
        }
        val iterator = map.entries.iterator()
        while (iterator.hasNext() && (map.size > maxEntries || currentWeightBytes > maxWeight)) {
            val eldest = iterator.next()
            currentWeightBytes -= eldest.value.weightBytes
            iterator.remove()
        }
        if (map.isEmpty()) {
            currentWeightBytes = 0L
        }
    }
}

/**
 * Coalesces concurrent suspend calls for the same key into a single in-flight execution.
 *
 * Shared work runs on an internal supervised scope with waiter ref-counting so cancelling
 * the leader coroutine does NOT cancel still-active followers; the underlying work is only
 * cancelled when all waiters leave or [clear] is invoked.
 */
class SingleFlight<K : Any>(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private class Flight(
        val deferred: Deferred<Any?>,
        val waiters: AtomicInteger = AtomicInteger(0),
    )

    private val inFlight = ConcurrentHashMap<K, Flight>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <V> run(
        key: K,
        block: suspend () -> V,
    ): V {
        while (true) {
            val existing = inFlight[key]
            if (existing != null) {
                if (incrementIfPositive(existing.waiters)) {
                    return awaitFlight(key, existing) as V
                }
                continue
            }
            val deferred =
                scope.async(start = CoroutineStart.LAZY) {
                    block()
                }
            val created = Flight(deferred = deferred, waiters = AtomicInteger(1))
            if (inFlight.putIfAbsent(key, created) == null) {
                deferred.invokeOnCompletion {
                    inFlight.remove(key, created)
                }
                deferred.start()
                return awaitFlight(key, created) as V
            }
        }
    }

    private suspend fun awaitFlight(
        key: K,
        flight: Flight,
    ): Any? =
        try {
            flight.deferred.await()
        } finally {
            if (flight.waiters.decrementAndGet() == 0 && !flight.deferred.isCompleted) {
                inFlight.remove(key, flight)
                flight.deferred.cancel()
            }
        }

    private fun incrementIfPositive(counter: AtomicInteger): Boolean {
        while (true) {
            val current = counter.get()
            if (current <= 0) return false
            if (counter.compareAndSet(current, current + 1)) return true
        }
    }

    fun clear() {
        val snapshot = inFlight.values.toList()
        inFlight.clear()
        snapshot.forEach { it.deferred.cancel() }
    }
}
