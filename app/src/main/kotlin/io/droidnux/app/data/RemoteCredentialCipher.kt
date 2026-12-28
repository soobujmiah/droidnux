package io.droidnux.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A persistence failure which must never include the credential or its encrypted payload. */
class RemoteCredentialStorageException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Encryption boundary for remote credentials. Implementations must return a self-describing
 * envelope from [encrypt] and must reject, rather than silently accept, unrecognised input in
 * [decrypt]. The repository uses [isEncrypted] only to distinguish a legacy plaintext value from
 * an envelope; it never treats a plaintext value as a valid encrypted ring.
 */
interface RemoteCredentialCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(envelope: String): String
    fun isEncrypted(value: String): Boolean
}

/**
 * Android Keystore AES/GCM envelope used for legacy and per-provider remote API keys.
 *
 * The key never enters DataStore, logs, exports, or backups. Each encryption uses a fresh IV and
 * GCM authentication. The stored representation is `droidnux:v1:` + Base64(IV || ciphertext+tag).
 * Decryption is deliberately all-or-nothing: malformed, tampered, wrong-key, and unavailable-key
 * states throw [RemoteCredentialStorageException], and callers must fail closed. First-use key
 * creation is synchronized, and an existing non-secret alias is refused rather than replaced.
 */
class AndroidKeystoreRemoteCredentialCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : RemoteCredentialCipher {

    companion object {
        const val DEFAULT_KEY_ALIAS: String = "droidnux.remote_credentials.v1"
        const val ENVELOPE_PREFIX: String = "droidnux:v1:"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val TAG_BYTES = TAG_BITS / 8
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        /** Prevents concurrent first-use key generation from replacing a just-created alias. */
        private val keystoreLock = Any()
    }

    override fun isEncrypted(value: String): Boolean = value.startsWith(ENVELOPE_PREFIX)

    override fun encrypt(plaintext: String): String {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val iv = cipher.iv ?: throw RemoteCredentialStorageException(
                "Android Keystore did not provide an encryption IV",
            )
            if (iv.size != IV_BYTES) {
                throw RemoteCredentialStorageException("Android Keystore returned an invalid IV size")
            }
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            ENVELOPE_PREFIX + Base64.getEncoder().encodeToString(iv + ciphertext)
        } catch (e: RemoteCredentialStorageException) {
            throw e
        } catch (e: Exception) {
            throw RemoteCredentialStorageException("Could not encrypt remote credential", e)
        }
    }

    override fun decrypt(envelope: String): String {
        if (!isEncrypted(envelope)) {
            throw RemoteCredentialStorageException("Remote credential is not a recognized envelope")
        }
        return try {
            val bytes = Base64.getDecoder().decode(envelope.removePrefix(ENVELOPE_PREFIX))
            if (bytes.size < IV_BYTES + TAG_BYTES) {
                throw RemoteCredentialStorageException("Remote credential envelope is truncated")
            }
            val iv = bytes.copyOfRange(0, IV_BYTES)
            val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                GCMParameterSpec(TAG_BITS, iv),
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: RemoteCredentialStorageException) {
            throw e
        } catch (e: Exception) {
            // Do not include the envelope, plaintext, or provider response in this error.
            throw RemoteCredentialStorageException("Could not decrypt remote credential", e)
        }
    }

    private fun secretKey(): SecretKey = synchronized(keystoreLock) {
        try {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null, null) }
            when (val existing = store.getKey(keyAlias, null)) {
                null -> generateKey()
                is SecretKey -> existing
                else -> throw RemoteCredentialStorageException(
                    "Keystore alias does not contain a secret key",
                )
            }
        } catch (e: RemoteCredentialStorageException) {
            throw e
        } catch (e: Exception) {
            throw RemoteCredentialStorageException("Android Keystore credential key is unavailable", e)
        }
    }

    private fun generateKey(): SecretKey {
        return try {
            val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build()
            generator.init(spec)
            generator.generateKey()
        } catch (e: Exception) {
            throw RemoteCredentialStorageException("Could not create Android Keystore credential key", e)
        }
    }
}
