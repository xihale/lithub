package com.lithub.android.core.network

import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import okhttp3.Interceptor
import okhttp3.Response
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLProtocolException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * TLS [SSLSocketFactory] that applies [GitHubAccelerationPolicy.sniStrategyFor] to public GitHub
 * hosts when SNI acceleration is enabled, while preserving:
 * - Native platform/Conscrypt [SSLSocket] instances (keeping HTTP/2 ALPN & TLS 1.3 intact)
 * - Strict platform [X509TrustManager] CA certificate chain validation
 * - Strict OkHttp [javax.net.ssl.HostnameVerifier] verification against the real target host
 */
class SniDisguiseSocketFactory(
    private val delegate: SSLSocketFactory,
    private val configProvider: NetworkAccelerationConfigProvider,
    private val clockMs: () -> Long = System::currentTimeMillis,
) : SSLSocketFactory() {
    private val normalSniFallbackUntilMs = ConcurrentHashMap<String, Long>()

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(
        s: Socket,
        host: String?,
        port: Int,
        autoClose: Boolean,
    ): Socket {
        val strategy = resolveStrategy(host)
        val effectiveSniHost =
            when (strategy) {
                SniStrategy.Normal -> host
                SniStrategy.EmptySni -> null
                is SniStrategy.DisguisedSni -> strategy.sniHost
            }
        val socket = delegate.createSocket(s, effectiveSniHost, port, autoClose)
        if (socket is SSLSocket) {
            applySniParameters(socket, strategy)
        }
        return socket
    }

    override fun createSocket(
        host: String,
        port: Int,
    ): Socket {
        val strategy = resolveStrategy(host)
        val socket = delegate.createSocket(host, port)
        if (socket is SSLSocket) {
            applySniParameters(socket, strategy)
        }
        return socket
    }

    override fun createSocket(
        host: String,
        port: Int,
        localHost: InetAddress,
        localPort: Int,
    ): Socket {
        val strategy = resolveStrategy(host)
        val socket = delegate.createSocket(host, port, localHost, localPort)
        if (socket is SSLSocket) {
            applySniParameters(socket, strategy)
        }
        return socket
    }

    override fun createSocket(
        host: InetAddress,
        port: Int,
    ): Socket = delegate.createSocket(host, port)

    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int,
    ): Socket = delegate.createSocket(address, port, localAddress, localPort)

    fun shouldUseEmptySni(host: String?): Boolean = resolveStrategy(host) == SniStrategy.EmptySni

    fun recordSniFailure(host: String) {
        val normalized = GitHubAccelerationPolicy.normalizeHost(host)
        if (normalized.isEmpty()) return
        normalSniFallbackUntilMs[normalized] = clockMs() + NORMAL_SNI_FALLBACK_COOLDOWN_MS
    }

    fun clearFallbacks() {
        normalSniFallbackUntilMs.clear()
    }

    private fun resolveStrategy(host: String?): SniStrategy {
        if (!configProvider.isSniDisguiseEnabled || host.isNullOrBlank()) {
            return SniStrategy.Normal
        }
        val normalized = GitHubAccelerationPolicy.normalizeHost(host)
        val fallbackUntil = normalSniFallbackUntilMs[normalized]
        if (fallbackUntil != null) {
            if (clockMs() < fallbackUntil) {
                return SniStrategy.Normal
            }
            normalSniFallbackUntilMs.remove(normalized, fallbackUntil)
        }
        return GitHubAccelerationPolicy.sniStrategyFor(normalized)
    }

    private fun applySniParameters(
        socket: SSLSocket,
        strategy: SniStrategy,
    ) {
        when (strategy) {
            SniStrategy.Normal -> Unit
            SniStrategy.EmptySni -> {
                val params = socket.sslParameters
                params.serverNames = emptyList()
                socket.sslParameters = params
            }
            is SniStrategy.DisguisedSni -> {
                val params = socket.sslParameters
                params.serverNames = listOf(SNIHostName(strategy.sniHost))
                socket.sslParameters = params
            }
        }
    }

    companion object {
        internal const val NORMAL_SNI_FALLBACK_COOLDOWN_MS = 5 * 60_000L

        fun createPlatformTrustManager(): X509TrustManager {
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(null as KeyStore?)
            return factory.trustManagers
                .filterIsInstance<X509TrustManager>()
                .firstOrNull()
                ?: error("No platform X509TrustManager available")
        }

        fun createPlatformSslSocketFactory(trustManager: X509TrustManager): SSLSocketFactory {
            val context = SSLContext.getInstance("TLS")
            context.init(null, arrayOf(trustManager), null)
            return context.socketFactory
        }
    }
}

/**
 * Retries once with standard TLS SNI when an [SniStrategy.EmptySni] handshake fails with a
 * handshake-stage [SSLException], keeping the host on normal SNI for the cooldown window.
 */
class SniFallbackInterceptor(
    private val sniSocketFactory: SniDisguiseSocketFactory,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val attemptedEmptySni = sniSocketFactory.shouldUseEmptySni(host)
        return try {
            chain.proceed(request)
        } catch (error: SSLException) {
            if (attemptedEmptySni && !chain.call().isCanceled() && isHandshakeFailure(error)) {
                sniSocketFactory.recordSniFailure(host)
                chain.proceed(request)
            } else {
                throw error
            }
        }
    }

    private fun isHandshakeFailure(error: SSLException): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 4) {
            if (current is SSLHandshakeException ||
                current is SSLPeerUnverifiedException ||
                current is SSLProtocolException
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }
}
