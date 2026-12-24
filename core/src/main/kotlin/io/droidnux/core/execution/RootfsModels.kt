package io.droidnux.core.execution

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import io.droidnux.core.workspace.AtomicFileOps
import io.droidnux.core.workspace.WorkspaceLayout
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Comparator
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class RootfsStatus {
    READY,
    CORRUPTED,
    REMOVED,
}

@Serializable
data class RootfsManifest(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("version") val version: String,
    @SerialName("abi") val abi: String,
    @SerialName("license") val license: String,
    @SerialName("source") val source: String,
    @SerialName("archive_sha256") val archiveSha256: String,
    @SerialName("extracted_bytes") val extractedBytes: Long,
    @SerialName("file_count") val fileCount: Int,
    @SerialName("engine_tier") val engineTier: EngineTier,
    @SerialName("isolation_level") val isolationLevel: IsolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
    @SerialName("installed_at_iso") val installedAtIso: String,
    @SerialName("status") val status: RootfsStatus = RootfsStatus.READY,
)

@Serializable
data class RootfsInstallRequest(
    val id: String,
    val name: String,
    val version: String,
    val abi: String,
    val license: String,
    val source: String,
    val expectedSha256: String,
    val engineTier: EngineTier = EngineTier.L1_PTRACE_COMPAT,
)

@Serializable
data class PackageDescriptor(
    val name: String,
    val version: String,
    val architecture: String,
    val sourceRepo: String,
    val sha256: String,
    val license: String,
)

/**
 * Distribution package management boundary per LINUX_ENVIRONMENT.md & ADR-0008.
 * Real distro package managers require an approved L1 rootfs selected after the M2.4 spike.
 */
interface PackageManagerBridge {
    val backendName: String
    val isAvailable: Boolean
    suspend fun listInstalled(): AppResult<List<PackageDescriptor>>
}

class UnconfiguredPackageManagerBridge : PackageManagerBridge {
    override val backendName: String = "none (L0 Bionic baseline)"
    override val isAvailable: Boolean = false
    override suspend fun listInstalled(): AppResult<List<PackageDescriptor>> = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.CAPABILITY_NOT_IMPLEMENTED,
            message = "No Linux distribution rootfs package manager is configured in M2 baseline. Engine selection awaits M2.4 device spike (ADR-0002).",
            severity = ErrorSeverity.INFO,
            subsystem = "package-bridge",
        ),
    )
}

interface RootfsStore {
    suspend fun listInstalled(): AppResult<List<RootfsManifest>>
    suspend fun installZip(
        request: RootfsInstallRequest,
        archiveBytes: ByteArray,
        quotaBytes: Long,
    ): AppResult<RootfsManifest>
    suspend fun verify(id: String): AppResult<RootfsManifest>
    suspend fun remove(id: String): AppResult<Unit>
    fun rootfsDirectory(id: String): Path
}

/**
 * App-owned Rootfs store inside files/workspace/runtime/rootfs/ with strict protections:
 * - Verifies SHA-256 BEFORE extracting a single byte.
 * - Rejects zip-slip paths (../, absolute paths, drive letters, null bytes, backslashes).
 * - Enforces file-count and total uncompressed size caps (zip-bomb defense) and quota/free-space checks.
 * - Extracts atomically into files/workspace/ephemeral/staging-<uuid> and renames into place.
 * - Cleans up staging on failure so partial/corrupt trees never become READY.
 */
