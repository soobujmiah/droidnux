package io.droidnux.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.droidnux.core.diagnostics.BuiltAgentReport
import io.droidnux.core.diagnostics.DiagnosticBundleBuilder
import io.droidnux.core.diagnostics.DiagnosticBundleInput
import io.droidnux.core.diagnostics.DiagnosticExportPreview
import io.droidnux.core.diagnostics.DiagnosticExportResult
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.workspace.AtomicFileOps
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.stream.Collectors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates privacy-preserving diagnostic ZIP bundles strictly inside files/diagnostics/exports/.
 * Never uploads automatically; owner must explicitly Save via SAF or Share via chooser.
 */
class AndroidDiagnosticExporter(
    context: Context,
    private val builder: DiagnosticBundleBuilder = DiagnosticBundleBuilder(),
) {
    private val appContext = context.applicationContext
    private val exportsDir: Path = appContext.filesDir.toPath()
        .resolve("diagnostics")
        .resolve("exports")

    fun preview(input: DiagnosticBundleInput): DiagnosticExportPreview = builder.buildPreview(input)

    fun buildFullAgentReport(
        input: DiagnosticBundleInput,
        maxBytes: Int? = null,
    ): AppResult<BuiltAgentReport> = builder.buildFullAgentReport(input, maxBytes = maxBytes)

    suspend fun exportToAppPrivateZip(input: DiagnosticBundleInput): AppResult<DiagnosticExportResult> =
        withContext(Dispatchers.IO) {
            val built = when (val result = builder.buildBundle(input)) {
                is AppResult.Success -> result.value
                is AppResult.Failure -> return@withContext result
            }
            try {
                Files.createDirectories(exportsDir)
                pruneOldExports(keepCount = 5)
                val target = exportsDir.resolve(built.fileName)
                when (val write = AtomicFileOps.writeBytesAtomic(target, built.zipBytes)) {
                    is AppResult.Failure -> return@withContext write
                    is AppResult.Success -> AppResult.Success(
                        DiagnosticExportResult(
                            fileName = built.fileName,
                            outputPath = target,
                            byteSize = built.zipBytes.size.toLong(),
                            sha256 = built.sha256,
                            manifest = built.manifest,
                            plainTextSummary = built.plainTextSummary,
                            sanitizedLogsText = built.sanitizedLogsText,
                            checksumsText = built.checksumsText,
                        ),
                    )
                }
            } catch (e: Exception) {
                AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.DIAGNOSTIC_EXPORT_FAILED,
                        message = "Failed to write diagnostic archive",
                        subsystem = "diagnostics",
                        detail = e.javaClass.simpleName,
                    ),
                )
            }
        }

    suspend fun copyExportToSafUri(exportPath: Path, destinationUri: Uri): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = Files.readAllBytes(exportPath)
                appContext.contentResolver.openOutputStream(destinationUri, "w")?.use { output ->
                    output.write(bytes)
                    output.flush()
                } ?: return@withContext AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.DIAGNOSTIC_EXPORT_FAILED,
                        message = "Unable to open destination URI for saving diagnostics",
                        subsystem = "diagnostics",
                    ),
                )
                AppResult.Success(Unit)
            } catch (e: Exception) {
                AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.DIAGNOSTIC_EXPORT_FAILED,
                        message = "Failed to save diagnostic archive via SAF",
                        subsystem = "diagnostics",
                        detail = e.javaClass.simpleName,
                    ),
                )
            }
        }

    suspend fun writeTextToSafUri(content: String, destinationUri: Uri): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                appContext.contentResolver.openOutputStream(destinationUri, "w")?.use { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                    output.flush()
                } ?: return@withContext AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.DIAGNOSTIC_EXPORT_FAILED,
                        message = "Unable to open destination URI for text export",
                        subsystem = "diagnostics",
                    ),
                )
                AppResult.Success(Unit)
            } catch (e: Exception) {
                AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.DIAGNOSTIC_EXPORT_FAILED,
                        message = "Failed to save plain-text diagnostics via SAF",
                        subsystem = "diagnostics",
                        detail = e.javaClass.simpleName,
                    ),
                )
            }
        }

    fun buildShareIntent(exportResult: DiagnosticExportResult, chooserTitle: String): Intent {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            exportResult.outputPath.toFile(),
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "DroidNux Diagnostics (${exportResult.manifest.app.versionName})")
            putExtra(
                Intent.EXTRA_TEXT,
                "DroidNux diagnostic bundle (Schema v${exportResult.manifest.schemaVersion})\nFile: ${exportResult.fileName}\nSHA-256: ${exportResult.sha256}\nCommit: ${exportResult.manifest.build.sourceCommit}",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    private fun pruneOldExports(keepCount: Int) {
        if (!Files.exists(exportsDir, LinkOption.NOFOLLOW_LINKS)) return
        val zips = Files.list(exportsDir).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".zip") }
                .sorted(Comparator.comparingLong<Path> {
                    try {
                        Files.getLastModifiedTime(it, LinkOption.NOFOLLOW_LINKS).toMillis()
                    } catch (_: Exception) {
                        0L
                    }
                }.reversed())
                .collect(Collectors.toList())
        }
        zips.drop(keepCount).forEach { path ->
            try {
                Files.deleteIfExists(path)
            } catch (_: Exception) {
                // Non-fatal cleanup error.
            }
        }
    }
}
