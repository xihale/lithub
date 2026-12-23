package com.lithub.android.core.network

import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.serialization.json.Json
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `host-scoped L7 failure cooldown demotes blackholed IP only for that host`() {
        var now = 10_000L
        val badIp = InetAddress.getByName("20.247.166.64")
        val goodIp = InetAddress.getByName("20.6.7.17")

        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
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
                hosts = listOf(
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
        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns { emptyList() },
            clockMs = { 5_000L },
            dohFetcher = { null },
        )

        val snapshot = DnsOptimizationSnapshot(
            lastRefreshedAtMs = 5_000L,
            dnsOnlyMode = false,
            fastlyBestIp = "185.199.110.133",
            fastlyBestRttMs = 69L,
            hosts = listOf(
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

        val coldDns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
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
        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            dohEndpoints = listOf(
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
        val optimizer = GitHubIpOptimizer(
            dohGitHubDns = DohGitHubDns(
                configProvider = NetworkAccelerationConfigProvider.Default,
                json = json,
            ),
            configProvider = NetworkAccelerationConfigProvider.Default,
            sniSocketFactory = SniDisguiseSocketFactory(
                delegate = SniDisguiseSocketFactory.createPlatformSslSocketFactory(
                    SniDisguiseSocketFactory.createPlatformTrustManager(),
                ),
                configProvider = NetworkAccelerationConfigProvider.Default,
            ),
            trustManager = SniDisguiseSocketFactory.createPlatformTrustManager(),
            json = json,
        )

        val g520 = optimizer.parseGitHub520Json(
            """[["185.199.109.133","avatars.githubusercontent.com"],["20.6.7.17","github.com"]]""",
        )
        assertEquals("185.199.109.133", g520["avatars.githubusercontent.com"])
        assertEquals("20.6.7.17", g520["github.com"])

        val meta = optimizer.parseGitHubMetaJson(
            """{"api":["192.30.252.0/22","2606:50c0::/32","20.205.243.168/32","20.27.177.116/32"],"web":["20.200.245.247/32","20.247.166.64/28"]}""",
        )
        assertEquals(listOf("20.205.243.168", "20.27.177.116"), meta["api"])
        assertEquals(listOf("20.200.245.247"), meta["web"])
    }

    @Test
    fun `parseGitHub520Json and parseGitHubMetaJson reject bogon private CGNAT and IPv6 literals`() {
        val optimizer = createTestOptimizer()

        val allBogon520 = optimizer.parseGitHub520Json(
            """[["127.0.0.1","avatars.githubusercontent.com"],["169.254.169.254","raw.githubusercontent.com"],["10.0.0.1","github.com"],["100.64.0.1","api.github.com"]]""",
        )
        assertTrue(allBogon520.isEmpty())

        val mixed520 = optimizer.parseGitHub520Json(
            """[["127.0.0.1","github.com"],["185.199.109.133","avatars.githubusercontent.com"],["192.168.1.10","raw.githubusercontent.com"],["224.0.0.1","codeload.github.com"],["::1","gist.github.com"]]""",
        )
        assertEquals(mapOf("avatars.githubusercontent.com" to "185.199.109.133"), mixed520)

        val meta = optimizer.parseGitHubMetaJson(
            """{"api":["127.0.0.1/32","10.0.0.1/32","100.64.0.1/32","169.254.169.254/32","172.16.0.1/32","192.168.1.1/32","224.0.0.1/32","20.205.243.168/32"],"web":["0.0.0.0/32","243.185.187.39/32","20.6.7.17/32"]}""",
        )
        assertEquals(listOf("20.205.243.168"), meta["api"])
        assertEquals(listOf("20.6.7.17"), meta["web"])
    }

    @Test
    fun `parseDohJson rejects bogon and IPv6 answers and retains only public IPv4s`() {
        val dns = DohGitHubDns(
            configProvider = NetworkAccelerationConfigProvider.Default,
            json = json,
            dohFetcher = { null },
        )

        val onlyBogon = dns.parseDohJson(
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

        val mixed = dns.parseDohJson(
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
        val mixedDns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns { listOf(fallbackIp) },
            dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
            dohFetcher = { url ->
                if (url.startsWith("https://223.5.5.5/")) {
                    """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"127.0.0.1"},{"type":1,"TTL":60,"data":"100.64.0.1"}]}"""
                } else {
                    """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"20.205.243.168"}]}"""
                }
            },
        )

        assertEquals(listOf("20.205.243.168"), mixedDns.resolveAllEndpoints("api.github.com"))
        assertEquals(listOf("20.205.243.168"), mixedDns.lookup("api.github.com").map { it.hostAddress })

        val allPoisonedDns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = false
            },
            json = json,
            fallbackDns = Dns { listOf(fallbackIp) },
            dohEndpoints = listOf("https://223.5.5.5/resolve"),
            dohFetcher = {
                """{"Status":0,"Answer":[{"type":1,"TTL":60,"data":"169.254.169.254"},{"type":1,"TTL":60,"data":"10.0.0.1"}]}"""
            },
        )

        assertTrue(allPoisonedDns.resolveAllEndpoints("api.github.com").isEmpty())
        assertEquals(listOf(fallbackIp), allPoisonedDns.lookup("api.github.com"))
    }

    @Test
    fun `applyOptimizationSnapshot and seedFromPersisted ignore bogon and private IPv4 literals`() {
        val fallbackIp = InetAddress.getByName("140.82.121.6")
        val dns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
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
                hosts = listOf(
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
        val poisonedPersisted = """{"lastRefreshedAtMs":12000,"dnsOnlyMode":false,"fastlyBestIp":"127.0.0.1","fastlyBestRttMs":2,"hosts":[{"host":"avatars.githubusercontent.com","group":"FASTLY_CDN","ips":["127.0.0.1","100.64.0.1","169.254.169.254"],"bestIp":"127.0.0.1","bestRttMs":2}]}"""
        val coldDns = DohGitHubDns(
            configProvider = object : NetworkAccelerationConfigProvider {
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
        val rejectedIps = listOf(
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

    private fun createTestOptimizer(): GitHubIpOptimizer = GitHubIpOptimizer(
        dohGitHubDns = DohGitHubDns(
            configProvider = NetworkAccelerationConfigProvider.Default,
            json = json,
        ),
        configProvider = NetworkAccelerationConfigProvider.Default,
        sniSocketFactory = SniDisguiseSocketFactory(
            delegate = SniDisguiseSocketFactory.createPlatformSslSocketFactory(
                SniDisguiseSocketFactory.createPlatformTrustManager(),
            ),
            configProvider = NetworkAccelerationConfigProvider.Default,
        ),
        trustManager = SniDisguiseSocketFactory.createPlatformTrustManager(),
        json = json,
    )
}
