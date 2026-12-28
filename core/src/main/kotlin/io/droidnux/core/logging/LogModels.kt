package io.droidnux.core.logging

import io.droidnux.core.model.Clock
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LogLevel(val priority: Int) {
    DEBUG(1),
    INFO(2),
    WARN(3),
    ERROR(4),
}

@Serializable
data class LogEntry(
    @SerialName("timestamp") val timestampIso: String,
    @SerialName("level") val level: LogLevel,
    @SerialName("tag") val tag: String,
    @SerialName("message") val message: String,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("redacted") val redacted: Boolean = false,
)

data class RedactionResult(
    val sanitized: String,
    val appliedRules: Set<String>,
)

/**
 * Deterministic privacy scrubber applied before logs are retained or exported.
 * Prevents accidental leakage of tokens, credentials, private keys, emails,
 * non-loopback IPv4 addresses, and long numeric identifiers.
 */
object LogRedactor {
    private data class Rule(val name: String, val regex: Regex, val replacement: String)

    private val rules = listOf(
        Rule(
            name = "pem_private_key",
            regex = Regex("-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----"),
            replacement = "[REDACTED_PRIVATE_KEY]",
        ),
        Rule(
            name = "bearer_token",
            regex = Regex("(?i)bearer\\s+[A-Za-z0-9\\-._~+/]+=*"),
            replacement = "Bearer [REDACTED_TOKEN]",
        ),
        Rule(
            name = "jwt_token",
            regex = Regex("eyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"),
            replacement = "[REDACTED_JWT]",
        ),
        Rule(
            name = "github_token",
            regex = Regex("\\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\\b"),
            replacement = "[REDACTED_GITHUB_TOKEN]",
        ),
        Rule(
            name = "api_key_prefix",
            regex = Regex("\\b(?:sk|pk|AIza|AKIA)[A-Za-z0-9_\\-]{12,}\\b"),
            replacement = "[REDACTED_API_KEY]",
        ),
        Rule(
            name = "sensitive_kv",
            regex = Regex("(?i)(password|passwd|secret|token|api[_-]?key|authorization|cookie|set-cookie)\\s*[:=]\\s*(\"[^\"]*\"|'[^']*'|[^\\s,;]+)"),
            replacement = "$1=[REDACTED]",
        ),
        Rule(
            name = "content_uri_query",
            regex = Regex("(content://[^\\s?]+)\\?[^\\s]+"),
            replacement = "$1?[REDACTED_QUERY]",
        ),
        Rule(
            name = "email_address",
            regex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
            replacement = "[REDACTED_EMAIL]",
        ),
        Rule(
            name = "non_loopback_ipv4",
            regex = Regex("\\b(?!127\\.0\\.0\\.1\\b)(?!0\\.0\\.0\\.0\\b)(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\b"),
            replacement = "[REDACTED_IP]",
        ),
        Rule(
            name = "long_numeric_id",
            regex = Regex("\\b\\d{12,}\\b"),
            replacement = "[REDACTED_NUMBER]",
        ),
    )

    private const val MAX_MESSAGE_LENGTH = 1024

    fun redact(input: String): RedactionResult {
        var text = input.replace("\r", " ").replace("\n", " ")
        val applied = linkedSetOf<String>()
        for (rule in rules) {
            if (rule.regex.containsMatchIn(text)) {
                text = rule.regex.replace(text, rule.replacement)
                applied.add(rule.name)
            }
        }
        if (text.length > MAX_MESSAGE_LENGTH) {
            text = text.take(MAX_MESSAGE_LENGTH) + "...[truncated]"
            applied.add("length_truncation")
        }
        return RedactionResult(text, applied)
    }
}

interface LogStore {
    fun append(level: LogLevel, tag: String, message: String, errorCode: String? = null)
    fun snapshot(minLevel: LogLevel = LogLevel.DEBUG): List<LogEntry>
    fun appliedRedactionRules(): Set<String>
    fun updateMaxEntries(maxEntries: Int)
    fun clear()
}

