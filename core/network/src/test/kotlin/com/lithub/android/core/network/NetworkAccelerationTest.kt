package com.lithub.android.core.network

import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocketFactory
import kotlin.reflect.KClass

class NetworkAccelerationTest {
    private val json =
        Json {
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

        // uploads serves *.githubusercontent.com under EmptySni, so it must use Normal SNI.
        assertEquals(SniStrategy.Normal, GitHubAccelerationPolicy.sniStrategyFor("uploads.github.com"))
        // gist gets SNI-reset on China networks and serves github.com-only cert under EmptySni;
        // disguising SNI as api.github.com yields *.github.com with strict hostname validation.
        assertEquals(
            SniStrategy.DisguisedSni("api.github.com"),
            GitHubAccelerationPolicy.sniStrategyFor("gist.github.com"),
        )
        // githubassets uses a distinct cert; GHES hosts must keep normal SNI
        assertEquals(SniStrategy.Normal, GitHubAccelerationPolicy.sniStrategyFor("github.githubassets.com"))
        assertEquals(SniStrategy.Normal, GitHubAccelerationPolicy.sniStrategyFor("github.corp.internal"))

        assertTrue(GitHubAccelerationPolicy.isBogonIpv4("243.185.187.39"))
        assertTrue(GitHubAccelerationPolicy.isBogonIpv4("127.0.0.1"))
        assertFalse(GitHubAccelerationPolicy.isBogonIpv4("20.205.243.166"))
    }

    @Test
    fun `policy rejects CGNAT and bogon IPv4 and IPv6 literals in isPublicIpv4Literal`() {
        // CGNAT 100.64.0.0/10 boundaries
        assertFalse(GitHubAccelerationPolicy.isBogonIpv4("100.63.255.255"))
        assertTrue(GitHubAccelerationPolicy.isBogonIpv4("100.64.0.0"))
        assertTrue(GitHubAccelerationPolicy.isBogonIpv4("100.64.0.1"))
        assertTrue(GitHubAccelerationPolicy.isBogonIpv4("100.127.255.255"))
        assertFalse(GitHubAccelerationPolicy.isBogonIpv4("100.128.0.0"))

        // Valid public IPv4 literals
        assertTrue(GitHubAccelerationPolicy.isPublicIpv4Literal("20.205.243.166"))
        assertTrue(GitHubAccelerationPolicy.isPublicIpv4Literal("140.82.121.4"))
        assertTrue(GitHubAccelerationPolicy.isPublicIpv4Literal("185.199.108.133"))
        assertTrue(GitHubAccelerationPolicy.isPublicIpv4Literal("100.63.255.255"))
        assertTrue(GitHubAccelerationPolicy.isPublicIpv4Literal("100.128.0.0"))

        // Rejected bogon, private, loopback, link-local, CGNAT, multicast, reserved, IPv6, and non-IPs
        val rejected =
            listOf(
                "0.0.0.0",
                "10.0.0.1",
                "100.64.0.1",
                "100.127.255.255",
                "127.0.0.1",
                "169.254.169.254",
                "172.16.0.1",
                "172.31.255.255",
                "192.168.1.1",
                "224.0.0.1",
                "243.185.187.39",
                "255.255.255.255",
                "::1",
                "fe80::1",
                "2606:50c0::1",
                "github.com",
                "",
            )
        rejected.forEach { ip ->
            assertFalse("Expected $ip to be rejected", GitHubAccelerationPolicy.isPublicIpv4Literal(ip))
        }
    }

