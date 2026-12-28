package io.droidnux.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import io.droidnux.app.data.DataStoreSettingsRepository
import io.droidnux.app.data.SafDocumentAdapter
import io.droidnux.app.platform.AndroidBuildInfoProvider
import io.droidnux.app.platform.AndroidDeviceInfoProvider
import io.droidnux.app.platform.WorkManagerTaskScheduler
import io.droidnux.app.platform.WorkspaceIntegrityWorker
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.CapabilityStatus
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ThemeMode
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = DroidNuxApplication::class)
class DroidNuxPlatformTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun buildInfoProvider_exposesValidVersionAndToolchainMetadata() {
        val info = AndroidBuildInfoProvider().getBuildInfo()
        assertTrue(info.applicationId.startsWith("io.droidnux.app"))
        assertTrue(info.versionCode >= 1)
        assertTrue(info.versionName.isNotBlank())
        assertEquals(29, info.minSdk)
        assertEquals(36, info.targetSdk)
        assertEquals("37.2", info.compileSdk)
    }

    @Test
    fun deviceInfoProvider_capturesCoarseProfile() {
        val profile = AndroidDeviceInfoProvider(context).captureProfile()
        assertTrue(profile.androidApi > 0)
        assertTrue(profile.manufacturer.isNotBlank())
        assertTrue(profile.model.isNotBlank())
        assertTrue(profile.primaryAbi.isNotBlank())
    }

    @Test
    fun capabilityProbes_keepDomainsSeparatedAndAccessibilityExcluded() = runTest {
        val app = context as DroidNuxApplication
        val androidCaps = app.container.capabilityBroker.inspectByDomain(CapabilityDomain.ANDROID_NATIVE)
        val wsCaps = app.container.capabilityBroker.inspectByDomain(CapabilityDomain.WORKSTATION)

        assertTrue(androidCaps.any { it.id == CapabilityIds.ANDROID_APP_WORKSPACE })
        assertTrue(androidCaps.none { it.detail.contains("in M1") || it.limitations.contains("in M1") })
        val acc = androidCaps.first { it.id == CapabilityIds.ANDROID_ACCESSIBILITY_EXCLUDED }
        assertEquals(CapabilityStatus.UNAVAILABLE, acc.status)
        val shizuku = androidCaps.first { it.id == CapabilityIds.ANDROID_SHIZUKU_OPTIONAL }
        assertEquals(CapabilityStatus.NOT_CONFIGURED, shizuku.status)

        assertTrue(wsCaps.isNotEmpty())
        val ptyCap = wsCaps.first { it.id == CapabilityIds.WORKSTATION_TERMINAL_PTY }
        assertTrue(ptyCap.status == CapabilityStatus.AVAILABLE || ptyCap.status == CapabilityStatus.UNAVAILABLE)
        val linuxCap = wsCaps.first { it.id == CapabilityIds.WORKSTATION_LINUX_USERSPACE }
        assertEquals(CapabilityStatus.NOT_CONFIGURED, linuxCap.status)
        val brokerCap = wsCaps.first { it.id == CapabilityIds.WORKSTATION_COMPUTE_BROKER }
        assertEquals(CapabilityStatus.AVAILABLE, brokerCap.status)
        val aiCap = wsCaps.first { it.id == CapabilityIds.WORKSTATION_LOCAL_AI }
        assertEquals(CapabilityStatus.AVAILABLE, aiCap.status)
        val remainingFuture = wsCaps.filter {
            it.id != CapabilityIds.WORKSTATION_TERMINAL_PTY &&
                it.id != CapabilityIds.WORKSTATION_LINUX_USERSPACE &&
                it.id != CapabilityIds.WORKSTATION_COMPUTE_BROKER &&
                it.id != CapabilityIds.WORKSTATION_LOCAL_AI
        }
        assertTrue(remainingFuture.isNotEmpty())
        assertTrue(remainingFuture.all { it.status == CapabilityStatus.NOT_IMPLEMENTED })
    }

    @Test
    fun executionEngines_exposeHonestL0AndL1SpikeDescriptors() {
        val app = context as DroidNuxApplication
        val engines = app.container.executionEngines.associateBy { it.descriptor.id }
        assertTrue(engines.containsKey(io.droidnux.core.execution.ProcessSpec.DEFAULT_L0_ENGINE_ID))
        assertTrue(engines.containsKey(io.droidnux.app.platform.execution.SpikeEngineDescriptors.ZPROOT_ID))
        assertTrue(engines.containsKey(io.droidnux.app.platform.execution.SpikeEngineDescriptors.PROOT_ID))
        assertEquals("MIT", engines.getValue(io.droidnux.app.platform.execution.SpikeEngineDescriptors.ZPROOT_ID).descriptor.license)
        assertEquals("GPL-2.0", engines.getValue(io.droidnux.app.platform.execution.SpikeEngineDescriptors.PROOT_ID).descriptor.license)
    }

    private fun includedBackupPaths(resourceId: Int): List<String> {
        val parser = context.resources.getXml(resourceId)
        val paths = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "include") {
                paths += "${parser.getAttributeValue(null, "domain")}/${parser.getAttributeValue(null, "path")}"
            }
        }
        parser.close()
        return paths
    }

    @Test
    fun backupRules_excludeDataStoreCredentialsAndChatSessions() {
        val legacy = includedBackupPaths(R.xml.backup_rules)
        val extraction = includedBackupPaths(R.xml.data_extraction_rules)
        assertTrue(legacy.any { it.endsWith("workspace/metadata/") })
        assertEquals(2, extraction.count { it.endsWith("workspace/metadata/") })
        assertTrue((legacy + extraction).none { it.contains("datastore", ignoreCase = true) })
    }

    @Test
    fun safDocumentAdapter_sanitizesTraversalFilenames() {
        val app = context as DroidNuxApplication
        val adapter = SafDocumentAdapter(context, app.container.workspaceRepository)
        val cleaned = adapter.sanitizeFileName("../../etc/evil name?.txt")
        assertFalse(cleaned.contains(".."))
        assertFalse(cleaned.contains("/"))
        assertFalse(cleaned.contains("\\"))
        assertTrue(cleaned.endsWith(".txt"))
        assertEquals("imported_file", adapter.sanitizeFileName("   ///   "))
    }

    @Test
    fun dataStoreSettings_persistsChangesAndRejectsOutOfRangeQuota() = runTest {
        val repo = DataStoreSettingsRepository(context)
        assertTrue(repo.updateThemeMode(ThemeMode.DARK) is AppResult.Success)
        assertTrue(repo.updateLanguage(AppLanguage.BANGLA) is AppResult.Success)
        assertTrue(repo.updateWorkspaceQuotaMb(1024L) is AppResult.Success)
        assertTrue(repo.updateWorkspaceQuotaMb(10L) is AppResult.Failure)

        val current = repo.settings.first()
        assertEquals(ThemeMode.DARK, current.themeMode)
        assertEquals(AppLanguage.BANGLA, current.language)
        assertEquals(1024L, current.workspaceQuotaMb)

        assertTrue(repo.updateWorkspaceQuotaMb(0L) is AppResult.Success)
        assertEquals(0L, repo.settings.first().workspaceQuotaMb)
        assertTrue(repo.updateWorkspaceQuotaMb(16_384L) is AppResult.Success)
        assertEquals(16_384L, repo.settings.first().workspaceQuotaMb)
    }

    @Test
    fun dataStoreRemoteKeyRing_emptyMarkerSurvivesLastRemoval() = runTest {
        val repo = DataStoreSettingsRepository(context, credentialCipher = FakeRemoteCredentialCipher())
        val provider = "ring-marker-test-${UUID.randomUUID()}"
        // A missing pre-marker value is unknown after upgrade, not proof that migration is safe.
        assertEquals(null, repo.remoteKeyRingSnapshot(provider).initialized)
        repo.saveRemoteKeyRingEntries(
            provider,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("test-key")),
        )
        assertTrue(repo.hasRemoteKeyRing(provider))
        assertEquals(true, repo.remoteKeyRingSnapshot(provider).initialized)
        repo.saveRemoteKeyRingEntries(provider, emptyList())
        assertTrue(repo.hasRemoteKeyRing(provider))
        assertEquals(true, repo.remoteKeyRingSnapshot(provider).initialized)
        assertTrue(repo.remoteKeyRingEntries(provider).isEmpty())
    }

    @Test
    fun dataStoreRemoteKeyRing_rejectsInvalidWritesAndDoesNotAliasProviderIds() = runTest {
        val repo = DataStoreSettingsRepository(context, credentialCipher = FakeRemoteCredentialCipher())
        val first = "ring-test-${UUID.randomUUID()}/a"
        val second = "$first "
        repo.saveRemoteKeyRingEntries(
            first,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("first-key")),
        )
        repo.saveRemoteKeyRingEntries(
            second,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("second-key")),
        )
        assertEquals("first-key", repo.remoteKeyRingSnapshot(first).entries.single().key)
        assertEquals("second-key", repo.remoteKeyRingSnapshot(second).entries.single().key)

        val before = repo.remoteKeyRingSnapshot(first)
        val invalid = repo.saveRemoteKeyRingEntriesChecked(
            first,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("   ")),
        )
        assertTrue(invalid is AppResult.Failure)
        assertEquals(before, repo.remoteKeyRingSnapshot(first))
    }

    @Test
    fun dataStoreRemoteKeyRing_malformedValueIsUnknownAndCorrupt() = runTest {
        val repo = DataStoreSettingsRepository(context, credentialCipher = FakeRemoteCredentialCipher())
        // The repository hashes unsafe/long provider IDs; keep this raw-key fixture in the
        // same safe format so the malformed value is actually read by the repository.
        val provider = "ring-malformed-${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val field = DataStoreSettingsRepository::class.java.getDeclaredField("dataStore")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val store = field.get(repo) as DataStore<Preferences>
        store.edit { preferences ->
            preferences[stringPreferencesKey("remote_keys_$provider")] = "not-a-valid-ring"
        }

        val snapshot = repo.remoteKeyRingSnapshot(provider)
        assertEquals(null, snapshot.initialized)
        assertTrue(snapshot.corrupt)
        assertTrue(snapshot.entries.isEmpty())

        val ordinaryWrite = repo.saveRemoteKeyRingEntriesChecked(
            provider,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("replacement")),
        )
        assertTrue(ordinaryWrite is AppResult.Failure)
        assertTrue(repo.remoteKeyRingSnapshot(provider).corrupt)
        val recovery = repo.replaceRemoteKeyRingEntriesChecked(
            provider,
            listOf(io.droidnux.core.ai.RemoteKeyEntry("recovered")),
        )
        assertTrue(recovery is AppResult.Success)
        assertEquals("recovered", repo.remoteKeyRingEntries(provider).single().key)
    }

    @Test
    fun workspaceIntegrityWorker_runsAndReturnsHealthyReport() = runTest {
        val app = context as DroidNuxApplication
        app.container.workspaceRepository.initialize()
        val worker = TestListenableWorkerBuilder<WorkspaceIntegrityWorker>(context)
            .setInputData(
                workDataOf(
                    WorkspaceIntegrityWorker.KEY_QUOTA_BYTES to 128L * 1024L * 1024L,
                    WorkspaceIntegrityWorker.KEY_NOTIFY to false,
                ),
            )
            .build()
        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(100, (result as ListenableWorker.Result.Success).outputData.getInt(WorkspaceIntegrityWorker.KEY_PROGRESS, 0))
    }

    @Test
    fun taskScheduler_mapsCancelledAndEnqueuedStates() = runTest {
        val scheduler = WorkManagerTaskScheduler(context) { 128L * 1024L * 1024L }
        val enqueued = scheduler.enqueueIntegrityCheck()
        assertTrue(enqueued is AppResult.Success)
        val id = UUID.fromString((enqueued as AppResult.Success).value)
        val workManager = WorkManager.getInstance(context)
        val infoBefore = workManager.getWorkInfoById(id).get()
        assertEquals(WorkInfo.State.ENQUEUED, infoBefore?.state)

        assertTrue(scheduler.cancelIntegrityCheck() is AppResult.Success)
        val infoAfter = workManager.getWorkInfoById(id).get()
        assertEquals(WorkInfo.State.CANCELLED, infoAfter?.state)
    }
}
