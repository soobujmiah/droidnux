package io.droidnux.core.workspace

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Storage classes defined under app-private files/workspace/ per ADR-0007.
 */
@Serializable
enum class WorkspaceStorageClass(
    val directoryName: String,
    val backupIncluded: Boolean,
    val description: String,
) {
    PROJECTS(
        directoryName = "projects",
        backupIncluded = false,
        description = "User-created workspace files and future local projects",
    ),
    IMPORTS(
        directoryName = "imports",
        backupIncluded = false,
        description = "Explicit user-selected copies imported via Storage Access Framework",
    ),
    METADATA(
        directoryName = "metadata",
        backupIncluded = true,
        description = "Small durable workspace schema, integrity reports and SAF grant records",
    ),
    CACHE(
        directoryName = "cache",
        backupIncluded = false,
        description = "Reproducible temporary cache data excluded from backups",
    ),
    EPHEMERAL(
        directoryName = "ephemeral",
        backupIncluded = false,
        description = "Transient staging and atomic-write scratch files excluded from backups",
    ),
    RUNTIME_RESERVED(
        directoryName = "runtime",
        backupIncluded = false,
        description = "App-owned execution rootfs and runtime staging boundary (managed by RootfsStore)",
    ),
}

object WorkspaceLayout {
    const val CURRENT_SCHEMA_VERSION = 1
    const val ROOT_DIR_NAME = "workspace"
    const val SCHEMA_MARKER_PATH = "metadata/workspace_schema.json"
    const val INTEGRITY_REPORT_PATH = "metadata/integrity_report.json"
    const val SAF_GRANTS_PATH = "metadata/saf_grants.json"
    const val MIN_DEVICE_FREE_BYTES = 50L * 1024L * 1024L
    const val MAX_TEXT_PREVIEW_BYTES = 256 * 1024

    /** App-owned metadata is not user content and must survive workspace cleanup. */
    fun isProtectedPath(relativePath: String): Boolean {
        val normalized = relativePath.trim().replace('\\', '/')
        val segments = normalized.split('/')
        // Leave invalid dot/empty/traversal segments to SafePathValidator. Treating those as
        // metadata here could either hide a valid user path or produce a misleading guard result.
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return false
        val metadataDir = WorkspaceStorageClass.METADATA.directoryName
        return segments.firstOrNull() == metadataDir
    }
}

@Serializable
data class WorkspaceSchemaMarker(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("created_at_iso") val createdAtIso: String,
    @SerialName("updated_at_iso") val updatedAtIso: String,
    @SerialName("migration_history") val migrationHistory: List<String> = emptyList(),
)

@Serializable
data class WorkspaceEntry(
    val relativePath: String,
    val name: String,
    val storageClass: WorkspaceStorageClass,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedAtEpochMillis: Long,
)

@Serializable
data class StorageClassUsage(
    val storageClass: WorkspaceStorageClass,
    val fileCount: Int,
    val usedBytes: Long,
)

@Serializable
data class WorkspaceSnapshot(
    val schemaVersion: Int,
    val totalUsedBytes: Long,
    val quotaBytes: Long,
    val partitionFreeBytes: Long,
    val totalFileCount: Int,
    val classUsage: List<StorageClassUsage>,
    val lastIntegrityReport: WorkspaceIntegrityReport?,
    val safGrantCount: Int,
) {
    val quotaUsageFraction: Float
        get() = if (quotaBytes <= 0L) 1f else (totalUsedBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0f, 1f)
}

@Serializable
data class WorkspaceIntegrityReport(
    @SerialName("checked_at_iso") val checkedAtIso: String,
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("directories_verified") val directoriesVerified: Int,
    @SerialName("files_scanned") val filesScanned: Int,
    @SerialName("total_bytes") val totalBytes: Long,
    @SerialName("quota_bytes") val quotaBytes: Long,
    @SerialName("partition_free_bytes") val partitionFreeBytes: Long,
    @SerialName("orphaned_temp_files_cleaned") val orphanedTempFilesCleaned: Int,
    @SerialName("issues") val issues: List<String>,
    @SerialName("healthy") val healthy: Boolean,
    @SerialName("metadata_digest_sha256") val metadataDigestSha256: String,
)

@Serializable
data class SafGrantRecord(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val isTree: Boolean,
    val canWrite: Boolean,
    val grantedAtIso: String,
    val active: Boolean = true,
)

interface WorkspaceRepository {
    suspend fun initialize(): AppResult<WorkspaceSchemaMarker>
    suspend fun snapshot(quotaBytes: Long): AppResult<WorkspaceSnapshot>
    suspend fun listEntries(storageClass: WorkspaceStorageClass): AppResult<List<WorkspaceEntry>>
    suspend fun readText(relativePath: String, maxBytes: Int = WorkspaceLayout.MAX_TEXT_PREVIEW_BYTES): AppResult<String>
    suspend fun writeTextAtomic(relativePath: String, content: String, quotaBytes: Long): AppResult<WorkspaceEntry>
    suspend fun writeBytesAtomic(relativePath: String, bytes: ByteArray, quotaBytes: Long): AppResult<WorkspaceEntry>
    suspend fun deleteEntry(relativePath: String): AppResult<Boolean>
    suspend fun clearCacheAndEphemeral(): AppResult<Long>
    suspend fun runIntegrityCheck(quotaBytes: Long): AppResult<WorkspaceIntegrityReport>
    suspend fun recordSafGrant(record: SafGrantRecord): AppResult<List<SafGrantRecord>>
    suspend fun revokeSafGrant(grantId: String): AppResult<List<SafGrantRecord>>
    suspend fun listSafGrants(): AppResult<List<SafGrantRecord>>
    suspend fun reconcileSafGrants(activeUriChecker: (String) -> Boolean): AppResult<List<SafGrantRecord>>
}

