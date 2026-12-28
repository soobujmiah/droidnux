package io.droidnux.core.workspace

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.model.getOrNull
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalWorkspaceManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fixedClock = Clock { 1_766_520_000_000L } // 2025-12-23T20:00:00Z

    private fun newManager(
        root: Path = tempFolder.newFolder().toPath(),
        freeSpace: Long = 2L * 1024L * 1024L * 1024L,
    ) = LocalWorkspaceManager(
        workspaceRoot = root,
        clock = fixedClock,
        freeSpaceBytesProvider = { freeSpace },
    )

    @Test
    fun initialize_createsAllStorageClassesAndSchemaMarker() = runTest {
        val root = tempFolder.newFolder("init-ws").toPath()
        val manager = newManager(root)

        val init = manager.initialize()
        assertTrue(init is AppResult.Success)
        assertEquals(WorkspaceLayout.CURRENT_SCHEMA_VERSION, init.getOrNull()?.schemaVersion)
        WorkspaceStorageClass.entries.forEach { sc ->
            assertTrue("Missing dir ${sc.directoryName}", Files.isDirectory(root.resolve(sc.directoryName)))
        }
        assertTrue(Files.isRegularFile(root.resolve(WorkspaceLayout.SCHEMA_MARKER_PATH)))
    }

    @Test
    fun writeReadDeleteAtomic_succeedsAndOverwritesCleanly() = runTest {
        val manager = newManager()
        val quota = 1024L * 1024L

        val created = manager.writeTextAtomic("projects/notes.txt", "first version", quota)
        assertTrue(created is AppResult.Success)
        assertEquals("first version", manager.readText("projects/notes.txt").getOrNull())

        val overwritten = manager.writeTextAtomic("projects/notes.txt", "updated content", quota)
        assertTrue(overwritten is AppResult.Success)
        assertEquals("updated content", manager.readText("projects/notes.txt").getOrNull())

        val entries = manager.listEntries(WorkspaceStorageClass.PROJECTS).getOrNull().orEmpty()
        assertEquals(1, entries.size)
        assertEquals("notes.txt", entries.first().name)

        val deleted = manager.deleteEntry("projects/notes.txt")
        assertEquals(true, deleted.getOrNull())
        assertEquals(ErrorCode.WORKSPACE_NOT_FOUND, manager.readText("projects/notes.txt").errorOrNull()?.code)
    }

    @Test
    fun safePathValidator_rejectsTraversalAbsoluteAndNullBytePaths() = runTest {
        val manager = newManager()
        val quota = 1024L * 1024L

        val badPaths = listOf(
            "",
            "../escape.txt",
            "projects/../../escape.txt",
            "/etc/passwd",
            "\\windows\\system32",
            "projects/bad\u0000name.txt",
            "projects/./nested.txt",
            "runtime/reserved.bin",
            "unknown_class/file.txt",
        )
        badPaths.forEach { path ->
            val result = manager.writeTextAtomic(path, "data", quota)
            assertTrue("Expected failure for path: $path", result is AppResult.Failure)
        }
    }

    @Test
    fun safePathValidator_rejectsSymlinkEscape() = runTest {
        val root = tempFolder.newFolder("sym-ws").toPath()
        val outside = tempFolder.newFile("outside-secret.txt").toPath()
        Files.write(outside, "do-not-read".toByteArray(Charsets.UTF_8))
        val manager = newManager(root)
        manager.initialize()

        val link = root.resolve("projects/escape-link.txt")
        try {
            Files.createSymbolicLink(link, outside)
        } catch (_: UnsupportedOperationException) {
            return@runTest
        }
        val readResult = manager.readText("projects/escape-link.txt")
        assertEquals(ErrorCode.WORKSPACE_PATH_INVALID, readResult.errorOrNull()?.code)
    }

    @Test
    fun quotaAndLowSpace_failSafelyWithoutWriting() = runTest {
        val smallQuotaManager = newManager(freeSpace = 2L * 1024L * 1024L * 1024L)
        val overQuota = smallQuotaManager.writeBytesAtomic("projects/big.bin", ByteArray(2048), quotaBytes = 1024L)
        assertEquals(ErrorCode.WORKSPACE_QUOTA_EXCEEDED, overQuota.errorOrNull()?.code)

        val lowSpaceManager = newManager(freeSpace = 10L * 1024L * 1024L) // below 50 MiB safety floor
        val lowSpace = lowSpaceManager.writeTextAtomic("projects/note.txt", "hello", quotaBytes = 10L * 1024L * 1024L)
        assertEquals(ErrorCode.WORKSPACE_LOW_SPACE, lowSpace.errorOrNull()?.code)
    }

    @Test
    fun futureSchemaVersion_refusesUnsafeDowngrade() = runTest {
        val root = tempFolder.newFolder("future-ws").toPath()
        val metadataDir = root.resolve("metadata")
        Files.createDirectories(metadataDir)
        Files.write(
            metadataDir.resolve("workspace_schema.json"),
            """{"schema_version":99,"created_at_iso":"2026-01-01T00:00:00Z","updated_at_iso":"2026-01-01T00:00:00Z"}"""
                .toByteArray(Charsets.UTF_8),
        )
        val manager = newManager(root)
        val result = manager.initialize()
        assertEquals(ErrorCode.WORKSPACE_MIGRATION_FAILED, result.errorOrNull()?.code)
    }

    @Test
    fun deleteGuards_protectSchemaMarkerAndTopLevelClassDirs() = runTest {
        val manager = newManager()
        manager.initialize()
        assertEquals(
            ErrorCode.WORKSPACE_PATH_INVALID,
            manager.deleteEntry(WorkspaceLayout.SCHEMA_MARKER_PATH).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.WORKSPACE_PATH_INVALID,
            manager.deleteEntry("projects").errorOrNull()?.code,
        )
    }

    @Test
    fun deleteGuards_protectAllAppOwnedMetadata() = runTest {
        val root = tempFolder.newFolder("metadata-ws").toPath()
        val manager = newManager(root)
        manager.initialize()
        val protectedPaths = listOf(
            WorkspaceLayout.SCHEMA_MARKER_PATH,
            WorkspaceLayout.INTEGRITY_REPORT_PATH,
            WorkspaceLayout.SAF_GRANTS_PATH,
            "metadata/future_metadata.json",
        )
        protectedPaths.forEach { relativePath ->
            val path = root.resolve(relativePath)
            Files.createDirectories(path.parent)
            Files.write(path, "do-not-delete".toByteArray(Charsets.UTF_8))
            val result = manager.deleteEntry(relativePath)
            assertEquals(ErrorCode.WORKSPACE_PATH_INVALID, result.errorOrNull()?.code)
            assertTrue("Metadata was deleted: $relativePath", Files.exists(path))
        }
        assertEquals(
            ErrorCode.WORKSPACE_PATH_INVALID,
            manager.deleteEntry("metadata\\future_metadata.json").errorOrNull()?.code,
        )
        assertFalse(WorkspaceLayout.isProtectedPath("metadata/../projects/user-file.txt"))
        assertFalse(WorkspaceLayout.isProtectedPath("./metadata/future_metadata.json"))
    }

    @Test
    fun clearCacheAndIntegrityCheck_cleanTempFilesAndPreserveProjects() = runTest {
        val root = tempFolder.newFolder("clean-ws").toPath()
        val manager = newManager(root)
        val quota = 10L * 1024L * 1024L

        manager.writeTextAtomic("projects/keep.txt", "keep", quota)
        manager.writeTextAtomic("cache/tmp.cache", "1234567890", quota)
        manager.writeTextAtomic("ephemeral/stage.tmp", "abcdef", quota)
        Files.write(root.resolve("projects/${AtomicFileOps.TEMP_PREFIX}orphan"), "junk".toByteArray(Charsets.UTF_8))

        val reclaimed = manager.clearCacheAndEphemeral().getOrNull()
        assertEquals(16L, reclaimed)
        assertEquals("keep", manager.readText("projects/keep.txt").getOrNull())
        assertTrue(manager.listEntries(WorkspaceStorageClass.CACHE).getOrNull().orEmpty().isEmpty())

        val report = manager.runIntegrityCheck(quota).getOrNull()
        assertNotNull(report)
        assertTrue(report!!.healthy)
        assertEquals(1, report.orphanedTempFilesCleaned)
        assertEquals(WorkspaceStorageClass.entries.size, report.directoriesVerified)
        assertTrue(report.metadataDigestSha256.length == 64)
    }

    @Test
    fun safGrantLifecycle_recordReconcileAndRevoke() = runTest {
        val manager = newManager()
        val grant = SafGrantRecord(
            id = "g-1",
            uriString = "content://com.android.externalstorage.documents/document/primary%3Adoc.txt",
            displayName = "doc.txt",
            mimeType = "text/plain",
            isTree = false,
            canWrite = false,
            grantedAtIso = "2026-12-23T20:00:00Z",
        )
        manager.recordSafGrant(grant)
        assertEquals(1, manager.listSafGrants().getOrNull()?.count { it.active })

        manager.reconcileSafGrants { false }
        assertEquals(0, manager.listSafGrants().getOrNull()?.count { it.active })

        manager.recordSafGrant(grant)
        manager.revokeSafGrant("g-1")
        val stored = manager.listSafGrants().getOrNull().orEmpty()
        assertFalse(stored.first { it.id == "g-1" }.active)
    }
}
