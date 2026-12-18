package com.lithub.android.core.network

import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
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
) : SSLSocketFactory() {

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(
        s: Socket,
        host: String?,
        port: Int,
        autoClose: Boolean,
    ): Socket {
        val strategy = resolveStrategy(host)
        val effectiveSniHost = when (strategy) {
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

    override fun createSocket(host: String, port: Int): Socket {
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

    override fun createSocket(host: InetAddress, port: Int): Socket =
        delegate.createSocket(host, port)

    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int,
    ): Socket = delegate.createSocket(address, port, localAddress, localPort)

    private fun resolveStrategy(host: String?): SniStrategy {
        if (!configProvider.isSniDisguiseEnabled || host.isNullOrBlank()) {
            return SniStrategy.Normal
        }
        return GitHubAccelerationPolicy.sniStrategyFor(host)
    }

    private fun applySniParameters(socket: SSLSocket, strategy: SniStrategy) {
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
