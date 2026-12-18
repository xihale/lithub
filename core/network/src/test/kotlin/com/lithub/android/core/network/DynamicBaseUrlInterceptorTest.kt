package com.lithub.android.core.network

import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class DynamicBaseUrlInterceptorTest {

    private class FakeChain(
        private val initialRequest: Request,
    ) : Interceptor.Chain {
        var proceededRequest: Request? = null
            private set

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }

    private fun ghesProvider(host: String = "git.corp.example"): GitHubEndpointProvider =
        object : GitHubEndpointProvider {
            override val host: String = host
            override val apiBaseUrl: String = "https://$host/api/v3/"
            override val webBaseUrl: String = "https://$host/"
            override val allowedApiHost: String = host
        }

    @Test
    fun `passes through github_com REST and GraphQL requests unchanged`() {
        val interceptor = DynamicBaseUrlInterceptor(GitHubEndpointProvider.Default)

        val restChain = FakeChain(Request.Builder().url("https://api.github.com/user/repos?per_page=20").build())
        interceptor.intercept(restChain)
        assertEquals("https://api.github.com/user/repos?per_page=20", restChain.proceededRequest?.url?.toString())

        val graphqlChain = FakeChain(Request.Builder().url("https://api.github.com/graphql").build())
        interceptor.intercept(graphqlChain)
        assertEquals("https://api.github.com/graphql", graphqlChain.proceededRequest?.url?.toString())
    }

    @Test
    fun `rewrites REST requests to GHES api v3 preserving query params`() {
        val interceptor = DynamicBaseUrlInterceptor(ghesProvider("git.corp.example"))

        val chain = FakeChain(
            Request.Builder().url("https://api.github.com/repos/acme/core/issues?state=open&page=2").build(),
        )
        interceptor.intercept(chain)

        assertEquals(
            "https://git.corp.example/api/v3/repos/acme/core/issues?state=open&page=2",
            chain.proceededRequest?.url?.toString(),
        )
    }

    @Test
    fun `rewrites GraphQL requests to GHES api graphql`() {
        val interceptor = DynamicBaseUrlInterceptor(ghesProvider("git.corp.example"))

        val chain = FakeChain(
            Request.Builder().url("https://api.github.com/graphql").build(),
        )
        interceptor.intercept(chain)

        assertEquals(
            "https://git.corp.example/api/graphql",
            chain.proceededRequest?.url?.toString(),
        )
    }

    @Test
    fun `does not rewrite non-api_github_com hosts even when GHES is active`() {
        val interceptor = DynamicBaseUrlInterceptor(ghesProvider("git.corp.example"))

        val chain = FakeChain(
            Request.Builder().url("https://objects.githubusercontent.com/artifact/123").build(),
        )
        interceptor.intercept(chain)

        assertEquals(
            "https://objects.githubusercontent.com/artifact/123",
            chain.proceededRequest?.url?.toString(),
        )
    }

    @Test
    fun `normalizeHost normalizes valid GHES hosts and rejects unsafe values`() {
        val normalized = GitHubEndpointProvider.normalizeHost("https://Git.Corp.Example/api/v3/")
        assertEquals("git.corp.example", normalized?.host)
        assertEquals("https://git.corp.example/api/v3/", normalized?.apiBaseUrl)
        assertEquals("https://git.corp.example/", normalized?.webBaseUrl)
        assertEquals("git.corp.example", normalized?.allowedApiHost)

        val defaultHost = GitHubEndpointProvider.normalizeHost("github.com")
        assertEquals("github.com", defaultHost?.host)
        assertEquals("https://api.github.com/", defaultHost?.apiBaseUrl)

        assertNull(GitHubEndpointProvider.normalizeHost(""))
        assertNull(GitHubEndpointProvider.normalizeHost("http://git.corp.example"))
        assertNull(GitHubEndpointProvider.normalizeHost("git.corp.example/extra/path"))
        assertNull(GitHubEndpointProvider.normalizeHost("user@git.corp.example"))
    }
}
