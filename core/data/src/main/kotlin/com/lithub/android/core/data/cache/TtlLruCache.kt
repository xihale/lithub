package com.lithub.android.core.data.cache

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe access-ordered LRU cache with per-cache TTL and stale fallback support.
 */
class TtlLruCache<K : Any, V : Any>(
    private val maxSize: Int,
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Entry<V>(
        val value: V,
        val storedAtMs: Long,
    )

    private val lock = Any()
    private val map = object : LinkedHashMap<K, Entry<V>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<V>>?): Boolean =
            size > maxSize
    }

    /** Returns the cached value if present and within [ttlMs], otherwise null. */
    fun getFresh(key: K): V? = synchronized(lock) {
        val entry = map[key] ?: return null
        if (clock() - entry.storedAtMs <= ttlMs) {
            entry.value
        } else {
            null
        }
    }

    /** Returns the cached value regardless of TTL (used for stale-while-revalidate / offline fallback). */
    fun getStale(key: K): V? = synchronized(lock) {
        map[key]?.value
    }

    fun put(key: K, value: V) = synchronized(lock) {
        map[key] = Entry(value = value, storedAtMs = clock())
    }

    fun invalidate(key: K) {
        synchronized(lock) {
            map.remove(key)
        }
    }

    fun invalidateIf(predicate: (K) -> Boolean) = synchronized(lock) {
        val iterator = map.entries.iterator()
        while (iterator.hasNext()) {
            if (predicate(iterator.next().key)) {
                iterator.remove()
            }
        }
    }

    fun clear() = synchronized(lock) {
        map.clear()
    }

    fun size(): Int = synchronized(lock) { map.size }
}

/**
 * Coalesces concurrent suspend calls for the same key into a single in-flight execution.
 */
class SingleFlight<K : Any> {
    private val inFlight = ConcurrentHashMap<K, CompletableDeferred<Any?>>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <V> run(key: K, block: suspend () -> V): V {
        while (true) {
            val existing = inFlight[key]
            if (existing != null) {
                return existing.await() as V
            }
            val deferred = CompletableDeferred<Any?>()
            if (inFlight.putIfAbsent(key, deferred) == null) {
                return try {
                    val result = block()
                    deferred.complete(result)
                    result
                } catch (ce: CancellationException) {
                    deferred.cancel(ce)
                    throw ce
                } catch (t: Throwable) {
                    deferred.completeExceptionally(t)
                    throw t
                } finally {
                    inFlight.remove(key, deferred)
                }
            }
        }
    }

    fun clear() {
        inFlight.clear()
    }
}
