package com.lithub.android.core.network

import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.serialization.json.Json
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DohGitHubDnsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `disabled DoH bypasses dohFetcher and delegates directly to fallbackDns`() {
        val fetcherCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val fallbackIp = InetAddress.getByName("140.82.121.6")

        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = false
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns {
                fallbackCalls.incrementAndGet()
                listOf(fallbackIp)
            },
            dohFetcher = {
                fetcherCalls.incrementAndGet()
                null
            },
        )

        val result = dns.lookup("api.github.com")
        assertEquals(listOf(fallbackIp), result)
        assertEquals(0, fetcherCalls.get())
        assertEquals(1, fallbackCalls.get())
    }

    @Test
    fun `negative backoff skips DoH for 60s after all endpoints fail and retries after cooldown`() {
        var now = 100_000L
        val fetcherCalls = AtomicInteger(0)
        val fallbackIp = InetAddress.getByName("140.82.121.6")
        val dohIp = InetAddress.getByName("20.205.243.168")
        var shouldSucceed = false

        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns { listOf(fallbackIp) },
            dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
            clockMs = { now },
            dohFetcher = {
                fetcherCalls.incrementAndGet()
                if (shouldSucceed) {
                    """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.168"}]}"""
                } else {
                    null
                }
            },
        )

        // First lookup fails all 2 endpoints and enters 60s cooldown
        assertEquals(listOf(fallbackIp), dns.lookup("api.github.com"))
        assertEquals(2, fetcherCalls.get())

        // During cooldown, DoH is skipped immediately without hitting fetcher
        now += 30_000L
        assertEquals(listOf(fallbackIp), dns.lookup("api.github.com"))
        assertEquals(listOf(fallbackIp), dns.lookup("github.com"))
        assertEquals(2, fetcherCalls.get())

        // After 60s cooldown expires, DoH is queried again and succeeds
        now += 31_000L
        shouldSucceed = true
        assertEquals(listOf(dohIp), dns.lookup("api.github.com"))
        assertEquals(3, fetcherCalls.get())
    }

    @Test
    fun `concurrent cold-start lookups for the same host deduplicate DoH query`() {
        val fetcherCalls = AtomicInteger(0)
        val queryEntered = CountDownLatch(1)
        val releaseQuery = CountDownLatch(1)
        val dohIp = InetAddress.getByName("20.205.243.168")

        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns { error("Fallback should not be called") },
            dohEndpoints = listOf("https://223.5.5.5/resolve"),
            clockMs = { 50_000L },
            dohFetcher = {
                fetcherCalls.incrementAndGet()
                queryEntered.countDown()
                releaseQuery.await(2, TimeUnit.SECONDS)
                """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.168"}]}"""
            },
        )

        val pool = Executors.newFixedThreadPool(4)
        try {
            val futures = (1..4).map {
                pool.submit<List<InetAddress>> { dns.lookup("api.github.com") }
            }
            queryEntered.await(2, TimeUnit.SECONDS)
            Thread.sleep(30)
            releaseQuery.countDown()

            val results = futures.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(1, fetcherCalls.get())
            results.forEach { assertEquals(listOf(dohIp), it) }
        } finally {
            pool.shutdownNow()
        }
    }
}
