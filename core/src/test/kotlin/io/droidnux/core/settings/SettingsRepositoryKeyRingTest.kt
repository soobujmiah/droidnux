package io.droidnux.core.settings

import io.droidnux.core.ai.AssistantPrompt
import io.droidnux.core.ai.RemoteKeyEntry
import io.droidnux.core.ai.RemoteKeyRingPolicy
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Minimal unrelated settings implementation; ring tests exercise only the interface defaults. */
private open class RepositoryStub : SettingsRepository {
    override val settings: Flow<AppSettings> = emptyFlow()
    override suspend fun updateThemeMode(mode: ThemeMode): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateDynamicColorEnabled(enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateLanguage(language: AppLanguage): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateWorkspaceQuotaMb(quotaMb: Long): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateModelStorageQuotaMb(quotaMb: Long): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateMaxLogEntries(maxEntries: Int): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateTaskNotificationsEnabled(enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun markOnboardingCompleted(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun resetOnboarding(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateTargetFps(fps: Int): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateTerminalKeyLayout(
        rowCount: Int,
        sizeLevel: Int,
        extraKeys: List<String>,
        customKeys: List<io.droidnux.core.terminal.TerminalCustomKey>,
    ): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateNetworkOptIn(enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateRemoteChatConfig(
        providerId: String,
        modelName: String,
        baseUrl: String,
        apiKey: String,
        enabled: Boolean,
    ): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateAiGpuOffloadEnabled(enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateAiChatConfig(
        contextSize: Int,
        maxOutputTokens: Int,
        temperature: Float,
        threads: Int,
        systemPrompt: String,
    ): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun updateAiSampling(topK: Int, topP: Float, repeatPenalty: Float): AppResult<Unit> =
        AppResult.Success(Unit)
    override suspend fun updateAiPromptPolicy(policy: AssistantPrompt.Policy): AppResult<Unit> =
        AppResult.Success(Unit)
}

private class LegacyRingRepository : RepositoryStub()

private class MemoryRingRepository : RepositoryStub() {
    private val rings = mutableMapOf<String, List<RemoteKeyEntry>>()

    override suspend fun remoteKeyRingEntries(providerId: String): List<RemoteKeyEntry> =
        rings[providerId].orEmpty()

    override suspend fun hasRemoteKeyRing(providerId: String): Boolean = rings.containsKey(providerId)

    override suspend fun saveRemoteKeyRingEntries(providerId: String, entries: List<RemoteKeyEntry>) {
        rings[providerId] = entries
    }
}

class SettingsRepositoryKeyRingTest {

    @Test
    fun `legacy defaults are unknown and do not claim a no-op write succeeded`() = runTest {
        val repository = LegacyRingRepository()
        val snapshot = repository.remoteKeyRingSnapshot("provider")
        assertEquals(null, snapshot.initialized)
        assertTrue(snapshot.entries.isEmpty())
        assertTrue(
            repository.saveRemoteKeyRingEntriesChecked(
                "provider",
                listOf(RemoteKeyEntry("sk-key")),
            ) is AppResult.Failure,
        )
        assertTrue(
            repository.replaceRemoteKeyRingEntriesChecked(
                "provider",
                listOf(RemoteKeyEntry("sk-key")),
            ) is AppResult.Failure,
        )
    }

    @Test
    fun `entries-only and malformed data cannot authorize request fallback`() = runTest {
        val entriesOnly = object : RepositoryStub() {
            override suspend fun remoteKeyRingEntries(providerId: String): List<RemoteKeyEntry> =
                listOf(RemoteKeyEntry("sk-key"))
        }
        val snapshot = entriesOnly.remoteKeyRingSnapshot("provider")
        assertEquals(null, snapshot.initialized)
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = snapshot.entries,
                nowEpochMs = 1_000L,
                legacyKey = "sk-legacy",
                ringInitialized = snapshot.initialized,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ).isEmpty(),
        )

        val malformed = object : RepositoryStub() {
            override suspend fun remoteKeyRingEntries(providerId: String): List<RemoteKeyEntry> =
                listOf(RemoteKeyEntry(" sk-key "))
            override suspend fun hasRemoteKeyRing(providerId: String): Boolean = true
        }
        val malformedSnapshot = malformed.remoteKeyRingSnapshot("provider")
        assertTrue(malformedSnapshot.corrupt)
        assertEquals(null, malformedSnapshot.initialized)
        assertTrue(malformedSnapshot.entries.isEmpty())
    }

    @Test
    fun `unknown inconsistent and corrupt snapshots require explicit recovery`() {
        val validEntry = RemoteKeyEntry("sk-key")
        val mutableSnapshots = listOf(
            RemoteKeyRingSnapshot(emptyList(), initialized = false),
            RemoteKeyRingSnapshot(emptyList(), initialized = true),
            RemoteKeyRingSnapshot(listOf(validEntry), initialized = true),
        )
        assertTrue(mutableSnapshots.none { it.requiresExplicitRecovery })

        val recoverySnapshots = listOf(
            RemoteKeyRingSnapshot(emptyList(), initialized = null),
            RemoteKeyRingSnapshot(listOf(validEntry), initialized = null),
            RemoteKeyRingSnapshot(listOf(validEntry), initialized = false),
            RemoteKeyRingSnapshot(listOf(RemoteKeyEntry(" sk-key ")), initialized = true),
            RemoteKeyRingSnapshot(emptyList(), initialized = null, corrupt = true),
            RemoteKeyRingSnapshot(emptyList(), initialized = null, legacyPlaintext = true),
            RemoteKeyRingSnapshot(emptyList(), initialized = true, legacyPlaintext = true),
        )
        assertTrue(recoverySnapshots.all { it.requiresExplicitRecovery })
    }

    @Test
    fun `plaintext legacy snapshot cannot verify a checked write`() = runTest {
        val repository = object : RepositoryStub() {
            override suspend fun saveRemoteKeyRingEntries(providerId: String, entries: List<RemoteKeyEntry>) = Unit
            override suspend fun remoteKeyRingSnapshot(providerId: String) =
                RemoteKeyRingSnapshot(
                    listOf(RemoteKeyEntry("sk-key")),
                    initialized = true,
                    legacyPlaintext = true,
                )
        }
        assertTrue(
            repository.saveRemoteKeyRingEntriesChecked(
                "provider",
                listOf(RemoteKeyEntry("sk-key")),
            ) is AppResult.Failure,
        )
    }

    @Test
    fun `checked compatibility save requires a verified initialized ring`() = runTest {
        val repository = MemoryRingRepository()
        val entries = listOf(RemoteKeyEntry("sk-key"))
        assertTrue(repository.saveRemoteKeyRingEntriesChecked("provider", entries) is AppResult.Success)
        assertEquals(true, repository.remoteKeyRingSnapshot("provider").initialized)
        assertTrue(repository.saveRemoteKeyRingEntriesChecked("provider", emptyList()) is AppResult.Success)
        assertEquals(true, repository.remoteKeyRingSnapshot("provider").initialized)
        assertTrue(repository.remoteKeyRingSnapshot("provider").entries.isEmpty())
    }
}
