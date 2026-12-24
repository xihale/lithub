package com.lithub.android.core.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceHelperTest {
    @Test
    fun `generateCodeVerifier produces RFC 7636 url-safe verifier`() {
        val verifier1 = PkceHelper.generateCodeVerifier()
        val verifier2 = PkceHelper.generateCodeVerifier()

        // 64 bytes -> 86 Base64URL chars without padding
        assertEquals(86, verifier1.length)
        assertNotEquals(verifier1, verifier2)
        assertTrue(verifier1.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertFalse(verifier1.contains("="))
    }

    @Test
    fun `generateCodeChallenge matches RFC 7636 Appendix B test vector`() {
        // RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"

        assertEquals(expectedChallenge, PkceHelper.generateCodeChallenge(verifier))
    }

    @Test
    fun `generateState produces unique url-safe token`() {
        val state1 = PkceHelper.generateState()
        val state2 = PkceHelper.generateState()

        assertTrue(state1.length >= 43)
        assertNotEquals(state1, state2)
        assertTrue(state1.matches(Regex("^[A-Za-z0-9_-]+$")))
    }

    @Test
    fun `buildAuthorizeUrl encodes all required PKCE query parameters`() {
        val url =
            PkceHelper.buildAuthorizeUrl(
                clientId = "Iv1.testClientId",
                redirectUri = "lithub://oauth/callback",
                codeChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
                state = "random_state_123",
                scope = "repo read:user notifications",
            )

        val parsed = url.toHttpUrl()
        assertEquals("https", parsed.scheme)
        assertEquals("github.com", parsed.host)
        assertEquals("/login/oauth/authorize", parsed.encodedPath)
        assertEquals("Iv1.testClientId", parsed.queryParameter("client_id"))
        assertEquals("lithub://oauth/callback", parsed.queryParameter("redirect_uri"))
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", parsed.queryParameter("code_challenge"))
        assertEquals("S256", parsed.queryParameter("code_challenge_method"))
        assertEquals("random_state_123", parsed.queryParameter("state"))
        assertEquals("repo read:user notifications", parsed.queryParameter("scope"))
    }
}
