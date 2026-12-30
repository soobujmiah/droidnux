package io.droidnux.app.data

import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.diagnostics.QualificationCheckEntry
import io.droidnux.core.diagnostics.QualificationChecklistCatalog
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.workspace.AtomicFileOps
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.concurrent.Executors
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Persists bounded, already-redacted JSONL logs and audit events inside app-private files/diagnostics/.
 * Persistence runs off the UI thread on a single serialized executor to preserve entry ordering.
 */
class AppDiagnosticsPersistence(
    baseDir: Path,
) {
    private val logsPath: Path = baseDir.resolve("app_logs.jsonl")
    private val auditPath: Path = baseDir.resolve("audit_events.json")
    private val checklistPath: Path = baseDir.resolve("qualification_checklist.json")
    private val selfTestPath: Path = baseDir.resolve("selftest_report.json")
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "droidnux-diag-io").apply { isDaemon = true }
    }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadLogs(): List<LogEntry> {
        if (!Files.exists(logsPath, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        return try {
            val content = String(Files.readAllBytes(logsPath), Charsets.UTF_8)
            content.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    try {
                        json.decodeFromString(LogEntry.serializer(), line)
                    } catch (_: Exception) {
                        null
                    }
                }
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLogsAsync(entries: List<LogEntry>) {
        executor.execute {
            try {
                val payload = buildString {
                    entries.forEach { entry ->
                        append(json.encodeToString(LogEntry.serializer(), entry))
                        append('\n')
                    }
                }
                AtomicFileOps.writeBytesAtomic(logsPath, payload.toByteArray(Charsets.UTF_8))
            } catch (_: Exception) {
                // Never crash the app while persisting diagnostic logs.
            }
        }
    }

    fun loadAuditEvents(): List<AuditEvent> {
        if (!Files.exists(auditPath, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        return try {
            val content = String(Files.readAllBytes(auditPath), Charsets.UTF_8)
            json.decodeFromString(ListSerializer(AuditEvent.serializer()), content)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAuditEventsAsync(events: List<AuditEvent>) {
        executor.execute {
            try {
                val payload = json.encodeToString(ListSerializer(AuditEvent.serializer()), events)
                AtomicFileOps.writeBytesAtomic(auditPath, payload.toByteArray(Charsets.UTF_8))
            } catch (_: Exception) {
                // Never crash the app while persisting audit history.
            }
        }
    }

    fun loadChecklist(): List<QualificationCheckEntry> {
        if (!Files.exists(checklistPath, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        return try {
            val content = String(Files.readAllBytes(checklistPath), Charsets.UTF_8)
            json.decodeFromString(ListSerializer(QualificationCheckEntry.serializer()), content)
                .map { QualificationChecklistCatalog.sanitizeEntry(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadSelfTestReportJson(): String? {
        if (!Files.exists(selfTestPath, LinkOption.NOFOLLOW_LINKS)) return null
        return try {
            String(Files.readAllBytes(selfTestPath), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun saveSelfTestReportAsync(jsonText: String) {
        executor.execute {
            try {
                AtomicFileOps.writeBytesAtomic(selfTestPath, jsonText.toByteArray(Charsets.UTF_8))
            } catch (_: Exception) {
                // Never crash the app while persisting the last self-test report.
            }
        }
    }

    fun saveChecklistAsync(entries: List<QualificationCheckEntry>) {
        val sanitized = entries.map { QualificationChecklistCatalog.sanitizeEntry(it) }
        executor.execute {
            try {
                val payload = json.encodeToString(ListSerializer(QualificationCheckEntry.serializer()), sanitized)
                AtomicFileOps.writeBytesAtomic(checklistPath, payload.toByteArray(Charsets.UTF_8))
            } catch (_: Exception) {
                // Never crash the app while persisting qualification checklist.
            }
        }
    }
}
