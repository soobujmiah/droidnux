package io.droidnux.core.logging

import io.droidnux.core.model.Clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactorAndStoreTest {

    @Test
    fun redactor_stripsSensitiveSecretsAndIdentifiers() {
        val sample = buildString {
            append("Authorization: Bearer abc.def.ghi ")
            append("password=supersecret ")
            append("token=\"my-tok-123\" ")
            append("email=user@example.com ")
            append("ghp_1234567890abcdefghij123456 ")
            append("ip=192.168.1.42 ")
            append("loopback=127.0.0.1 ")
            append("imei=123456789012345 ")
            append("uri=content://provider/doc?authToken=xyz")
        }
        val result = LogRedactor.redact(sample)
        assertFalse(result.sanitized.contains("supersecret"))
        assertFalse(result.sanitized.contains("my-tok-123"))
        assertFalse(result.sanitized.contains("user@example.com"))
        assertFalse(result.sanitized.contains("ghp_1234567890abcdefghij123456"))
        assertFalse(result.sanitized.contains("192.168.1.42"))
        assertFalse(result.sanitized.contains("123456789012345"))
        assertFalse(result.sanitized.contains("authToken=xyz"))
        assertTrue(result.sanitized.contains("127.0.0.1"))
        assertTrue(result.appliedRules.containsAll(listOf("bearer_token", "sensitive_kv", "email_address", "github_token", "non_loopback_ipv4", "long_numeric_id", "content_uri_query")))
    }

    @Test
    fun redactor_stripsPemPrivateKeyAndTruncatesLongLines() {
        val pem = "-----BEGIN PRIVATE KEY-----\nMIIEvQIBADANBgkqhkiG9w0BAQ==\n-----END PRIVATE KEY-----"
        val pemResult = LogRedactor.redact(pem)
        assertTrue(pemResult.sanitized.contains("[REDACTED_PRIVATE_KEY]"))
        assertFalse(pemResult.sanitized.contains("MIIEvQIBADAN"))

        val longText = "a".repeat(2000)
        val truncated = LogRedactor.redact(longText)
        assertTrue(truncated.sanitized.endsWith("...[truncated]"))
        assertTrue(truncated.appliedRules.contains("length_truncation"))
    }

    @Test
    fun seedDropsLegacyPrivateDiagnosticsAndPersistsSanitizedRestores() {
        var persisted: List<LogEntry> = emptyList()
        val store = BoundedLogStore(
            initialMaxEntries = 50,
            clock = Clock { 1_000L },
            onPersist = { persisted = it },
        )
        val legacy = LogEntry(
            timestampIso = "2026-12-26T00:00:00Z",
            level = LogLevel.INFO,
            tag = "ai-llm",
            message = "Pipeline prompt=\"private-canary\" firstTokens=[1:\"secret-piece\"] topLogits=[2:\"piece\"@0.5]",
        )
        val ordinary = LogEntry(
            timestampIso = "2026-12-26T00:00:01Z",
            level = LogLevel.INFO,
            tag = "test",
            message = "ordinary token=secret-value",
        )

        store.seed(listOf(legacy, ordinary))

        val restored = store.snapshot()
        assertEquals(1, restored.size)
        assertFalse(restored.single().message.contains("private-canary"))
        assertFalse(restored.single().message.contains("secret-piece"))
        assertFalse(restored.single().message.contains("secret-value"))
        assertTrue(restored.single().redacted)
        assertTrue(persisted.none { it.message.contains("private-canary") || it.message.contains("secret-piece") })
        assertTrue(store.appliedRedactionRules().contains("legacy_private_diagnostic_removed"))
    }

    @Test
    fun boundedLogStore_filtersEnforcesLimitsAndClears() {
        var persistCalls = 0
        val store = BoundedLogStore(
            initialMaxEntries = 50,
            maxTotalBytes = 1024,
            clock = Clock { 1_000L },
            onPersist = { persistCalls++ },
        )
        repeat(60) { idx ->
            val level = if (idx % 10 == 0) LogLevel.ERROR else LogLevel.INFO
            store.append(level, "test", "entry #$idx token=secret$idx", errorCode = if (level == LogLevel.ERROR) "E_$idx" else null)
        }
        val all = store.snapshot()
        assertTrue(all.size <= 50)
        assertTrue(all.none { it.message.contains("secret") })
        assertTrue(store.snapshot(LogLevel.ERROR).all { it.level == LogLevel.ERROR })
        assertTrue(persistCalls > 0)

        store.clear()
        assertTrue(store.snapshot().isEmpty())
    }
}
