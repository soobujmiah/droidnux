package io.droidnux.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import io.droidnux.app.data.DataStoreSettingsRepository
import io.droidnux.core.ai.RemoteKeyEntry
import io.droidnux.core.model.AppResult
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = DroidNuxApplication::class)
class RemoteCredentialStorageTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun repository(cipher: FakeRemoteCredentialCipher): DataStoreSettingsRepository =
        DataStoreSettingsRepository(context, credentialCipher = cipher)

    /** Short safe IDs keep the raw preference name identical to the repository's storage key. */
    private fun providerId(prefix: String): String =
        prefix + UUID.randomUUID().toString().replace("-", "").take(8)

    private fun store(repo: DataStoreSettingsRepository): DataStore<Preferences> {
        val field = DataStoreSettingsRepository::class.java.getDeclaredField("dataStore")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(repo) as DataStore<Preferences>
    }

    private suspend fun raw(repo: DataStoreSettingsRepository, key: Preferences.Key<String>): String? =
        store(repo).data.first()[key]

    private suspend fun clear(repo: DataStoreSettingsRepository, vararg keys: Preferences.Key<*>) {
        store(repo).edit { preferences ->
            keys.forEach { preferences.remove(it) }
        }
    }

    @Test
    fun encryptedWritesRoundTripWithoutPlaintextAtRest() = runTest {
        val repo = repository(FakeRemoteCredentialCipher())
        val provider = providerId("encrypted")
        val key = "sk-test-${UUID.randomUUID()}"
        val ringKey = stringPreferencesKey("remote_keys_$provider")
        val legacyKey = stringPreferencesKey("remote_api_key")
        try {
            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(key, cooldownUntilEpochMs = 1234L)),
                ) is AppResult.Success,
            )
            val rawRing = requireNotNull(raw(repo, ringKey))
            assertTrue(rawRing.startsWith(FakeRemoteCredentialCipher.PREFIX))
            assertFalse(rawRing.contains(key))
            assertEquals(key, repo.remoteKeyRingSnapshot(provider).entries.single().key)
            assertEquals(1234L, repo.remoteKeyRingSnapshot(provider).entries.single().cooldownUntilEpochMs)

            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = provider,
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = key,
                    enabled = true,
                ) is AppResult.Success,
            )
            val rawLegacy = requireNotNull(raw(repo, legacyKey))
            assertTrue(rawLegacy.startsWith(FakeRemoteCredentialCipher.PREFIX))
            assertFalse(rawLegacy.contains(key))
            assertEquals(key, repo.settings.first().remoteApiKey)
        } finally {
            clear(
                repo,
                ringKey,
                legacyKey,
                stringPreferencesKey("remote_provider_id"),
                stringPreferencesKey("remote_model_name"),
                stringPreferencesKey("remote_base_url"),
                booleanPreferencesKey("remote_chat_enabled"),
            )
        }
    }

    @Test
    fun plaintextRingRequiresExplicitReplacement() = runTest {
        val repo = repository(FakeRemoteCredentialCipher())
        val provider = providerId("legacy")
        val legacyKey = "sk-legacy-${UUID.randomUUID()}"
        val recoveredKey = "sk-recovered-${UUID.randomUUID()}"
        val ringKey = stringPreferencesKey("remote_keys_$provider")
        val plaintext = URLEncoder.encode(legacyKey, "UTF-8") + "|0"
        try {
            store(repo).edit { it[ringKey] = plaintext }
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
            assertEquals(before, repo.remoteKeyRingSnapshot(provider))

            assertTrue(
                repo.replaceRemoteKeyRingEntriesChecked(provider, emptyList()) is AppResult.Failure,
            )
            assertEquals(plaintext, raw(repo, ringKey))
            assertEquals(before, repo.remoteKeyRingSnapshot(provider))

            assertTrue(
                repo.replaceRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry(recoveredKey)),
                ) is AppResult.Success,
            )
            val migrated = repo.remoteKeyRingSnapshot(provider)
            assertEquals(true, migrated.initialized)
            assertFalse(migrated.legacyPlaintext)
            assertEquals(recoveredKey, migrated.entries.single().key)
            assertTrue(requireNotNull(raw(repo, ringKey)).startsWith(FakeRemoteCredentialCipher.PREFIX))
        } finally {
            clear(repo, ringKey)
        }
    }

    @Test
    fun blankSavePreservesLegacyCredentialUntilExplicitReplacement() = runTest {
        val repo = repository(FakeRemoteCredentialCipher())
        val legacyKey = stringPreferencesKey("remote_api_key")
        val providerKey = stringPreferencesKey("remote_provider_id")
        val ringKey = stringPreferencesKey("remote_keys_openai")
        val legacySecret = "sk-legacy-recovery"
        try {
            store(repo).edit {
                it[legacyKey] = legacySecret
                it[providerKey] = "before"
            }
            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = "openai",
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
                    providerId = "openai",
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "sk-replacement",
                    enabled = true,
                ) is AppResult.Success,
            )
            val encrypted = requireNotNull(raw(repo, legacyKey))
            assertTrue(encrypted.startsWith(FakeRemoteCredentialCipher.PREFIX))
            assertFalse(encrypted.contains("sk-replacement"))

            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = "openai",
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "",
                    enabled = true,
                ) is AppResult.Failure,
            )
            assertTrue(requireNotNull(raw(repo, legacyKey)).startsWith(FakeRemoteCredentialCipher.PREFIX))

            // A valid encrypted empty ring marker makes an intentional clear safe; an unknown
            // ring alone must not authorize destruction of the last recovery credential.
            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked("openai", emptyList()) is AppResult.Success,
            )
            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = "openai",
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "",
                    enabled = true,
                ) is AppResult.Success,
            )
            assertTrue(requireNotNull(raw(repo, legacyKey)).startsWith(FakeRemoteCredentialCipher.PREFIX))
        } finally {
            clear(
                repo,
                legacyKey,
                providerKey,
                ringKey,
                stringPreferencesKey("remote_model_name"),
                stringPreferencesKey("remote_base_url"),
                booleanPreferencesKey("remote_chat_enabled"),
            )
        }
    }

    @Test
    fun cipherFailureDoesNotPartiallyWriteSettings() = runTest {
        val repo = repository(FakeRemoteCredentialCipher(failEncryption = true))
        val provider = providerId("failure")
        val ringKey = stringPreferencesKey("remote_keys_$provider")
        val providerKey = stringPreferencesKey("remote_provider_id")
        val legacyKey = stringPreferencesKey("remote_api_key")
        try {
            store(repo).edit { it[providerKey] = "before" }
            assertTrue(
                repo.saveRemoteKeyRingEntriesChecked(
                    provider,
                    listOf(RemoteKeyEntry("sk-not-saved")),
                ) is AppResult.Failure,
            )
            assertNull(raw(repo, ringKey))
            assertTrue(
                repo.updateRemoteChatConfig(
                    providerId = provider,
                    modelName = "model",
                    baseUrl = "https://example.com",
                    apiKey = "sk-not-saved",
                    enabled = true,
                ) is AppResult.Failure,
            )
            assertEquals("before", raw(repo, providerKey))
            assertNull(raw(repo, legacyKey))
        } finally {
            clear(repo, ringKey, providerKey, legacyKey)
        }
    }
}