object SafePathValidator {
    fun resolveSafe(root: Path, relativePath: String): AppResult<Path> {
        val trimmed = relativePath.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Failure(invalidPath("Path cannot be empty"))
        }
        if (trimmed.indexOf('\u0000') >= 0) {
            return AppResult.Failure(invalidPath("Path contains null character"))
        }
        if (trimmed.startsWith("/") || trimmed.startsWith("\\")) {
            return AppResult.Failure(invalidPath("Absolute paths are not permitted inside workspace"))
        }
        val normalizedInput = trimmed.replace('\\', '/')
        val segments = normalizedInput.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) {
            return AppResult.Failure(invalidPath("Path contains disallowed segment"))
        }

        val normalizedRoot = root.toAbsolutePath().normalize()
        val realRoot = if (Files.exists(normalizedRoot, LinkOption.NOFOLLOW_LINKS)) {
            normalizedRoot.toRealPath(LinkOption.NOFOLLOW_LINKS)
        } else {
            normalizedRoot
        }

        val candidate = realRoot.resolve(normalizedInput).normalize()
        if (!candidate.startsWith(realRoot) || candidate == realRoot) {
            return AppResult.Failure(invalidPath("Resolved path escapes workspace root"))
        }

        // Verify no existing ancestor or target is a symlink escaping the workspace root.
        var cursor = realRoot
        for (segment in segments) {
            cursor = cursor.resolve(segment)
            if (Files.exists(cursor, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.isSymbolicLink(cursor)) {
                    return AppResult.Failure(invalidPath("Symbolic links are disallowed in M1 workspace"))
                }
                val realCursor = cursor.toRealPath(LinkOption.NOFOLLOW_LINKS)
                if (!realCursor.startsWith(realRoot)) {
                    return AppResult.Failure(invalidPath("Path resolves outside workspace boundary"))
                }
            }
        }
        return AppResult.Success(candidate)
    }

    fun storageClassFor(relativePath: String): WorkspaceStorageClass? {
        val firstSegment = relativePath.trim().replace('\\', '/').substringBefore('/')
        return WorkspaceStorageClass.entries.firstOrNull { it.directoryName == firstSegment }
    }

    private fun invalidPath(reason: String) = DroidNuxError(
        code = ErrorCode.WORKSPACE_PATH_INVALID,
        message = reason,
        severity = ErrorSeverity.WARNING,
        subsystem = "workspace",
        recoverable = true,
    )
}

object AtomicFileOps {
    const val TEMP_PREFIX = ".droidnux-tmp-"

    fun writeBytesAtomic(target: Path, bytes: ByteArray): AppResult<Unit> {
        val parent = target.parent ?: return AppResult.Failure(
            DroidNuxError(
                code = ErrorCode.WORKSPACE_PATH_INVALID,
                message = "Target file has no parent directory",
                subsystem = "workspace",
            ),
        )
        return try {
            Files.createDirectories(parent)
            val tempFile = parent.resolve("$TEMP_PREFIX${UUID.randomUUID()}")
            try {
                java.io.FileOutputStream(tempFile.toFile()).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                    fos.fd.sync()
                }
                try {
                    Files.move(
                        tempFile,
                        target,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING)
                }
                AppResult.Success(Unit)
            } finally {
                if (Files.exists(tempFile, LinkOption.NOFOLLOW_LINKS)) {
                    Files.deleteIfExists(tempFile)
                }
            }
        } catch (e: IOException) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_IO_ERROR,
                    message = "Failed to write workspace file atomically",
                    subsystem = "workspace",
                    detail = e.javaClass.simpleName,
                ),
            )
        } catch (e: SecurityException) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.PERMISSION_DENIED,
                    message = "Security policy denied workspace write",
                    subsystem = "workspace",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
    }
}

object WorkspaceQuotaPolicy {
    fun checkWrite(
        currentUsedBytes: Long,
        existingTargetBytes: Long,
        incomingBytes: Long,
        quotaBytes: Long,
        partitionFreeBytes: Long,
        minDeviceFreeBytes: Long = WorkspaceLayout.MIN_DEVICE_FREE_BYTES,
    ): AppResult<Unit> {
        if (incomingBytes < 0L) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_IO_ERROR,
                    message = "Invalid negative write size",
                    subsystem = "workspace",
                ),
            )
        }
        val delta = (incomingBytes - existingTargetBytes).coerceAtLeast(0L)
        val projectedUsed = currentUsedBytes - existingTargetBytes + incomingBytes
        if (quotaBytes > 0L && projectedUsed > quotaBytes) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_QUOTA_EXCEEDED,
                    message = "Workspace quota exceeded (projected $projectedUsed bytes > limit $quotaBytes bytes)",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "workspace",
                    recoverable = true,
                ),
            )
        }
        if (partitionFreeBytes >= 0L && partitionFreeBytes - delta < minDeviceFreeBytes) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_LOW_SPACE,
                    message = "Insufficient device free space for safe atomic write",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "workspace",
                    recoverable = true,
                ),
            )
        }
        return AppResult.Success(Unit)
    }
}