class BoundedLogStore(
    initialMaxEntries: Int = 500,
    private val maxTotalBytes: Int = 256 * 1024,
    private val clock: Clock = SystemClock,
    private val onPersist: ((List<LogEntry>) -> Unit)? = null,
) : LogStore {

    private val lock = ReentrantLock()
    private var maxEntries: Int = initialMaxEntries.coerceIn(50, 2000)
    private val entries = mutableListOf<LogEntry>()
    private val redactionRulesSeen = linkedSetOf<String>()

    fun seed(initialEntries: List<LogEntry>) {
        val snapshot = lock.withLock {
            entries.clear()
            redactionRulesSeen.clear()
            var removedLegacyPrivateDiagnostic = false
            val restored = initialEntries.mapNotNull { entry ->
                // Older builds persisted rendered prompts and token pieces in AI pipeline log
                // messages. Do not resurrect those entries into memory or a later export.
                if (isLegacyPrivateDiagnostic(entry)) {
                    removedLegacyPrivateDiagnostic = true
                    null
                } else {
                    val message = LogRedactor.redact(entry.message)
                    val tag = LogRedactor.redact(entry.tag)
                    redactionRulesSeen.addAll(message.appliedRules)
                    redactionRulesSeen.addAll(tag.appliedRules)
                    entry.copy(
                        tag = tag.sanitized.take(48),
                        message = message.sanitized,
                        redacted = entry.redacted || message.appliedRules.isNotEmpty() || tag.appliedRules.isNotEmpty(),
                    )
                }
            }
            if (removedLegacyPrivateDiagnostic) {
                redactionRulesSeen.add("legacy_private_diagnostic_removed")
            }
            entries.addAll(restored.takeLast(maxEntries))
            trimToBudgetUnlocked()
            entries.toList()
        }
        // Persist the sanitized view immediately; otherwise an old raw JSONL file remains on disk
        // until the next unrelated log append.
        onPersist?.invoke(snapshot)
    }

    private fun isLegacyPrivateDiagnostic(entry: LogEntry): Boolean {
        if (entry.tag != "ai-llm") return false
        val message = entry.message
        return message.contains("firstTokens=") || message.contains("topLogits=") ||
            (message.contains("Pipeline") && Regex("(?:^|\\s)prompt\\s*=").containsMatchIn(message))
    }

    override fun append(level: LogLevel, tag: String, message: String, errorCode: String?) {
        val redacted = LogRedactor.redact(message)
        val safeTag = LogRedactor.redact(tag).sanitized.take(48)
        val entry = LogEntry(
            timestampIso = clock.nowIsoUtc(),
            level = level,
            tag = safeTag,
            message = redacted.sanitized,
            errorCode = errorCode?.take(64),
            redacted = redacted.appliedRules.isNotEmpty(),
        )
        val snapshotForPersist = lock.withLock {
            redactionRulesSeen.addAll(redacted.appliedRules)
            entries.add(entry)
            trimToBudgetUnlocked()
            entries.toList()
        }
        onPersist?.invoke(snapshotForPersist)
    }

    override fun snapshot(minLevel: LogLevel): List<LogEntry> = lock.withLock {
        entries.filter { it.level.priority >= minLevel.priority }.toList()
    }

    override fun appliedRedactionRules(): Set<String> = lock.withLock {
        redactionRulesSeen.toSet()
    }

    override fun updateMaxEntries(maxEntries: Int) {
        val snapshotForPersist = lock.withLock {
            this.maxEntries = maxEntries.coerceIn(50, 2000)
            trimToBudgetUnlocked()
            entries.toList()
        }
        onPersist?.invoke(snapshotForPersist)
    }

    override fun clear() {
        val snapshotForPersist = lock.withLock {
            entries.clear()
            redactionRulesSeen.clear()
            emptyList<LogEntry>()
        }
        onPersist?.invoke(snapshotForPersist)
    }

    private fun trimToBudgetUnlocked() {
        while (entries.size > maxEntries) {
            entries.removeAt(0)
        }
        var totalBytes = entries.sumOf { it.approximateByteSize() }
        while (entries.size > 1 && totalBytes > maxTotalBytes) {
            val removed = entries.removeAt(0)
            totalBytes -= removed.approximateByteSize()
        }
    }

    private fun LogEntry.approximateByteSize(): Int =
        timestampIso.length + tag.length + message.length + (errorCode?.length ?: 0) + 32
}
