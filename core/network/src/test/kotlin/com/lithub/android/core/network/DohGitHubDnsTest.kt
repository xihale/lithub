package com.lithub.android.core.network

import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class DohGitHubDnsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `disabled DoH bypasses dohFetcher and delegates directly to fallbackDns`() {
        val fetcherCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val fallbackIp = InetAddress.getByName("140.82.121.6")

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = false
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns =
                    Dns {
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

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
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

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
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
            val futures =
                (1..4).map {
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

    @Test
    fun `host-scoped L7 failure cooldown demotes blackholed IP only for that host`() {
        var now = 10_000L
        val badIp = InetAddress.getByName("20.247.166.64")
        val goodIp = InetAddress.getByName("20.6.7.17")

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { emptyList() },
                clockMs = { now },
                dohFetcher = { null },
            )

        dns.applyOptimizationSnapshot(
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = now,
                hosts =
                    listOf(
                        DnsHostSnapshot(
                            host = "github.com",
                            group = DnsNodeGroup.GITHUB_CORE,
                            ips = listOf("20.247.166.64", "20.6.7.17"),
                            bestIp = "20.247.166.64",
                            bestRttMs = 58L,
                            ipRttMs = mapOf("20.247.166.64" to 58L, "20.6.7.17" to 180L),
                        ),
                    ),
            ),
        )

        // Initially fastest TCP IP comes first
        assertEquals(listOf(badIp, goodIp), dns.lookup("github.com"))

        // L7 timeout demotes 20.247.166.64 despite lower TCP RTT
        dns.recordHostIpFailure("github.com", badIp)
        assertEquals(listOf(goodIp, badIp), dns.lookup("github.com"))

        // After 180s cooldown expires, order recovers
        now += DohGitHubDns.FAILED_HOST_IP_COOLDOWN_MS + 1_000L
        assertEquals(listOf(badIp, goodIp), dns.lookup("github.com"))
    }

    @Test
    fun `persisted snapshot round-trips and seeds preferred order`() {
        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { emptyList() },
                clockMs = { 5_000L },
                dohFetcher = { null },
            )

        val snapshot =
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = 5_000L,
                dnsOnlyMode = false,
                fastlyBestIp = "185.199.110.133",
                fastlyBestRttMs = 69L,
                hosts =
                    listOf(
                        DnsHostSnapshot(
                            host = "avatars.githubusercontent.com",
                            group = DnsNodeGroup.FASTLY_CDN,
                            ips = listOf("185.199.110.133", "185.199.108.133"),
                            bestIp = "185.199.110.133",
                            bestRttMs = 69L,
                            ipRttMs = mapOf("185.199.110.133" to 69L, "185.199.108.133" to 252L),
                        ),
                    ),
            )
        val encoded = dns.exportSnapshotJson(snapshot)

        val coldDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { error("Should use seeded preferred IPs") },
                clockMs = { 6_000L },
                dohFetcher = { error("Should not hit DoH when seeded") },
            )
        coldDns.seedFromPersisted(encoded)

        val lookedUp = coldDns.lookup("avatars.githubusercontent.com").map { it.hostAddress }
        assertEquals(listOf("185.199.110.133", "185.199.108.133"), lookedUp)
        assertEquals("185.199.110.133", coldDns.snapshotFlow.value.fastlyBestIp)
        assertEquals(69L, coldDns.snapshotFlow.value.fastlyBestRttMs)
    }

    @Test
    fun `resolveAllEndpoints merges unique IPv4 records across all DoH endpoints`() {
        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                dohEndpoints =
                    listOf(
                        "https://223.5.5.5/resolve",
                        "https://1.12.12.12/resolve",
                        "https://223.6.6.6/resolve",
                    ),
                dohFetcher = { url ->
                    when {
                        url.startsWith("https://223.5.5.5/") ->
                            """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"20.247.166.64"}]}"""
                        url.startsWith("https://1.12.12.12/") ->
                            """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"20.6.7.17"}]}"""
                        url.startsWith("https://223.6.6.6/") ->
                            """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"20.205.243.166"}]}"""
                        else -> null
                    }
                },
            )

        val merged = dns.resolveAllEndpoints("github.com")
        assertEquals(3, merged.size)
        assertTrue(merged.containsAll(listOf("20.247.166.64", "20.6.7.17", "20.205.243.166")))
    }

    @Test
    fun `optimizer parses GitHub520 and Meta single IPv4 entries`() {
        val optimizer =
            GitHubIpOptimizer(
                dohGitHubDns =
                    DohGitHubDns(
                        configProvider = NetworkAccelerationConfigProvider.Default,
                        json = json,
                    ),
                configProvider = NetworkAccelerationConfigProvider.Default,
                sniSocketFactory =
                    SniDisguiseSocketFactory(
                        delegate =
                            SniDisguiseSocketFactory.createPlatformSslSocketFactory(
                                SniDisguiseSocketFactory.createPlatformTrustManager(),
                            ),
                        configProvider = NetworkAccelerationConfigProvider.Default,
                    ),
                trustManager = SniDisguiseSocketFactory.createPlatformTrustManager(),
                json = json,
            )

        val g520 =
            optimizer.parseGitHub520Json(
                """[["185.199.109.133","avatars.githubusercontent.com"],["20.6.7.17","github.com"]]""",
            )
        assertEquals("185.199.109.133", g520["avatars.githubusercontent.com"])
        assertEquals("20.6.7.17", g520["github.com"])

        val meta =
            optimizer.parseGitHubMetaJson(
                """{"api":["192.30.252.0/22","2606:50c0::/32","20.205.243.168/32","20.27.177.116/32"],""" +
                    """"web":["20.200.245.247/32","20.247.166.64/28"]}""",
            )
        assertEquals(listOf("20.205.243.168", "20.27.177.116"), meta["api"])
        assertEquals(listOf("20.200.245.247"), meta["web"])
    }

    @Test
    fun `simultaneous cache expiry of 10 managed hosts refreshes without deadlock or cooldown`() {
        val now = AtomicLong(100_000L)
        val hosts = GitHubIpOptimizer.MANAGED_HOSTS.map { it.host }
        assertEquals(10, hosts.size)

        val refreshedHosts = ConcurrentHashMap.newKeySet<String>()
        val refreshLatch = CountDownLatch(hosts.size)
        val fallbackCalls = AtomicInteger(0)
        val queryThreads = ConcurrentHashMap.newKeySet<String>()

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns =
                    Dns {
                        fallbackCalls.incrementAndGet()
                        listOf(InetAddress.getByName("140.82.121.6"))
                    },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                clockMs = { now.get() },
                dohFetcher = { url ->
                    queryThreads.add(Thread.currentThread().name)
                    Thread.sleep(20)
                    val host = url.substringAfter("name=").substringBefore("&")
                    val idx = hosts.indexOf(host)
                    val ip = if (idx >= 0) "20.205.243.${100 + idx}" else "20.205.243.250"
                    if (idx >= 0 && refreshedHosts.add(host)) {
                        refreshLatch.countDown()
                    }
                    """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"$ip"}]}"""
                },
            )

        // Seed all 10 managed hosts via snapshot
        dns.applyOptimizationSnapshot(
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = now.get(),
                dnsOnlyMode = true,
                hosts =
                    hosts.mapIndexed { idx, host ->
                        DnsHostSnapshot(
                            host = host,
                            group = GitHubIpOptimizer.MANAGED_HOSTS[idx].group,
                            ips = listOf("20.205.243.${10 + idx}"),
                        )
                    },
            ),
        )

        // Advance clock past MAX_TTL_SECONDS so every host is simultaneously expired
        now.addAndGet((DohGitHubDns.MAX_TTL_SECONDS + 10L) * 1000L)

        val startNanos = System.nanoTime()
        for (host in hosts) {
            val staleResult = dns.lookup(host)
            assertTrue("Expected stale-while-revalidate IP for $host", staleResult.isNotEmpty())
        }

        val completed = refreshLatch.await(500, TimeUnit.MILLISECONDS)
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
        assertTrue(
            "Expected all 10 expired hosts to refresh within 500ms, got ${refreshedHosts.size}/10 in ${elapsedMs}ms",
            completed && elapsedMs < 500L,
        )
        assertEquals(0, fallbackCalls.get())
        assertTrue(
            "Expected query threads to use foregroundQueryExecutor",
            queryThreads.all { it.startsWith("lithub-doh-query-") },
        )

        // Verify failure cooldown was NOT triggered by resolving a fresh uncached host
        val extra = dns.lookup("gist.githubusercontent.com")
        assertEquals(listOf("20.205.243.250"), extra.map { it.hostAddress })
        assertEquals(0, fallbackCalls.get())
    }

    @Test
    fun `foreground lookup is isolated from slow bulk resolveAllEndpoints contention`() {
        val hosts = GitHubIpOptimizer.MANAGED_HOSTS.map { it.host }
        val bulkSaturated = CountDownLatch(6)
        val foregroundThreadName = AtomicReference<String>()
        val bulkThreads = ConcurrentHashMap.newKeySet<String>()

        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { error("Fallback should not be called") },
                dohEndpoints = DohGitHubDns.DEFAULT_DOH_ENDPOINTS,
                dohFetcher = { url ->
                    val host = url.substringAfter("name=").substringBefore("&")
                    if (host == "gist.githubusercontent.com") {
                        foregroundThreadName.set(Thread.currentThread().name)
                        Thread.sleep(20)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"185.199.108.133"}]}"""
                    } else {
                        bulkThreads.add(Thread.currentThread().name)
                        bulkSaturated.countDown()
                        Thread.sleep(500)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.166"}]}"""
                    }
                },
            )

        val callerPool = Executors.newFixedThreadPool(hosts.size)
        try {
            val bulkFutures =
                hosts.map { host ->
                    callerPool.submit<List<String>> { dns.resolveAllEndpoints(host) }
                }

            // Wait until bulkQueryExecutor is saturated with slow 500ms bulk tasks
            assertTrue("Expected bulk executor to become saturated", bulkSaturated.await(2, TimeUnit.SECONDS))

            val startNanos = System.nanoTime()
            val foregroundResult = dns.lookup("gist.githubusercontent.com")
            val foregroundElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)

            assertEquals(listOf("185.199.108.133"), foregroundResult.map { it.hostAddress })
            assertTrue(
                "Expected foreground lookup to complete in <150ms despite bulk contention, took " +
                    "${foregroundElapsedMs}ms",
                foregroundElapsedMs < 150L,
            )
            assertTrue(
                "Expected foreground query on lithub-doh-query pool, got ${foregroundThreadName.get()}",
                foregroundThreadName.get()?.startsWith("lithub-doh-query-") == true,
            )
            assertTrue(
                "Expected bulk queries on lithub-doh-bulk pool",
                bulkThreads.isNotEmpty() && bulkThreads.all { it.startsWith("lithub-doh-bulk-") },
            )

            bulkFutures.forEach { it.cancel(true) }
        } finally {
            callerPool.shutdownNow()
        }
    }

    @Test
    fun `queryDoh wakes immediately on completion and honors hedge delay and merge grace`() {
        // 1. Fast primary response wakes immediately without hedging to secondary
        val fastSecondaryCalls = AtomicInteger(0)
        val fastDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { error("Fallback should not be called") },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                dohFetcher = { url ->
                    if (url.startsWith("https://223.5.5.5/")) {
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.168"}]}"""
                    } else {
                        fastSecondaryCalls.incrementAndGet()
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.6.7.17"}]}"""
                    }
                },
            )
        val fastStartNanos = System.nanoTime()
        val fastResult = fastDns.lookup("api.github.com")
        val fastElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - fastStartNanos)
        assertEquals(listOf("20.205.243.168"), fastResult.map { it.hostAddress })
        assertEquals(0, fastSecondaryCalls.get())
        assertTrue("Expected immediate wakeup (<100ms), took ${fastElapsedMs}ms", fastElapsedMs < 100L)

        // 2. Slow primary triggers hedged secondary after DOH_HEDGE_DELAY_MS (150ms) and merges within
        // DOH_MERGE_GRACE_MS (120ms)
        val hedgeSubmittedAtNanos = AtomicLong(0L)
        val mergeStartNanos = AtomicLong(0L)
        val mergeDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { error("Fallback should not be called") },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                dohFetcher = { url ->
                    if (url.startsWith("https://223.5.5.5/")) {
                        Thread.sleep(180)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.168"}]}"""
                    } else {
                        hedgeSubmittedAtNanos.set(System.nanoTime())
                        Thread.sleep(60)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.6.7.17"}]}"""
                    }
                },
            )
        mergeStartNanos.set(System.nanoTime())
        val mergedResult = mergeDns.lookup("github.com")
        val mergeElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - mergeStartNanos.get())
        val hedgeDelayMs = TimeUnit.NANOSECONDS.toMillis(hedgeSubmittedAtNanos.get() - mergeStartNanos.get())

        assertTrue(
            "Expected hedge delay around ${DohGitHubDns.DOH_HEDGE_DELAY_MS}ms, was ${hedgeDelayMs}ms",
            hedgeDelayMs >= DohGitHubDns.DOH_HEDGE_DELAY_MS - 20L,
        )
        assertEquals(listOf("20.205.243.168", "20.6.7.17"), mergedResult.map { it.hostAddress })
        assertTrue(
            "Expected merged result to return promptly after both endpoints complete, took ${mergeElapsedMs}ms",
            mergeElapsedMs < 400L,
        )

        // 3. When secondary stalls beyond DOH_MERGE_GRACE_MS (120ms), primary result returns once grace expires
        val graceDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { error("Fallback should not be called") },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                dohFetcher = { url ->
                    if (url.startsWith("https://223.5.5.5/")) {
                        Thread.sleep(170)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.205.243.168"}]}"""
                    } else {
                        Thread.sleep(1_000)
                        """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"20.6.7.17"}]}"""
                    }
                },
            )
        val graceStartNanos = System.nanoTime()
        val graceResult = graceDns.lookup("codeload.github.com")
        val graceElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - graceStartNanos)
        assertEquals(listOf("20.205.243.168"), graceResult.map { it.hostAddress })
        assertTrue(
            "Expected merge grace to bound wait around ~290ms (170ms + 120ms), took ${graceElapsedMs}ms",
            graceElapsedMs in 260L..600L,
        )
    }

    @Test
    fun `applyOptimizationSnapshot assigns distinct staggered TTLs within allowed bounds`() {
        val now = 200_000L
        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { emptyList() },
                clockMs = { now },
                dohFetcher = { null },
            )

        val hosts = GitHubIpOptimizer.MANAGED_HOSTS
        dns.applyOptimizationSnapshot(
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = now,
                dnsOnlyMode = false,
                hosts =
                    hosts.mapIndexed { idx, spec ->
                        DnsHostSnapshot(
                            host = spec.host,
                            group = spec.group,
                            ips = listOf("20.205.243.${10 + idx}"),
                        )
                    },
            ),
        )

        val minAllowed = now + DohGitHubDns.MIN_TTL_SECONDS * 1000L
        val maxAllowed = now + DohGitHubDns.MAX_TTL_SECONDS * 1000L
        val expirations =
            hosts.map { spec ->
                val expiresAt = dns.cachedExpiresAtMs(spec.host)
                assertNotNull("Expected cached expiration for ${spec.host}", expiresAt)
                assertTrue(
                    "Expected expiration for ${spec.host} ($expiresAt) within [$minAllowed, $maxAllowed]",
                    expiresAt!! in minAllowed..maxAllowed,
                )
                expiresAt
            }

        assertEquals(
            "Expected distinct staggered expiration timestamps across all ${hosts.size} managed hosts",
            hosts.size,
            expirations.toSet().size,
        )
    }

    @Test
    fun `defaultDohFetcher bootstrap ConnectionPool supports all DEFAULT_DOH_ENDPOINTS`() {
        assertTrue(
            "Expected bootstrap ConnectionPool maxIdleConnections >= 4",
            DohGitHubDns.DOH_BOOTSTRAP_MAX_IDLE_CONNECTIONS >= 4,
        )
        assertTrue(
            "Expected bootstrap ConnectionPool maxIdleConnections >= DEFAULT_DOH_ENDPOINTS.size",
            DohGitHubDns.DOH_BOOTSTRAP_MAX_IDLE_CONNECTIONS >= DohGitHubDns.DEFAULT_DOH_ENDPOINTS.size,
        )
    }

    @Test
    fun `parseGitHub520Json and parseGitHubMetaJson reject bogon private CGNAT and IPv6 literals`() {
        val optimizer = createTestOptimizer()

        val allBogon520 =
            optimizer.parseGitHub520Json(
                """[["127.0.0.1","avatars.githubusercontent.com"],["169.254.169.254","raw.githubusercontent.com"],""" +
                    """["10.0.0.1","github.com"],["100.64.0.1","api.github.com"]]""",
            )
        assertTrue(allBogon520.isEmpty())

        val mixed520 =
            optimizer.parseGitHub520Json(
                """[["127.0.0.1","github.com"],["185.199.109.133","avatars.githubusercontent.com"],["192.168.1.10",""" +
                    """"raw.githubusercontent.com"],["224.0.0.1","codeload.github.com"],["::1","gist.github.com"]]""",
            )
        assertEquals(mapOf("avatars.githubusercontent.com" to "185.199.109.133"), mixed520)

        val meta =
            optimizer.parseGitHubMetaJson(
                """{"api":["127.0.0.1/32","10.0.0.1/32","100.64.0.1/32","169.254.169.254/32","172.16.0.1/32",""" +
                    """"192.168.1.1/32","224.0.0.1/32","20.205.243.168/32"],"web":["0.0.0.0/32","243.185.187.39/""" +
                    """32","20.6.7.17/32"]}""",
            )
        assertEquals(listOf("20.205.243.168"), meta["api"])
        assertEquals(listOf("20.6.7.17"), meta["web"])
    }

    @Test
    fun `parseDohJson rejects bogon and IPv6 answers and retains only public IPv4s`() {
        val dns =
            DohGitHubDns(
                configProvider = NetworkAccelerationConfigProvider.Default,
                json = json,
                dohFetcher = { null },
            )

        val onlyBogon =
            dns.parseDohJson(
                rawJson = """{"Status":0,"Answer":[
                {"type":1,"TTL":60,"data":"127.0.0.1"},
                {"type":1,"TTL":60,"data":"169.254.169.254"},
                {"type":1,"TTL":60,"data":"10.0.0.1"},
                {"type":1,"TTL":60,"data":"172.16.0.1"},
                {"type":1,"TTL":60,"data":"192.168.0.1"},
                {"type":1,"TTL":60,"data":"100.64.0.1"},
                {"type":1,"TTL":60,"data":"224.0.0.1"},
                {"type":1,"TTL":60,"data":"243.185.187.39"},
                {"type":1,"TTL":60,"data":"::1"}
            ]}""",
                nowMs = 1_000L,
            )
        assertNull(onlyBogon)

        val mixed =
            dns.parseDohJson(
                rawJson = """{"Status":0,"Answer":[
                {"type":1,"TTL":30,"data":"127.0.0.1"},
                {"type":1,"TTL":120,"data":"185.199.108.133"},
                {"type":1,"TTL":30,"data":"100.64.0.1"},
                {"type":1,"TTL":180,"data":"185.199.110.133"}
            ]}""",
                nowMs = 1_000L,
            )
        assertEquals(
            listOf("185.199.108.133", "185.199.110.133"),
            mixed?.addresses?.map { it.hostAddress },
        )
        assertEquals(1_000L + 120_000L, mixed?.expiresAtMs)
    }

    @Test
    fun `resolveAllEndpoints and lookup ignore poisoned bogon endpoints and fall back when none are public`() {
        val fallbackIp = InetAddress.getByName("140.82.121.6")
        val mixedDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { listOf(fallbackIp) },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                dohFetcher = { url ->
                    if (url.startsWith("https://223.5.5.5/")) {
                        """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"127.0.0.1"},{"type":1,"TTL":60,""" +
                            """"data":"100.64.0.1"}]}"""
                    } else {
                        """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"20.205.243.168"}]}"""
                    }
                },
            )

        assertEquals(listOf("20.205.243.168"), mixedDns.resolveAllEndpoints("api.github.com"))
        assertEquals(listOf("20.205.243.168"), mixedDns.lookup("api.github.com").map { it.hostAddress })

        val allPoisonedDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { listOf(fallbackIp) },
                dohEndpoints = listOf("https://223.5.5.5/resolve"),
                dohFetcher = {
                    """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"169.254.169.254"},{"type":1,"TTL":60,""" +
                        """"data":"10.0.0.1"}]}"""
                },
            )

        assertTrue(allPoisonedDns.resolveAllEndpoints("api.github.com").isEmpty())
        assertEquals(listOf(fallbackIp), allPoisonedDns.lookup("api.github.com"))
    }

    @Test
    fun `applyOptimizationSnapshot and seedFromPersisted ignore bogon and private IPv4 literals`() {
        val fallbackIp = InetAddress.getByName("140.82.121.6")
        val dns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { listOf(fallbackIp) },
                clockMs = { 10_000L },
                dohFetcher = { null },
            )

        dns.applyOptimizationSnapshot(
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = 10_000L,
                fastlyBestIp = "127.0.0.1",
                fastlyBestRttMs = 1L,
                coreBestIp = "10.0.0.1",
                coreBestRttMs = 1L,
                hosts =
                    listOf(
                        DnsHostSnapshot(
                            host = "github.com",
                            group = DnsNodeGroup.GITHUB_CORE,
                            ips = listOf("127.0.0.1", "10.0.0.1", "100.64.0.1", "169.254.169.254", "::1"),
                            bestIp = "127.0.0.1",
                            bestRttMs = 1L,
                        ),
                        DnsHostSnapshot(
                            host = "api.github.com",
                            group = DnsNodeGroup.GITHUB_CORE,
                            ips = listOf("127.0.0.1", "20.205.243.168", "192.168.1.1"),
                            bestIp = "127.0.0.1",
                            bestRttMs = 1L,
                            ipRttMs = mapOf("127.0.0.1" to 1L, "20.205.243.168" to 42L),
                        ),
                    ),
            ),
        )

        // All-bogon host must not be cached or preferred -> falls back to fallbackDns
        assertEquals(listOf(fallbackIp), dns.lookup("github.com"))
        // Mixed host retains only the public IP
        assertEquals(listOf("20.205.243.168"), dns.lookup("api.github.com").map { it.hostAddress })
        assertNull(dns.snapshotFlow.value.fastlyBestIp)
        assertNull(dns.snapshotFlow.value.coreBestIp)

        // seedFromPersisted must also reject poisoned persisted JSON
        val poisonedPersisted =
            """{"lastRefreshedAtMs":12000,"dnsOnlyMode":false,"fastlyBestIp":"127.0.0.1",""" +
                """"fastlyBestRttMs":2,"hosts":[{"host":"avatars.githubusercontent.com","group":"FASTLY_CDN",""" +
                """"ips":["127.0.0.1","100.64.0.1","169.254.169.254"],"bestIp":"127.0.0.1","bestRttMs":2}]}"""
        val coldDns =
            DohGitHubDns(
                configProvider =
                    object : NetworkAccelerationConfigProvider {
                        override val isDohEnabled: Boolean = true
                        override val isSniDisguiseEnabled: Boolean = false
                    },
                json = json,
                fallbackDns = Dns { listOf(fallbackIp) },
                clockMs = { 12_000L },
                dohFetcher = { null },
            )
        coldDns.seedFromPersisted(poisonedPersisted)
        assertEquals(listOf(fallbackIp), coldDns.lookup("avatars.githubusercontent.com"))
        assertNull(coldDns.snapshotFlow.value.fastlyBestIp)
    }

    @Test
    fun `optimizer TCP and HTTP probes immediately reject non-public IPs`() {
        val optimizer = createTestOptimizer()
        val rejectedIps =
            listOf(
                "127.0.0.1",
                "169.254.169.254",
                "10.0.0.1",
                "100.64.0.1",
                "172.16.0.1",
                "192.168.1.1",
                "224.0.0.1",
                "243.185.187.39",
                "::1",
                "github.com",
            )
        rejectedIps.forEach { ip ->
            assertNull("tcpMedianProbeMs should reject $ip", optimizer.tcpMedianProbeMs(ip))
            assertNull("httpHeadProbeMs should reject $ip", optimizer.httpHeadProbeMs("github.com", ip, "/"))
        }
    }

    @Test
    fun `refreshAndOptimize bounds concurrency prioritizes core hosts and resolves all 10`() =
        runBlocking {
            assertEquals(8, DohGitHubDns.BULK_QUERY_EXECUTOR_THREADS)
            assertEquals(2, GitHubIpOptimizer.MAX_CONCURRENT_DOH_HOSTS)

            val stalledEndpoint = DohGitHubDns.DEFAULT_DOH_ENDPOINTS[0]
            val stalledCalls = AtomicInteger(0)
            val dispatchOrder = Collections.synchronizedList(mutableListOf<String>())
            val seenHosts = ConcurrentHashMap.newKeySet<String>()
            val activeHosts = ConcurrentHashMap.newKeySet<String>()
            val hostActiveCount = ConcurrentHashMap<String, AtomicInteger>()
            val maxConcurrentHosts = AtomicInteger(0)
            val config = testDohConfig(dnsOnlyMode = true)

            val dns =
                DohGitHubDns(
                    configProvider = config,
                    json = json,
                    fallbackDns = Dns { error("Fallback should not be called") },
                    dohEndpoints = DohGitHubDns.DEFAULT_DOH_ENDPOINTS,
                    dohFetcher = { url ->
                        val host = url.substringAfter("name=").substringBefore("&")
                        if (seenHosts.add(host)) dispatchOrder.add(host)
                        val counter = hostActiveCount.computeIfAbsent(host) { AtomicInteger(0) }
                        if (counter.incrementAndGet() == 1) {
                            activeHosts.add(host)
                            maxConcurrentHosts.accumulateAndGet(activeHosts.size, ::maxOf)
                        }
                        try {
                            if (url.startsWith(stalledEndpoint)) {
                                stalledCalls.incrementAndGet()
                                Thread.sleep(2_000L)
                                null
                            } else {
                                Thread.sleep(20L)
                                val idx = GitHubIpOptimizer.MANAGED_HOSTS.indexOfFirst { it.host == host }
                                dohAnswerJson("20.205.243.${50 + idx}")
                            }
                        } finally {
                            if (counter.decrementAndGet() == 0) activeHosts.remove(host)
                        }
                    },
                )

            val snapshot =
                createTestOptimizer(dohGitHubDns = dns, configProvider = config)
                    .refreshAndOptimize(dnsOnlyMode = true)

            assertEquals(GitHubIpOptimizer.MANAGED_HOSTS.map { it.host }, snapshot.hosts.map { it.host })
            snapshot.hosts.forEach { hostSnap ->
                assertTrue("Expected valid IPv4 results for ${hostSnap.host}", hostSnap.ips.isNotEmpty())
                assertNotNull("Expected bestIp for ${hostSnap.host}", hostSnap.bestIp)
            }
            assertTrue(
                "Expected at most 2 concurrent hosts, observed ${maxConcurrentHosts.get()}",
                maxConcurrentHosts.get() <= GitHubIpOptimizer.MAX_CONCURRENT_DOH_HOSTS,
            )
            val coreHosts =
                GitHubIpOptimizer.MANAGED_HOSTS
                    .filter { it.group == DnsNodeGroup.GITHUB_CORE }
                    .map { it.host }
                    .toSet()
            assertEquals(coreHosts, dispatchOrder.take(coreHosts.size).toSet())
            assertEquals(DohGitHubDns.ENDPOINT_FAILURE_THRESHOLD, stalledCalls.get())
        }

    @Test
    fun `per-endpoint cooldown skips after 2 failures and recovers on expiry or clearCache`() {
        var now = 100_000L
        val ep0 = "https://223.5.5.5/resolve"
        val ep1 = "https://1.12.12.12/resolve"
        val ep2 = "https://223.6.6.6/resolve"
        val ep0Calls = AtomicInteger(0)
        val ep1Calls = AtomicInteger(0)
        var ep0Healthy = false

        val dns =
            DohGitHubDns(
                configProvider = testDohConfig(),
                json = json,
                fallbackDns = Dns { error("Fallback should not be called") },
                dohEndpoints = listOf(ep0, ep1, ep2),
                clockMs = { now },
                dohFetcher = { url ->
                    when {
                        url.startsWith(ep0) -> {
                            ep0Calls.incrementAndGet()
                            if (ep0Healthy) dohAnswerJson("20.205.243.168") else null
                        }
                        url.startsWith(ep1) -> {
                            ep1Calls.incrementAndGet()
                            dohAnswerJson("20.6.7.17")
                        }
                        else -> dohAnswerJson("20.200.245.247")
                    }
                },
            )

        // Single failure does not trigger cooldown; valid IPv4 resets failure counter
        assertTrue(dns.resolveAllEndpoints("github.com").containsAll(listOf("20.6.7.17", "20.200.245.247")))
        ep0Healthy = true
        assertTrue(dns.resolveAllEndpoints("api.github.com").contains("20.205.243.168"))

        // Two consecutive failures put ep0 into 60s cooldown
        ep0Healthy = false
        dns.resolveAllEndpoints("codeload.github.com")
        dns.resolveAllEndpoints("uploads.github.com")
        assertEquals(4, ep0Calls.get())

        // During cooldown, both resolveAllEndpoints and foreground lookup skip ep0
        now += 10_000L
        assertTrue(dns.resolveAllEndpoints("gist.github.com").containsAll(listOf("20.6.7.17", "20.200.245.247")))
        assertEquals(4, ep0Calls.get())

        now += 10_000L
        val ep1BeforeLookup = ep1Calls.get()
        assertEquals(listOf("20.6.7.17"), dns.lookup("raw.githubusercontent.com").map { it.hostAddress })
        assertEquals(4, ep0Calls.get())
        assertTrue(ep1Calls.get() > ep1BeforeLookup)

        // After 60s expiry, ep0 recovers
        now += DohGitHubDns.ENDPOINT_COOLDOWN_MS
        ep0Healthy = true
        assertTrue(dns.resolveAllEndpoints("avatars.githubusercontent.com").contains("20.205.243.168"))
        assertEquals(5, ep0Calls.get())

        // Re-enter cooldown, verify skipped, then verify clearCache resets immediately
        ep0Healthy = false
        dns.resolveAllEndpoints("github.githubassets.com")
        dns.resolveAllEndpoints("camo.githubusercontent.com")
        dns.resolveAllEndpoints("objects.githubusercontent.com")
        assertEquals(7, ep0Calls.get())

        dns.clearCache()
        ep0Healthy = true
        assertTrue(dns.resolveAllEndpoints("objects.githubusercontent.com").contains("20.205.243.168"))
        assertEquals(8, ep0Calls.get())
    }

    @Test
    fun `resolveAllEndpoints still probes all endpoints when every configured endpoint is in cooldown`() {
        val now = 200_000L
        val ep0 = "https://223.5.5.5/resolve"
        val ep1 = "https://1.12.12.12/resolve"
        val ep0Calls = AtomicInteger(0)
        val ep1Calls = AtomicInteger(0)
        var healthy = false

        val dns =
            DohGitHubDns(
                configProvider = testDohConfig(),
                json = json,
                fallbackDns = Dns { emptyList() },
                dohEndpoints = listOf(ep0, ep1),
                clockMs = { now },
                dohFetcher = { url ->
                    if (url.startsWith(ep0)) {
                        ep0Calls.incrementAndGet()
                        if (healthy) dohAnswerJson("20.205.243.168") else null
                    } else {
                        ep1Calls.incrementAndGet()
                        if (healthy) dohAnswerJson("20.6.7.17") else null
                    }
                },
            )

        assertTrue(dns.resolveAllEndpoints("api.github.com").isEmpty())
        assertTrue(dns.resolveAllEndpoints("github.com").isEmpty())
        assertEquals(2, ep0Calls.get())
        assertEquals(2, ep1Calls.get())

        healthy = true
        val recovered = dns.resolveAllEndpoints("api.github.com")
        assertEquals(3, ep0Calls.get())
        assertEquals(3, ep1Calls.get())
        assertEquals(2, recovered.size)
        assertTrue(recovered.containsAll(listOf("20.205.243.168", "20.6.7.17")))
    }

    @Test
    fun `benchmark 10-host bulk resolution with 1 stalled endpoint improves completion and latency`() =
        runBlocking {
            val hosts = GitHubIpOptimizer.MANAGED_HOSTS.map { it.host }
            val endpoints = DohGitHubDns.DEFAULT_DOH_ENDPOINTS
            val stalledEndpoint = endpoints[0]

            fun simulatedFetch(url: String): String? {
                val host = url.substringAfter("name=").substringBefore("&")
                return if (url.startsWith(stalledEndpoint)) {
                    Thread.sleep(2_000L)
                    null
                } else {
                    Thread.sleep(50L)
                    val idx = hosts.indexOf(host).coerceAtLeast(0)
                    dohAnswerJson("20.205.243.${100 + idx}")
                }
            }

            val (baselineElapsedMs, baselineCompletedCount) =
                runUnboundedSixThreadBaseline(hosts, endpoints, ::simulatedFetch)

            val config = testDohConfig(dnsOnlyMode = true)
            val optimizedDns =
                DohGitHubDns(
                    configProvider = config,
                    json = json,
                    fallbackDns = Dns { error("Fallback should not be called") },
                    dohEndpoints = endpoints,
                    dohFetcher = ::simulatedFetch,
                )
            val optimizer = createTestOptimizer(dohGitHubDns = optimizedDns, configProvider = config)

            val optimizedStartNanos = System.nanoTime()
            val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = true)
            val optimizedElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - optimizedStartNanos)
            val optimizedCompletedCount = snapshot.hosts.count { it.ips.isNotEmpty() }

            assertEquals(
                "Expected 10/10 hosts to complete under optimized resolver (baseline=$baselineCompletedCount/10)",
                hosts.size,
                optimizedCompletedCount,
            )
            assertTrue(
                "Expected optimized 10-host bulk refresh (${optimizedElapsedMs}ms) to be faster than " +
                    "6-thread unbounded baseline (${baselineElapsedMs}ms)",
                optimizedElapsedMs < baselineElapsedMs,
            )
        }

    @Test
    fun `interrupted resolveAllEndpoints cancels bulk tasks without stalling subsequent calls`() {
        val hosts = GitHubIpOptimizer.MANAGED_HOSTS.map { it.host }
        val started = CountDownLatch(DohGitHubDns.BULK_QUERY_EXECUTOR_THREADS)
        val slowDns =
            DohGitHubDns(
                configProvider = testDohConfig(),
                json = json,
                fallbackDns = Dns { emptyList() },
                dohEndpoints = DohGitHubDns.DEFAULT_DOH_ENDPOINTS,
                dohFetcher = {
                    started.countDown()
                    Thread.sleep(2_000L)
                    dohAnswerJson("20.205.243.168")
                },
            )

        val callerPool = Executors.newFixedThreadPool(hosts.size)
        try {
            val bulkFutures =
                hosts.map { host ->
                    callerPool.submit<List<String>> { slowDns.resolveAllEndpoints(host) }
                }
            assertTrue("Expected bulk executor to saturate", started.await(2, TimeUnit.SECONDS))
            bulkFutures.forEach { it.cancel(true) }
        } finally {
            callerPool.shutdownNow()
            callerPool.awaitTermination(2, TimeUnit.SECONDS)
        }

        val fastDns =
            DohGitHubDns(
                configProvider = testDohConfig(),
                json = json,
                fallbackDns = Dns { emptyList() },
                dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
                dohFetcher = { dohAnswerJson("20.6.7.17") },
            )
        val startNanos = System.nanoTime()
        val resolved = fastDns.resolveAllEndpoints("api.github.com")
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)

        assertEquals(listOf("20.6.7.17"), resolved)
        assertTrue(
            "Expected subsequent resolveAllEndpoints to finish quickly (<500ms) after cancellation, " +
                "took ${elapsedMs}ms",
            elapsedMs < 500L,
        )
    }

    private fun runUnboundedSixThreadBaseline(
        hosts: List<String>,
        endpoints: List<String>,
        fetcher: (String) -> String?,
    ): Pair<Long, Int> {
        val bulkPool = Executors.newFixedThreadPool(6)
        val callerPool = Executors.newFixedThreadPool(hosts.size)
        val startNanos = System.nanoTime()
        return try {
            val hostFutures =
                hosts.map { host ->
                    callerPool.submit(
                        Callable {
                            val futures =
                                endpoints.map { endpoint ->
                                    bulkPool.submit(
                                        Callable {
                                            runCatching { fetcher("$endpoint?name=$host&type=A") }.getOrNull()
                                        },
                                    )
                                }
                            val deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(3_500L)
                            val resolved = LinkedHashSet<String>()
                            for (future in futures) {
                                val remainingMs =
                                    TimeUnit.NANOSECONDS
                                        .toMillis(deadlineNanos - System.nanoTime())
                                        .coerceAtLeast(1L)
                                runCatching { future.get(remainingMs, TimeUnit.MILLISECONDS) }
                                    .getOrNull()
                                    ?.let(resolved::add)
                            }
                            futures.forEach { it.cancel(true) }
                            resolved.isNotEmpty()
                        },
                    )
                }
            val completed = hostFutures.map { it.get(10, TimeUnit.SECONDS) }.count { it }
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos) to completed
        } finally {
            callerPool.shutdownNow()
            bulkPool.shutdownNow()
        }
    }

    private fun dohAnswerJson(ip: String): String = """{"Status":0,"Answer":[{"type":1,"TTL":120,"data":"$ip"}]}"""

    private fun testDohConfig(dnsOnlyMode: Boolean = false): NetworkAccelerationConfigProvider =
        object : NetworkAccelerationConfigProvider {
            override val isDohEnabled: Boolean = true
            override val isSniDisguiseEnabled: Boolean = false
            override val isDnsOnlyMode: Boolean = dnsOnlyMode
        }

    private fun createTestOptimizer(
        dohGitHubDns: DohGitHubDns =
            DohGitHubDns(
                configProvider = NetworkAccelerationConfigProvider.Default,
                json = json,
            ),
        configProvider: NetworkAccelerationConfigProvider = NetworkAccelerationConfigProvider.Default,
    ): GitHubIpOptimizer =
        GitHubIpOptimizer(
            dohGitHubDns = dohGitHubDns,
            configProvider = configProvider,
            sniSocketFactory =
                SniDisguiseSocketFactory(
                    delegate =
                        SniDisguiseSocketFactory.createPlatformSslSocketFactory(
                            SniDisguiseSocketFactory.createPlatformTrustManager(),
                        ),
                    configProvider = configProvider,
                ),
            trustManager = SniDisguiseSocketFactory.createPlatformTrustManager(),
            json = json,
        )
}
