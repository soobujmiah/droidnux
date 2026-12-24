package io.droidnux.core.execution

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.model.getOrNull
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalRootfsStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, body) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(body.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun installVerifyAndRemove_roundTripWorksAtomically() = runTest {
        val root = tempFolder.newFolder().toPath()
        val store = LocalRootfsStore(root, freeSpaceBytesProvider = { 1024L * 1024L * 1024L })
        val zipBytes = buildZip(
            mapOf(
                "etc/os-release" to "NAME=DroidNuxTest\n",
                "bin/hello" to "echo ok\n",
            ),
        )
        val req = RootfsInstallRequest(
            id = "alpine-test-1",
            name = "Alpine Test",
            version = "3.21",
            abi = "arm64-v8a",
            license = "MIT",
            source = "unit-test",
            expectedSha256 = Sha256.digestHex(zipBytes),
        )

        val installed = store.installZip(req, zipBytes, quotaBytes = 10L * 1024L * 1024L).getOrNull()!!
        assertEquals(2, installed.fileCount)
        assertEquals(RootfsStatus.READY, installed.status)
        assertEquals(1, store.listInstalled().getOrNull()!!.size)
        assertTrue(store.verify("alpine-test-1") is AppResult.Success)

        // Tampering with extracted file must fail integrity verify.
        Files.write(store.rootfsDirectory("alpine-test-1").resolve("fs/bin/hello"), "tampered-longer-data".toByteArray())
        assertEquals(ErrorCode.ROOTFS_CORRUPTED, store.verify("alpine-test-1").errorOrNull()?.code)

        assertTrue(store.remove("alpine-test-1") is AppResult.Success)
        assertEquals(0, store.listInstalled().getOrNull()!!.size)
    }

    @Test
    fun installZip_rejectsDigestMismatchZipSlipBombAndQuota() = runTest {
        val root = tempFolder.newFolder().toPath()
        val store = LocalRootfsStore(
            workspaceRoot = root,
            freeSpaceBytesProvider = { 1024L * 1024L * 1024L },
            maxExtractedBytes = 64L,
        )

        val goodZip = buildZip(mapOf("a.txt" to "hello"))
        assertEquals(
            ErrorCode.ROOTFS_DIGEST_MISMATCH,
            store.installZip(
                RootfsInstallRequest("bad-hash", "Bad", "1", "arm64-v8a", "MIT", "t", "0".repeat(64)),
                goodZip,
                quotaBytes = 1024L,
            ).errorOrNull()?.code,
        )

        val slipZip = buildZip(mapOf("../escape.txt" to "evil"))
        assertEquals(
            ErrorCode.ROOTFS_ARCHIVE_UNSAFE,
            store.installZip(
                RootfsInstallRequest("slip-1", "Slip", "1", "arm64-v8a", "MIT", "t", Sha256.digestHex(slipZip)),
                slipZip,
                quotaBytes = 1024L,
            ).errorOrNull()?.code,
        )

        val bombZip = buildZip(mapOf("big.txt" to "x".repeat(200)))
        assertEquals(
            ErrorCode.ROOTFS_ARCHIVE_UNSAFE,
            store.installZip(
                RootfsInstallRequest("bomb-1", "Bomb", "1", "arm64-v8a", "MIT", "t", Sha256.digestHex(bombZip)),
                bombZip,
                quotaBytes = 1024L,
            ).errorOrNull()?.code,
        )

        val quotaZip = buildZip(mapOf("small.txt" to "x".repeat(40)))
        assertEquals(
            ErrorCode.WORKSPACE_QUOTA_EXCEEDED,
            store.installZip(
                RootfsInstallRequest("quota-1", "Quota", "1", "arm64-v8a", "MIT", "t", Sha256.digestHex(quotaZip)),
                quotaZip,
                quotaBytes = 10L,
            ).errorOrNull()?.code,
        )
    }
}