    @Test
    fun `doh resolver parses AliDNS JSON, caches by TTL, and falls back across providers`() {
        var nowMs = 1_000_000L
        val requestedUrls = mutableListOf<String>()
        val config =
            object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = true
                override val isSniDisguiseEnabled: Boolean = true
            }
        val fallbackCalls = mutableListOf<String>()
        val fallbackDns =
            object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    fallbackCalls.add(hostname)
                    return listOf(InetAddress.getByName("127.0.0.1"))
                }
            }

        val dns =
            DohGitHubDns(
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
                        """{"Status":0,"Answer":[{"name":"raw.githubusercontent.com.","type":1,"TTL":60,""" +
                            """"data":"185.199.108.133"},{"name":"raw.githubusercontent.com.","type":1,"TTL":60,""" +
                            """"data":"185.199.110.133"}]}"""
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
        val config =
            object : NetworkAccelerationConfigProvider {
                override val isDohEnabled: Boolean = false
            }
        val dns =
            DohGitHubDns(
                configProvider = config,
                json = json,
                fallbackDns =
                    object : Dns {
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
        val config =
            object : NetworkAccelerationConfigProvider {
                override val isSniDisguiseEnabled: Boolean
                    get() = sniEnabled
            }

        val capturedHosts = mutableListOf<String?>()
        val fakeDelegate =
            object : SSLSocketFactory() {
                override fun getDefaultCipherSuites(): Array<String> = emptyArray()

                override fun getSupportedCipherSuites(): Array<String> = emptyArray()

                override fun createSocket(
                    s: Socket,
                    host: String?,
                    port: Int,
                    autoClose: Boolean,
                ): Socket {
                    capturedHosts.add(host)
                    return Socket()
                }

                override fun createSocket(
                    host: String,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: String,
                    port: Int,
                    localHost: InetAddress,
                    localPort: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: InetAddress,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    address: InetAddress,
                    port: Int,
                    localAddress: InetAddress,
                    localPort: Int,
                ): Socket = Socket()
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

    @Test
    fun `sni fallback remembers failed host during cooldown and clears on demand`() {
        var nowMs = 1_000_000L
        val config =
            object : NetworkAccelerationConfigProvider {
                override val isSniDisguiseEnabled: Boolean = true
            }
        val capturedHosts = mutableListOf<String?>()
        val fakeDelegate =
            object : SSLSocketFactory() {
                override fun getDefaultCipherSuites(): Array<String> = emptyArray()

                override fun getSupportedCipherSuites(): Array<String> = emptyArray()

                override fun createSocket(
                    s: Socket,
                    host: String?,
                    port: Int,
                    autoClose: Boolean,
                ): Socket {
                    capturedHosts.add(host)
                    return Socket()
                }

                override fun createSocket(
                    host: String,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: String,
                    port: Int,
                    localHost: InetAddress,
                    localPort: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: InetAddress,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    address: InetAddress,
                    port: Int,
                    localAddress: InetAddress,
                    localPort: Int,
                ): Socket = Socket()
            }
        val factory =
            SniDisguiseSocketFactory(
                delegate = fakeDelegate,
                configProvider = config,
                clockMs = { nowMs },
            )

        assertTrue(factory.shouldUseEmptySni("api.github.com"))
        factory.recordSniFailure("API.GitHub.COM.")
        assertFalse(factory.shouldUseEmptySni("api.github.com"))

        // During cooldown -> normal SNI host is preserved
        factory.createSocket(Socket(), "api.github.com", 443, true)
        assertEquals("api.github.com", capturedHosts.last())

        // Other hosts keep using EmptySni
        factory.createSocket(Socket(), "github.com", 443, true)
        assertNull(capturedHosts.last())

        // After cooldown expires -> EmptySni resumes
        nowMs += SniDisguiseSocketFactory.NORMAL_SNI_FALLBACK_COOLDOWN_MS + 1L
        assertTrue(factory.shouldUseEmptySni("api.github.com"))
        factory.createSocket(Socket(), "api.github.com", 443, true)
        assertNull(capturedHosts.last())

        // clearFallbacks resets immediately
        factory.recordSniFailure("api.github.com")
        assertFalse(factory.shouldUseEmptySni("api.github.com"))
        factory.clearFallbacks()
        assertTrue(factory.shouldUseEmptySni("api.github.com"))
    }

    @Test
    fun `sni fallback interceptor retries once on handshake failure and skips non-handshake errors`() {
        var nowMs = 1_000_000L
        val config =
            object : NetworkAccelerationConfigProvider {
                override val isSniDisguiseEnabled: Boolean = true
            }
        val fakeDelegate =
            object : SSLSocketFactory() {
                override fun getDefaultCipherSuites(): Array<String> = emptyArray()

                override fun getSupportedCipherSuites(): Array<String> = emptyArray()

                override fun createSocket(
                    s: Socket,
                    host: String?,
                    port: Int,
                    autoClose: Boolean,
                ): Socket = Socket()

                override fun createSocket(
                    host: String,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: String,
                    port: Int,
                    localHost: InetAddress,
                    localPort: Int,
                ): Socket = Socket()

                override fun createSocket(
                    host: InetAddress,
                    port: Int,
                ): Socket = Socket()

                override fun createSocket(
                    address: InetAddress,
                    port: Int,
                    localAddress: InetAddress,
                    localPort: Int,
                ): Socket = Socket()
            }
        val factory =
            SniDisguiseSocketFactory(
                delegate = fakeDelegate,
                configProvider = config,
                clockMs = { nowMs },
            )
        val interceptor = SniFallbackInterceptor(factory)
        val request = Request.Builder().url("https://api.github.com/zen").build()

        var attempts = 0
        val okResponse =
            Response
                .Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("ok".toResponseBody("text/plain".toMediaType()))
                .build()

        val retryChain =
            object : StubInterceptorChain() {
                override fun request(): Request = request

                override fun call(): Call = fakeCall(request)

                override fun proceed(request: Request): Response {
                    attempts++
                    if (attempts == 1) {
                        assertTrue(factory.shouldUseEmptySni(request.url.host))
                        throw SSLHandshakeException("Handshake failed")
                    }
                    assertFalse(factory.shouldUseEmptySni(request.url.host))
                    return okResponse
                }
            }

        val response = interceptor.intercept(retryChain)
        assertEquals(200, response.code)
        assertEquals(2, attempts)

        // Non-handshake SSLException should not trigger fallback or retry
        factory.clearFallbacks()
        var nonHandshakeAttempts = 0
        val nonHandshakeChain =
            object : StubInterceptorChain() {
                override fun request(): Request = request

                override fun call(): Call = fakeCall(request)

                override fun proceed(request: Request): Response {
                    nonHandshakeAttempts++
                    throw SSLException("Connection reset")
                }
            }
        val caught = runCatching { interceptor.intercept(nonHandshakeChain) }.exceptionOrNull()
        assertTrue(caught is SSLException)
        assertEquals(1, nonHandshakeAttempts)
        assertTrue(factory.shouldUseEmptySni("api.github.com"))
    }

    private fun fakeCall(request: Request): Call =
        object : Call {
            override fun request(): Request = request

            override fun execute(): Response = throw UnsupportedOperationException()

            override fun enqueue(responseCallback: Callback) = throw UnsupportedOperationException()

            override fun cancel() = Unit

            override fun isExecuted(): Boolean = false

            override fun isCanceled(): Boolean = false

            override fun timeout(): Timeout = Timeout.NONE

            override fun clone(): Call = this

            override fun addEventListener(eventListener: EventListener) = Unit

            override fun <T : Any> tag(type: KClass<T>): T? = null

            override fun <T> tag(type: Class<out T>): T? = null

            override fun <T : Any> tag(
                type: KClass<T>,
                computeIfAbsent: () -> T,
            ): T = computeIfAbsent()

            override fun <T : Any> tag(
                type: Class<T>,
                computeIfAbsent: () -> T,
            ): T = computeIfAbsent()
        }
}
