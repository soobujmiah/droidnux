package io.droidnux.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import io.droidnux.core.workspace.SafGrantRecord
import io.droidnux.core.workspace.WorkspaceEntry
import io.droidnux.core.workspace.WorkspaceRepository
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Explicit Storage Access Framework adapter per ADR-0007.
 * Never scans shared storage; operates solely on user-selected document URIs.
 */
class SafDocumentAdapter(
    context: Context,
    private val workspaceRepository: WorkspaceRepository,
    private val clock: Clock = SystemClock,
) {
    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    companion object {
        const val MAX_IMPORT_BYTES = 16L * 1024L * 1024L
    }

    fun isUriPermissionPersisted(uriString: String): Boolean {
        return try {
            val target = Uri.parse(uriString)
            contentResolver.persistedUriPermissions.any { it.uri == target && it.isReadPermission }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun importSelectedDocument(
        uri: Uri,
        quotaBytes: Long,
    ): AppResult<Pair<SafGrantRecord, WorkspaceEntry>> = withContext(Dispatchers.IO) {
        try {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some providers grant one-time read access without persistable flags; continue safely.
            }

            val meta = queryMetadata(uri)
            val safeName = sanitizeFileName(meta.displayName)
            val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"

            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_IMPORT_BYTES) {
                        return@withContext AppResult.Failure(
                            DroidNuxError(
                                code = ErrorCode.WORKSPACE_QUOTA_EXCEEDED,
                                message = "Selected file exceeds M1 16 MiB SAF import cap",
                                severity = ErrorSeverity.WARNING,
                                subsystem = "saf",
                            ),
                        )
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SAF_GRANT_INVALID,
                    message = "Unable to open selected document stream",
                    subsystem = "saf",
                ),
            )

            val entry = when (val written = workspaceRepository.writeBytesAtomic("imports/$safeName", bytes, quotaBytes)) {
                is AppResult.Success -> written.value
                is AppResult.Failure -> return@withContext written
            }

            val record = SafGrantRecord(
                id = UUID.randomUUID().toString(),
                uriString = uri.toString(),
                displayName = safeName,
                mimeType = mimeType,
                isTree = false,
                canWrite = false,
                grantedAtIso = clock.nowIsoUtc(),
                active = true,
            )
            workspaceRepository.recordSafGrant(record)
            AppResult.Success(record to entry)
        } catch (e: SecurityException) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SAF_GRANT_REVOKED,
                    message = "Permission to read the selected document was denied or revoked",
                    subsystem = "saf",
                    detail = e.javaClass.simpleName,
                ),
            )
        } catch (e: Exception) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_IO_ERROR,
                    message = "Failed to import selected document into workspace",
                    subsystem = "saf",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
    }

    suspend fun releaseAndRevokeGrant(record: SafGrantRecord): AppResult<List<SafGrantRecord>> =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(record.uriString)
                contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Already revoked or non-persistable; still mark inactive in workspace metadata.
            }
            workspaceRepository.revokeSafGrant(record.id)
        }

    private data class DocumentMeta(val displayName: String, val sizeBytes: Long?)

    private fun queryMetadata(uri: Uri): DocumentMeta {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else "imported_file"
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else null
                        DocumentMeta(name, size)
                    } else {
                        DocumentMeta("imported_file", null)
                    }
                } ?: DocumentMeta("imported_file", null)
        } catch (_: Exception) {
            DocumentMeta("imported_file", null)
        }
    }

    internal fun sanitizeFileName(raw: String): String {
        val baseName = raw
            .replace('\u0000', ' ')
            .replace('\\', '/')
            .substringAfterLast('/')
        val collapsed = baseName
            .replace(Regex("\\.{2,}"), "_")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.', '_', '-', ' ')
        return if (collapsed.isEmpty() || collapsed.none { it.isLetterOrDigit() }) {
            "imported_file"
        } else {
            collapsed.take(80)
        }
    }
}
