package com.lithub.android.core.network

import kotlinx.serialization.json.Json
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class NetworkAccelerationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `policy matches public GitHub hosts and excludes GHES and IP literals`() {
        assertTrue(GitHubAccelerationPolicy.isAcceleratedGitHubHost("api.github.com"))
        assertTrue(GitHubAccelerationPolicy.isAcceleratedGitHubHost("GitHub.COM."))
        assertTrue(GitHubAccelerationPolicy.isAcceleratedGitHubHost("raw.githubusercontent.com"))
        assertTrue(GitHubAccelerationPolicy.isAcceleratedGitHubHost("avatars.githubusercontent.com"))
        assertTrue(GitHubAccelerationPolicy.isAcceleratedGitHubHost("github.githubassets.com"))

        assertFalse(GitHubAccelerationPolicy.isAcceleratedGitHubHost("github.corp.internal"))
        assertFalse(GitHubAccelerationPolicy.isAcceleratedGitHubHost("git.example.com"))
        assertFalse(GitHubAccelerationPolicy.isAcceleratedGitHubHost("223.5.5.5"))
        assertFalse(GitHubAccelerationPolicy.isAcceleratedGitHubHost("240c::6644"))
        assertFalse(GitHubAccelerationPolicy.isAcceleratedGitHubHost(""))
    }

    @Test
    fun `policy assigns EmptySni only to verified GitHub and Fastly hosts`() {
        assertEquals(SniStrategy.EmptySni, GitHubAccelerationPolicy.sniStrategyFor("api.github.com"))
        assertEquals(SniStrategy.EmptySni, GitHubAccelerationPolicy.sniStrategyFor("github.com"))
        assertEquals(SniStrategy.EmptySni, GitHubAccelerationPolicy.sniStrategyFor("raw.githubusercontent.com"))
        assertEquals(SniStrategy.EmptySni, GitHubAccelerationPolicy.sniStrategyFor("avatars.githubusercontent.com"))

        // githubassets uses a distinct cert; GHES hosts must keep normal SNI
        assertEquals(SniStrategy.Normal, GitHubAccelerationPolicy.sniStrategyFor("github.githubassets.com"))
        assertEquals(SniStrategy.Normal, GitHubAccelerationPolicy.sniStrategyFor("github.corp.internal"))
    }

    @Test
    fun `doh resolver parses AliDNS JSON, caches by TTL, and falls back across providers`() {
        var nowMs = 1_000_000L
        val requestedUrls = mutableListOf<String>()
        val config = object : NetworkAccelerationConfigProvider {
            override val isDohEnabled: Boolean = true
            override val isSniDisguiseEnabled: Boolean = true
        }
        val fallbackCalls = mutableListOf<String>()
        val fallbackDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                fallbackCalls.add(hostname)
                return listOf(InetAddress.getByName("127.0.0.1"))
            }
        }

        val dns = DohGitHubDns(
            configProvider = config,
            json = json,
            fallbackDns = fallbackDns,
            dohEndpoints = listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve"),
            clockMs = { nowMs },
            dohFetcher = { url ->
                requestedUrls.add(url)
                if (url.startsWith("https://223.5.5.5")) {
                    null // simulate primary failure -> should fall back to 1.12.12.12
                } else {
                    """{"Status":0,"Answer":[{"name":"raw.githubusercontent.com.","type":1,"TTL":60,"data":"185.199.108.133"},{"name":"raw.githubusercontent.com.","type":1,"TTL":60,"data":"185.199.110.133"}]}"""
                }
            },
        )

        val first = dns.lookup("raw.githubusercontent.com")
        assertEquals(listOf("185.199.108.133", "185.199.110.133"), first.map { it.hostAddress })
        assertEquals(2, requestedUrls.size)
        assertTrue(fallbackCalls.isEmpty())

        // Cached within TTL
        nowMs += 30_000L
        val second = dns.lookup("raw.githubusercontent.com")
        assertEquals(listOf("185.199.108.133", "185.199.110.133"), second.map { it.hostAddress })
        assertEquals(2, requestedUrls.size)

        // Failed IP is deprioritized behind healthy IPs
        dns.recordConnectFailure(InetAddress.getByName("185.199.108.133"))
        val reordered = dns.lookup("raw.githubusercontent.com")
        assertEquals(listOf("185.199.110.133", "185.199.108.133"), reordered.map { it.hostAddress })

        // Non-GitHub host bypasses DoH completely
        val ghes = dns.lookup("github.corp.internal")
        assertEquals(listOf("127.0.0.1"), ghes.map { it.hostAddress })
        assertEquals(listOf("github.corp.internal"), fallbackCalls)
    }

    @Test
    fun `doh resolver delegates to system DNS when disabled`() {
        var dohCalled = false
        val config = object : NetworkAccelerationConfigProvider {
            override val isDohEnabled: Boolean = false
        }
        val dns = DohGitHubDns(
            configProvider = config,
            json = json,
            fallbackDns = object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    listOf(InetAddress.getByName("10.0.0.1"))
            },
            dohFetcher = {
                dohCalled = true
                null
            },
        )

        val result = dns.lookup("api.github.com")
        assertEquals(listOf("10.0.0.1"), result.map { it.hostAddress })
        assertFalse(dohCalled)
    }

    @Test
    fun `sni socket factory omits SNI for GitHub hosts when enabled and preserves normal SNI when disabled`() {
        var sniEnabled = true
        val config = object : NetworkAccelerationConfigProvider {
            override val isSniDisguiseEnabled: Boolean
                get() = sniEnabled
        }

        val capturedHosts = mutableListOf<String?>()
        val fakeDelegate = object : SSLSocketFactory() {
            override fun getDefaultCipherSuites(): Array<String> = emptyArray()
            override fun getSupportedCipherSuites(): Array<String> = emptyArray()
            override fun createSocket(s: Socket, host: String?, port: Int, autoClose: Boolean): Socket {
                capturedHosts.add(host)
                return Socket()
            }
            override fun createSocket(host: String, port: Int): Socket = Socket()
            override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket = Socket()
            override fun createSocket(host: InetAddress, port: Int): Socket = Socket()
            override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket = Socket()
        }

        val factory = SniDisguiseSocketFactory(delegate = fakeDelegate, configProvider = config)

        // Accelerated GitHub host -> null SNI host passed to platform factory
        factory.createSocket(Socket(), "raw.githubusercontent.com", 443, true)
        assertNull(capturedHosts.last())

        // GHES host -> real host preserved
        factory.createSocket(Socket(), "github.corp.internal", 443, true)
        assertEquals("github.corp.internal", capturedHosts.last())

        // Disabled -> real host preserved even for GitHub
        sniEnabled = false
        factory.createSocket(Socket(), "raw.githubusercontent.com", 443, true)
        assertEquals("raw.githubusercontent.com", capturedHosts.last())
    }
}
