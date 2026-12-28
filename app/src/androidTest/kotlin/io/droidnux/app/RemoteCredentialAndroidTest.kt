package io.droidnux.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.droidnux.app.data.AndroidKeystoreRemoteCredentialCipher
import io.droidnux.app.data.DataStoreSettingsRepository
import io.droidnux.app.data.RemoteCredentialStorageException
import io.droidnux.core.ai.RemoteKeyEntry
import io.droidnux.core.model.AppResult
import java.net.URLEncoder
import java.security.KeyStore
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real Android Keystore/DataStore coverage for M1-SEC-06.
 *
 * These tests deliberately use the production cipher, not FakeRemoteCredentialCipher. They must
 * run on an emulator or physical device; Robolectric/host-stub results are not a substitute.
 * Synthetic credentials are used, and any pre-existing settings touched by the legacy-config test
 * are restored in finally.
 */
@RunWith(AndroidJUnit4::class)
class RemoteCredentialAndroidTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun newAlias(label: String): String =
        "droidnux.test.${label}.${UUID.randomUUID()}"

    /** Short safe IDs keep the raw preference name identical to the repository's storage key. */
    private fun newProvider(label: String): String =
        label + UUID.randomUUID().toString().replace("-", "").take(8)

    private fun repository(alias: String): DataStoreSettingsRepository =
        DataStoreSettingsRepository(
            context,
            credentialCipher = AndroidKeystoreRemoteCredentialCipher(alias),
        )

    @Suppress("UNCHECKED_CAST")
    private fun store(repo: DataStoreSettingsRepository): DataStore<Preferences> {
        val field = DataStoreSettingsRepository::class.java.getDeclaredField("dataStore")
        field.isAccessible = true
        return field.get(repo) as DataStore<Preferences>
    }

    private suspend fun raw(
        repo: DataStoreSettingsRepository,
        key: Preferences.Key<String>,
    ): String? = store(repo).data.first()[key]

    private fun deleteAlias(alias: String) {
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null, null) }.deleteEntry(alias)
        }
    }

    /** Flip one authentication-tag bit without changing the envelope shape. */
    private fun tamper(envelope: String): String {
        val bytes = Base64.getDecoder().decode(
            envelope.removePrefix(AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX),
        )
        check(bytes.isNotEmpty())
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        return AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX +
            Base64.getEncoder().encodeToString(bytes)
    }

    @Test
    fun realKeystoreEnvelope_roundTripsAndRejectsTampering() {
        val alias = newAlias("envelope")
        val wrongAlias = newAlias("wrong-key")
        try {
            val cipher = AndroidKeystoreRemoteCredentialCipher(alias)
            val plaintext = "sk-device-${UUID.randomUUID()}"
            val first = cipher.encrypt(plaintext)
            val second = cipher.encrypt(plaintext)

            assertTrue(first.startsWith(AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX))
            assertFalse(first.contains(plaintext))
            assertNotEquals(first, second)
            assertEquals(plaintext, cipher.decrypt(first))
            assertEquals(plaintext, cipher.decrypt(second))

            val wrongKey = AndroidKeystoreRemoteCredentialCipher(wrongAlias)
            assertThrows(RemoteCredentialStorageException::class.java) {
                wrongKey.decrypt(first)
            }
            assertThrows(RemoteCredentialStorageException::class.java) {
                cipher.decrypt(tamper(first))
            }
        } finally {
            deleteAlias(alias)
            deleteAlias(wrongAlias)
        }
    }

    @Test
    fun realDataStoreRing_requiresExplicitRecoveryAndFailsClosedOnTampering() = runBlocking {
        val alias = newAlias("ring")
        val provider = newProvider("ring")
        val repo = repository(alias)
        val store = store(repo)
        val ringKey = stringPreferencesKey("remote_keys_$provider")
        val legacyKey = "sk-legacy-${UUID.randomUUID()}"
        val recoveredKey = "sk-recovered-${UUID.randomUUID()}"
        val replacementKey = "sk-replacement-${UUID.randomUUID()}"
        try {
            val plaintext = URLEncoder.encode(legacyKey, "UTF-8") + "|0"
            store.edit { it[ringKey] = plaintext }

            val before = repo.remoteKeyRingSnapshot(provider)
            assertNull(before.initialized)
            assertTrue(before.legacyPlaintext)
            assertTrue(before.requiresExplicitRecovery)
            assertTrue(before.entries.isEmpty())

            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(recoveredKey)),
                ) is AppResult.Failure,
            )
            assertEquals(plaintext, raw(repo, ringKey))
            assertTrue(
                repo.replaceRemoteKeyRingEntriesChecked(provider, emptyList()) is AppResult.Failure,
            )
            assertEquals(plaintext, raw(repo, ringKey))

            assertTrue(
                repo.replaceRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(recoveredKey, cooldownUntilEpochMs = 1234L)),
                ) is AppResult.Success,
            )
            val encrypted = requireNotNull(raw(repo, ringKey))
            assertTrue(encrypted.startsWith(AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX))
            assertFalse(encrypted.contains(recoveredKey))
            assertEquals(recoveredKey, repo.remoteKeyRingEntries(provider).single().key)
            assertEquals(1234L, repo.remoteKeyRingEntries(provider).single().cooldownUntilEpochMs)

            val tampered = tamper(encrypted)
            store.edit { it[ringKey] = tampered }
            val corrupt = repo.remoteKeyRingSnapshot(provider)
            assertNull(corrupt.initialized)
            assertTrue(corrupt.corrupt)
            assertTrue(corrupt.requiresExplicitRecovery)
            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(replacementKey)),
                ) is AppResult.Failure,
            )
            assertEquals(tampered, raw(repo, ringKey))

            assertTrue(
                repo.replaceRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(replacementKey)),
                ) is AppResult.Success,
            )
            assertEquals(replacementKey, repo.remoteKeyRingEntries(provider).single().key)
            assertFalse(requireNotNull(raw(repo, ringKey)).contains(replacementKey))
        } finally {
            try {
                store.edit { it.remove(ringKey) }
            } finally {
                deleteAlias(alias)
            }
        }
    }

    @Test
    fun realDataStoreLegacyCredential_blankSavePreservesUntilExplicitReplacement() = runBlocking {
        val alias = newAlias("legacy")
        val provider = newProvider("legacy")
        val repo = repository(alias)
        val store = store(repo)
        val legacyKey = stringPreferencesKey("remote_api_key")
        val providerKey = stringPreferencesKey("remote_provider_id")
        val modelKey = stringPreferencesKey("remote_model_name")
        val baseUrlKey = stringPreferencesKey("remote_base_url")
        val enabledKey = booleanPreferencesKey("remote_chat_enabled")
        val ringKey = stringPreferencesKey("remote_keys_$provider")
        val stringKeys = listOf(legacyKey, providerKey, modelKey, baseUrlKey, ringKey)
        val originalStrings = stringKeys.associateWith { key -> store.data.first()[key] }
        val originalEnabled = store.data.first()[enabledKey]
        val legacySecret = "sk-legacy-recovery-${UUID.randomUUID()}"
        val replacementSecret = "sk-replacement-${UUID.randomUUID()}"
        try {
            store.edit {
                it[legacyKey] = legacySecret
                it[providerKey] = "before"
            }

            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = provider,
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "",
                    enabled = true,
                ) is AppResult.Failure,
            )
            assertEquals(legacySecret, raw(repo, legacyKey))
            assertEquals("before", raw(repo, providerKey))

            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = provider,
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = replacementSecret,
                    enabled = true,
                ) is AppResult.Success,
            )
            val encrypted = requireNotNull(raw(repo, legacyKey))
            assertTrue(encrypted.startsWith(AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX))
            assertFalse(encrypted.contains(replacementSecret))
            assertEquals(replacementSecret, repo.settings.first().remoteApiKey)

            // An explicitly initialized encrypted empty ring makes an intentional clear safe.
            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked(provider, emptyList()) is AppResult.Success,
            )
            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = provider,
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "",
                    enabled = true,
                ) is AppResult.Success,
            )
            assertTrue(
                requireNotNull(raw(repo, legacyKey))
                    .startsWith(AndroidKeystoreRemoteCredentialCipher.ENVELOPE_PREFIX),
            )
            assertEquals("", repo.settings.first().remoteApiKey)
        } finally {
            try {
                store.edit { preferences ->
                    originalStrings.forEach { (key, value) ->
                        if (value == null) preferences.remove(key) else preferences[key] = value
                    }
                    if (originalEnabled == null) {
                        preferences.remove(enabledKey)
                    } else {
                        preferences[enabledKey] = originalEnabled
                    }
                }
            } finally {
                deleteAlias(alias)
            }
        }
    }
}