class LocalRootfsStore(
    private val workspaceRoot: Path,
    private val clock: Clock = SystemClock,
    private val freeSpaceBytesProvider: (Path) -> Long = { p -> p.toFile().usableSpace },
    private val maxExtractedBytes: Long = DEFAULT_MAX_EXTRACTED_BYTES,
    private val maxArchiveEntries: Int = DEFAULT_MAX_ARCHIVE_ENTRIES,
) : RootfsStore {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val rootfsBaseDir: Path get() = workspaceRoot.resolve("runtime").resolve("rootfs")
    private val ephemeralDir: Path get() = workspaceRoot.resolve("ephemeral")

    override fun rootfsDirectory(id: String): Path = rootfsBaseDir.resolve(id)

    override suspend fun listInstalled(): AppResult<List<RootfsManifest>> = try {
        ensureBaseDirs()
        val list = mutableListOf<RootfsManifest>()
        Files.list(rootfsBaseDir).use { stream ->
            stream.forEach { entry ->
                if (!Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) return@forEach
                val marker = entry.resolve(MANIFEST_FILE)
                if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) return@forEach
                try {
                    val raw = String(Files.readAllBytes(marker), Charsets.UTF_8)
                    val parsed = json.decodeFromString(RootfsManifest.serializer(), raw)
                    list.add(parsed)
                } catch (_: Exception) {
                    list.add(
                        RootfsManifest(
                            id = entry.fileName.toString(),
                            name = entry.fileName.toString(),
                            version = "unknown",
                            abi = "unknown",
                            license = "unknown",
                            source = "corrupted-local",
                            archiveSha256 = "",
                            extractedBytes = 0L,
                            fileCount = 0,
                            engineTier = EngineTier.L1_PTRACE_COMPAT,
                            installedAtIso = clock.nowIsoUtc(),
                            status = RootfsStatus.CORRUPTED,
                        ),
                    )
                }
            }
        }
        AppResult.Success(list.sortedBy { it.id })
    } catch (e: IOException) {
        AppResult.Failure(
            DroidNuxError(
                code = ErrorCode.WORKSPACE_IO_ERROR,
                message = "Failed to enumerate rootfs directory: ${e.message}",
                subsystem = "rootfs-store",
            ),
        )
    }

    override suspend fun installZip(
        request: RootfsInstallRequest,
        archiveBytes: ByteArray,
        quotaBytes: Long,
    ): AppResult<RootfsManifest> {
        if (!SAFE_ID_REGEX.matches(request.id)) {
            return error(ErrorCode.WORKSPACE_PATH_INVALID, "Invalid rootfs ID '${request.id}'. Use lowercase letters, digits, '-' or '_'.")
        }
        val expectedHash = request.expectedSha256.trim().lowercase()
        if (!SHA256_REGEX.matches(expectedHash)) {
            return error(ErrorCode.ROOTFS_DIGEST_MISMATCH, "Expected SHA-256 must be 64 hexadecimal characters.")
        }
        val actualHash = Sha256.digestHex(archiveBytes)
        if (actualHash != expectedHash) {
            return error(
                ErrorCode.ROOTFS_DIGEST_MISMATCH,
                "Rootfs archive SHA-256 mismatch (expected ${expectedHash.take(12)}…, got ${actualHash.take(12)}…).",
            )
        }

        ensureBaseDirs()
        val destination = rootfsBaseDir.resolve(request.id)
        if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
            return error(ErrorCode.WORKSPACE_ALREADY_EXISTS, "Rootfs '${request.id}' already exists.")
        }
        val freeBytes = freeSpaceBytesProvider(workspaceRoot)
        if (freeBytes < WorkspaceLayout.MIN_DEVICE_FREE_BYTES) {
            return error(ErrorCode.WORKSPACE_LOW_SPACE, "Insufficient device free space for rootfs extraction.")
        }

        val stagingDir = ephemeralDir.resolve("rootfs-stage-${UUID.randomUUID()}")
        val contentDir = stagingDir.resolve("fs")
        var totalBytes = 0L
        var fileCount = 0

        try {
            Files.createDirectories(contentDir)
            val canonicalContent = contentDir.toRealPath()

            ZipInputStream(ByteArrayInputStream(archiveBytes)).use { zis ->
                val buffer = ByteArray(8192)
                var entryCount = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount += 1
                    if (entryCount > maxArchiveEntries) {
                        throw UnsafeArchiveException("Archive exceeds maximum entry cap ($maxArchiveEntries).")
                    }
                    val safeRelative = validateArchiveEntryPath(entry.name)
                    val target = canonicalContent.resolve(safeRelative).normalize()
                    if (!target.startsWith(canonicalContent)) {
                        throw UnsafeArchiveException("Zip-slip entry rejected: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        Files.createDirectories(target)
                    } else {
                        target.parent?.let { Files.createDirectories(it) }
                        Files.newOutputStream(target).use { out ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > maxExtractedBytes) {
                                    throw UnsafeArchiveException("Extracted size exceeds cap ($maxExtractedBytes bytes).")
                                }
                                if (totalBytes > quotaBytes) {
                                    throw QuotaExceededException("Extracted rootfs exceeds workspace quota ($quotaBytes bytes).")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                        fileCount += 1
                    }
                    zis.closeEntry()
                }
            }

            if (totalBytes + WorkspaceLayout.MIN_DEVICE_FREE_BYTES > freeBytes) {
                return error(ErrorCode.WORKSPACE_LOW_SPACE, "Not enough free space left after extraction safety reserve.")
            }

            val manifest = RootfsManifest(
                id = request.id,
                name = request.name.ifBlank { request.id },
                version = request.version.ifBlank { "unknown" },
                abi = request.abi.ifBlank { "arm64-v8a" },
                license = request.license.ifBlank { "unspecified" },
                source = request.source.ifBlank { "user-imported-zip" },
                archiveSha256 = actualHash,
                extractedBytes = totalBytes,
                fileCount = fileCount,
                engineTier = request.engineTier,
                isolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
                installedAtIso = clock.nowIsoUtc(),
                status = RootfsStatus.READY,
            )
            val manifestBytes = json.encodeToString(RootfsManifest.serializer(), manifest).toByteArray(Charsets.UTF_8)
            when (val mWrite = AtomicFileOps.writeBytesAtomic(stagingDir.resolve(MANIFEST_FILE), manifestBytes)) {
                is AppResult.Failure -> {
                    deleteRecursivelyQuietly(stagingDir)
                    return mWrite
                }
                is AppResult.Success -> Unit
            }
            Files.move(stagingDir, destination, StandardCopyOption.ATOMIC_MOVE)
            return AppResult.Success(manifest)
        } catch (e: UnsafeArchiveException) {
            deleteRecursivelyQuietly(stagingDir)
            return error(ErrorCode.ROOTFS_ARCHIVE_UNSAFE, e.message ?: "Unsafe archive entry rejected.")
        } catch (e: QuotaExceededException) {
            deleteRecursivelyQuietly(stagingDir)
            return error(ErrorCode.WORKSPACE_QUOTA_EXCEEDED, e.message ?: "Workspace quota exceeded.")
        } catch (e: Exception) {
            deleteRecursivelyQuietly(stagingDir)
            return error(ErrorCode.WORKSPACE_IO_ERROR, "Rootfs install failed and rolled back cleanly: ${e.message}")
        }
    }

    override suspend fun verify(id: String): AppResult<RootfsManifest> {
        if (!SAFE_ID_REGEX.matches(id)) {
            return error(ErrorCode.WORKSPACE_PATH_INVALID, "Invalid rootfs ID '$id'.")
        }
        val dir = rootfsBaseDir.resolve(id)
        val marker = dir.resolve(MANIFEST_FILE)
        val fsDir = dir.resolve("fs")
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
            return error(ErrorCode.ROOTFS_NOT_FOUND, "Rootfs '$id' is not installed.")
        }
        if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS) || !Files.isDirectory(fsDir, LinkOption.NOFOLLOW_LINKS)) {
            return error(ErrorCode.ROOTFS_CORRUPTED, "Rootfs '$id' is missing its manifest or filesystem directory.")
        }
        return try {
            val parsed = json.decodeFromString(
                RootfsManifest.serializer(),
                String(Files.readAllBytes(marker), Charsets.UTF_8),
            )
            var actualFiles = 0
            var actualBytes = 0L
            Files.walk(fsDir).use { stream ->
                stream.forEach { p ->
                    if (!Files.isSymbolicLink(p) && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                        actualFiles += 1
                        actualBytes += Files.size(p)
                    }
                }
            }
            if (actualFiles != parsed.fileCount || actualBytes != parsed.extractedBytes) {
                error(
                    ErrorCode.ROOTFS_CORRUPTED,
                    "Rootfs '$id' integrity mismatch (expected ${parsed.fileCount} files / ${parsed.extractedBytes} B, found $actualFiles / $actualBytes B).",
                )
            } else {
                AppResult.Success(parsed.copy(status = RootfsStatus.READY))
            }
        } catch (e: Exception) {
            error(ErrorCode.ROOTFS_CORRUPTED, "Failed to validate rootfs '$id': ${e.message}")
        }
    }

    override suspend fun remove(id: String): AppResult<Unit> {
        if (!SAFE_ID_REGEX.matches(id)) {
            return error(ErrorCode.WORKSPACE_PATH_INVALID, "Invalid rootfs ID '$id'.")
        }
        val dir = rootfsBaseDir.resolve(id)
        if (!Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
            return error(ErrorCode.ROOTFS_NOT_FOUND, "Rootfs '$id' not found.")
        }
        return try {
            deleteRecursivelyQuietly(dir)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            error(ErrorCode.WORKSPACE_IO_ERROR, "Failed to remove rootfs '$id': ${e.message}")
        }
    }

    private fun validateArchiveEntryPath(rawName: String): String {
        if (rawName.isEmpty() || rawName.contains('\u0000') || rawName.contains('\\')) {
            throw UnsafeArchiveException("Forbidden character in archive entry: '$rawName'")
        }
        if (rawName.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(rawName)) {
            throw UnsafeArchiveException("Absolute archive path rejected: '$rawName'")
        }
        val trimmed = rawName.trimEnd('/')
        if (trimmed.isEmpty()) return "."
        val parts = trimmed.split('/')
        for (segment in parts) {
            if (segment == ".." || segment == "." || segment.isEmpty()) {
                throw UnsafeArchiveException("Path traversal segment rejected in archive entry: '$rawName'")
            }
        }
        return parts.joinToString("/")
    }

    private fun ensureBaseDirs() {
        Files.createDirectories(rootfsBaseDir)
        Files.createDirectories(ephemeralDir)
    }

    private fun deleteRecursivelyQuietly(root: Path) {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return
        Files.walk(root).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { path ->
                runCatching { Files.deleteIfExists(path) }
            }
        }
    }

    private fun error(code: ErrorCode, message: String): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = code,
            message = message,
            severity = ErrorSeverity.ERROR,
            subsystem = "rootfs-store",
        ),
    )

    private class UnsafeArchiveException(message: String) : Exception(message)
    private class QuotaExceededException(message: String) : Exception(message)

    companion object {
        const val MANIFEST_FILE = "rootfs_manifest.json"
        const val DEFAULT_MAX_EXTRACTED_BYTES = 256L * 1024L * 1024L
        const val DEFAULT_MAX_ARCHIVE_ENTRIES = 20_000
        private val SAFE_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{1,39}$")
        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
    }
}
