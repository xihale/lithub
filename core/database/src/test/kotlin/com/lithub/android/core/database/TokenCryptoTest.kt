package com.lithub.android.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class TokenCryptoTest {
    private class InMemoryKeyProvider(
        private var key: SecretKey? = generateAesKey(),
        var onGetExisting: (() -> SecretKey?)? = null,
        var onGetOrCreate: (() -> SecretKey)? = null,
    ) : TokenKeyProvider {
        var deleteCount: Int = 0
            private set

        override fun getExistingKey(): SecretKey? {
            onGetExisting?.let { return it() }
            return key
        }

        override fun getOrCreateKey(): SecretKey {
            onGetOrCreate?.let { return it() }
            val existing = key
            if (existing != null) return existing
            return generateAesKey().also { key = it }
        }

        override fun deleteKey() {
            deleteCount++
            key = null
        }

        companion object {
            fun generateAesKey(): SecretKey {
                val generator = KeyGenerator.getInstance("AES")
                generator.init(256)
                return generator.generateKey()
            }
        }
    }

    @Test
    fun `encrypt and decrypt round-trip with AAD purpose binding`() {
        val crypto = TokenCrypto(InMemoryKeyProvider())
        val plaintext = "ghp_super_secret_token_12345"

        val encrypted = crypto.encrypt(plaintext, purpose = "access_token")
        assertNotEquals(plaintext, encrypted)
        assertEquals(plaintext, crypto.decrypt(encrypted, purpose = "access_token"))
    }

    @Test
    fun `decrypt rejects ciphertext encrypted under a different AAD purpose`() {
        val crypto = TokenCrypto(InMemoryKeyProvider())
        val encrypted = crypto.encrypt("verifier_secret", purpose = "pkce_code_verifier")

        assertNull(crypto.decrypt(encrypted, purpose = "access_token"))
        assertNull(crypto.decrypt(encrypted, purpose = null))
    }

    @Test
    fun `decrypt gracefully falls back to no-AAD for legacy stored ciphertexts`() {
        val crypto = TokenCrypto(InMemoryKeyProvider())
        val legacyEncrypted = crypto.encrypt("ghp_legacy_cipher_token", purpose = null)

        assertEquals(
            "ghp_legacy_cipher_token",
            crypto.decrypt(legacyEncrypted, purpose = "access_token"),
        )
    }

    @Test
    fun `decrypt returns null on ProviderException and IOException without crashing`() {
        val provider = InMemoryKeyProvider()
        val crypto = TokenCrypto(provider)
        val encrypted = crypto.encrypt("ghp_token", purpose = "access_token")

        provider.onGetExisting = { throw ProviderException("Keystore locked") }
        assertNull(crypto.decrypt(encrypted, purpose = "access_token"))

        provider.onGetExisting = { throw IOException("Keystore IO failure") }
        assertNull(crypto.decrypt(encrypted, purpose = "access_token"))
    }

    @Test
    fun `encrypt wraps ProviderException and IOException in TokenCryptoException`() {
        val provider =
            InMemoryKeyProvider(
                onGetOrCreate = { throw ProviderException("OEM Keystore failure") },
            )
        val crypto = TokenCrypto(provider)

        try {
            crypto.encrypt("ghp_token", purpose = "access_token")
            fail("Expected TokenCryptoException")
        } catch (expected: TokenCryptoException) {
            assertTrue(expected.cause is ProviderException)
        }

        provider.onGetOrCreate = { throw IOException("Disk error") }
        try {
            crypto.encrypt("ghp_token", purpose = "access_token")
            fail("Expected TokenCryptoException")
        } catch (expected: TokenCryptoException) {
            assertTrue(expected.cause is IOException)
        }
    }

    @Test
    fun `encrypt resets key and retries once on UnrecoverableKeyException`() {
        var attempts = 0
        val freshKey = InMemoryKeyProvider.generateAesKey()
        val provider =
            InMemoryKeyProvider(
                key = freshKey,
                onGetOrCreate = {
                    attempts++
                    if (attempts == 1) {
                        throw UnrecoverableKeyException("Key invalidated")
                    }
                    freshKey
                },
            )
        val crypto = TokenCrypto(provider)

        val encrypted = crypto.encrypt("ghp_recovered", purpose = "access_token")
        assertEquals(1, provider.deleteCount)
        assertEquals(2, attempts)
        provider.onGetExisting = { freshKey }
        assertEquals("ghp_recovered", crypto.decrypt(encrypted, purpose = "access_token"))
    }
}
