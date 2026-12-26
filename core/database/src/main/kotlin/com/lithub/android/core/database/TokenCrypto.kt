package com.lithub.android.core.database

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

class TokenCryptoException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

sealed interface TokenDecryptResult {
    data class Success(
        val plaintext: String,
    ) : TokenDecryptResult

    data object PermanentFailure : TokenDecryptResult

    data class TransientFailure(
        val cause: Throwable,
    ) : TokenDecryptResult
}

internal interface TokenKeyProvider {
    fun getExistingKey(): SecretKey?

    fun getOrCreateKey(): SecretKey

    fun deleteKey()
}

private class AndroidKeyStoreKeyProvider : TokenKeyProvider {
    private val keyLock = Any()

    @Volatile
    private var cachedKey: SecretKey? = null

    override fun getExistingKey(): SecretKey? {
        cachedKey?.let { return it }
        return synchronized(keyLock) {
            cachedKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            entry?.secretKey?.also { cachedKey = it }
        }
    }

    override fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }
        return synchronized(keyLock) {
            cachedKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) {
                cachedKey = existing
                return existing
            }
            val keyGenerator =
                KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE,
                )
            val spec =
                KeyGenParameterSpec
                    .Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(AES_KEY_SIZE_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey().also { cachedKey = it }
        }
    }

    override fun deleteKey() {
        synchronized(keyLock) {
            cachedKey = null
            runCatching {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                if (keyStore.containsAlias(KEY_ALIAS)) {
                    keyStore.deleteEntry(KEY_ALIAS)
                }
            }.getOrElse { }
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "lithub_oauth_token_key"
        const val AES_KEY_SIZE_BITS = 256
    }
}

@Singleton
class TokenCrypto internal constructor(
    private val keyProvider: TokenKeyProvider,
) {
    @Inject
    constructor() : this(AndroidKeyStoreKeyProvider())

    fun encrypt(
        plaintext: String,
        purpose: String? = null,
    ): String =
        try {
            encryptInternal(plaintext, purpose)
        } catch (_: KeyPermanentlyInvalidatedException) {
            retryEncryptAfterKeyReset(plaintext, purpose)
        } catch (_: UnrecoverableKeyException) {
            retryEncryptAfterKeyReset(plaintext, purpose)
        } catch (error: ProviderException) {
            throw TokenCryptoException("Keystore provider error during encryption", error)
        } catch (error: IOException) {
            throw TokenCryptoException("Keystore I/O error during encryption", error)
        } catch (error: GeneralSecurityException) {
            throw TokenCryptoException("Security error during encryption", error)
        }

    private fun retryEncryptAfterKeyReset(
        plaintext: String,
        purpose: String?,
    ): String {
        deleteKey()
        return try {
            encryptInternal(plaintext, purpose)
        } catch (error: ProviderException) {
            throw TokenCryptoException("Keystore provider error after key reset", error)
        } catch (error: IOException) {
            throw TokenCryptoException("Keystore I/O error after key reset", error)
        } catch (error: GeneralSecurityException) {
            throw TokenCryptoException("Security error after key reset", error)
        }
    }

    fun decrypt(
        encoded: String,
        purpose: String? = null,
    ): String? = (decryptResult(encoded, purpose) as? TokenDecryptResult.Success)?.plaintext

    fun decryptResult(
        encoded: String,
        purpose: String? = null,
    ): TokenDecryptResult {
        if (encoded.isBlank()) return TokenDecryptResult.PermanentFailure
        return try {
            val combined = Base64.getDecoder().decode(encoded)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return TokenDecryptResult.PermanentFailure

            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)

            val secretKey = keyProvider.getExistingKey() ?: return TokenDecryptResult.PermanentFailure
            val plaintext =
                if (!purpose.isNullOrEmpty()) {
                    try {
                        decryptWithOptionalAad(secretKey, iv, ciphertext, purpose)
                    } catch (_: AEADBadTagException) {
                        // Graceful fallback for pre-AAD ciphertexts stored before upgrade
                        decryptWithOptionalAad(secretKey, iv, ciphertext, purpose = null)
                    }
                } else {
                    decryptWithOptionalAad(secretKey, iv, ciphertext, purpose = null)
                }
            TokenDecryptResult.Success(plaintext)
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteKey()
            TokenDecryptResult.PermanentFailure
        } catch (_: UnrecoverableKeyException) {
            deleteKey()
            TokenDecryptResult.PermanentFailure
        } catch (_: AEADBadTagException) {
            TokenDecryptResult.PermanentFailure
        } catch (_: IllegalArgumentException) {
            TokenDecryptResult.PermanentFailure
        } catch (error: ProviderException) {
            TokenDecryptResult.TransientFailure(error)
        } catch (error: IOException) {
            TokenDecryptResult.TransientFailure(error)
        } catch (error: GeneralSecurityException) {
            TokenDecryptResult.TransientFailure(error)
        }
    }

    fun deleteKey() {
        keyProvider.deleteKey()
    }

    private fun encryptInternal(
        plaintext: String,
        purpose: String?,
    ): String {
        val secretKey = keyProvider.getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        if (!purpose.isNullOrEmpty()) {
            cipher.updateAAD(purpose.toByteArray(Charsets.UTF_8))
        }
        val iv = cipher.iv
        require(iv.size == GCM_IV_LENGTH_BYTES) {
            "Unexpected GCM IV length: ${iv.size}"
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    private fun decryptWithOptionalAad(
        secretKey: SecretKey,
        iv: ByteArray,
        ciphertext: ByteArray,
        purpose: String?,
    ): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        if (!purpose.isNullOrEmpty()) {
            cipher.updateAAD(purpose.toByteArray(Charsets.UTF_8))
        }
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
