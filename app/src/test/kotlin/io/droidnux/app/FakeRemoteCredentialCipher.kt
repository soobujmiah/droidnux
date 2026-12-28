package io.droidnux.app

import io.droidnux.app.data.RemoteCredentialCipher
import io.droidnux.app.data.RemoteCredentialStorageException
import java.util.Base64

/** Test-only reversible envelope; never used by production or presented as cryptography. */
internal class FakeRemoteCredentialCipher(
    private val failEncryption: Boolean = false,
    private val failDecryption: Boolean = false,
) : RemoteCredentialCipher {

    companion object {
        const val PREFIX: String = "fake:v1:"
    }

    override fun isEncrypted(value: String): Boolean = value.startsWith(PREFIX)

    override fun encrypt(plaintext: String): String {
        if (failEncryption) throw RemoteCredentialStorageException("injected encryption failure")
        return PREFIX + Base64.getEncoder().encodeToString(plaintext.toByteArray(Charsets.UTF_8))
    }

    override fun decrypt(envelope: String): String {
        if (failDecryption) throw RemoteCredentialStorageException("injected decryption failure")
        if (!isEncrypted(envelope)) throw RemoteCredentialStorageException("not an envelope")
        return try {
            String(
                Base64.getDecoder().decode(envelope.removePrefix(PREFIX)),
                Charsets.UTF_8,
            )
        } catch (e: IllegalArgumentException) {
            throw RemoteCredentialStorageException("invalid fake envelope", e)
        }
    }
}
