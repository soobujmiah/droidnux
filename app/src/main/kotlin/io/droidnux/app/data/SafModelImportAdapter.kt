package io.droidnux.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.droidnux.core.ai.ModelManifest
import io.droidnux.core.ai.ModelModality
import io.droidnux.core.ai.ModelRegistryStore
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Explicit SAF document importer for offline local model files (AI-02, SEC-07).
 * Streams directly into ModelRegistryStore with SHA-256 verification and quota checks.
 * Zero INTERNET calls and zero broad storage permissions.
 */
class SafModelImportAdapter(
    context: Context,
    private val modelRegistryStore: ModelRegistryStore,
) {
    private val contentResolver = context.applicationContext.contentResolver

    suspend fun importModelUri(
        uri: Uri,
        modality: ModelModality,
        maxQuotaBytes: Long,
        expectedSha256: String? = null,
    ): AppResult<ModelManifest> = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "imported-model.bin"
        val stream = try {
            contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            return@withContext AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SAF_GRANT_INVALID,
                    message = "Unable to open selected model URI: ${e.javaClass.simpleName}",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "model-import",
                ),
            )
        }
        if (stream == null) {
            return@withContext AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SAF_GRANT_INVALID,
                    message = "Content provider returned an empty stream.",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "model-import",
                ),
            )
        }
        stream.use { input ->
            modelRegistryStore.importFromStream(
                displayName = displayName.substringBeforeLast('.').ifBlank { displayName },
                fileName = displayName,
                modality = modality,
                inputStream = input,
                maxQuotaBytes = maxQuotaBytes,
                expectedSha256 = expectedSha256,
                sourceLabel = "local-saf-import",
                license = "user-supplied",
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()
}
