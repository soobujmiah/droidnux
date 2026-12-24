package io.droidnux.core.diagnostics

import io.droidnux.core.ai.GgufHeaderParser
import io.droidnux.core.ai.GgufModelCategory
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.settings.DefaultSettingsValidator
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTestAndModelQuotaTest {

    @Test
    fun selfTestReportFormatterCountsAndRoundTripsJson() {
        val steps = listOf(
            SelfTestStepResult("ws", "Workspace R/W", "storage", SelfTestStatus.PASS, 12, "ok"),
            SelfTestStepResult("gpu", "Vulkan GPU", "compute", SelfTestStatus.WARN, 40, "fallback used", detail = "synthetic"),
            SelfTestStepResult("llm", "LLM Chat", "ai", SelfTestStatus.SKIPPED, 1, "no LLM imported"),
            SelfTestStepResult("sec", "Policy Suite", "security", SelfTestStatus.FAIL, 4, "mismatch"),
        )
        val report = SelfTestReportFormatter.buildReport(
            runId = "st-001",
            generatedAtIso = "2026-12-24T22:00:00Z",
            appVersionName = "0.5.0-m4",
            appVersionCode = 9,
            sourceCommit = "abcdef1234567890",
            deviceSummary = "Xiaomi 25053RT47C",
            androidApi = 36,
            totalDurationMs = 57,
            steps = steps,
            redactedNotes = listOf("Zero INTERNET verified"),
        )
        assertEquals(1, report.passedCount)
        assertEquals(1, report.warnCount)
        assertEquals(1, report.failedCount)
        assertEquals(1, report.skippedCount)
        assertEquals(SelfTestStatus.FAIL, report.overallStatus)

        val text = SelfTestReportFormatter.toPlainText(report)
        assertTrue(text.contains("[PASS] Workspace R/W"))
        assertTrue(text.contains("[WARN] Vulkan GPU"))
        assertTrue(text.contains("[SKIP] LLM Chat"))
        assertTrue(text.contains("[FAIL] Policy Suite"))
        assertTrue(text.contains("schema v1"))

        val jsonStr = SelfTestReportFormatter.toJson(report)
        assertTrue(jsonStr.contains("\"schema_version\": 1"))
        val decoded = SelfTestReportFormatter.fromJson(jsonStr)
        assertEquals(report, decoded)
    }

    @Test
    fun ggufKvParserClassifiesLlmDiffusionAndHandlesBoundsSafely() {
        val llmBytes = buildGgufWithStrings(
            version = 3,
            tensorCount = 290,
            kvPairs = listOf(
                "general.architecture" to "qwen2",
                "general.name" to "Qwen2.5-0.5B-Instruct",
            ),
        )
        val llmRes = GgufHeaderParser.inspect(llmBytes, "qwen2.5-0.5b-instruct-q4_k_m.gguf")
        assertTrue(llmRes is AppResult.Success)
        val llmMeta = (llmRes as AppResult.Success).value
        assertEquals("qwen2", llmMeta.architecture)
        assertEquals("Qwen2.5-0.5B-Instruct", llmMeta.modelName)
        assertEquals(GgufModelCategory.LLM, llmMeta.category)
        assertTrue(llmMeta.isLlamaLoadable)

        val sdBytes = buildGgufWithStrings(version = 3, tensorCount = 1131, kvPairs = emptyList())
        val sdRes = GgufHeaderParser.inspect(sdBytes, "stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf")
        assertTrue(sdRes is AppResult.Success)
        val sdMeta = (sdRes as AppResult.Success).value
        assertEquals(GgufModelCategory.DIFFUSION_SD, sdMeta.category)
        assertFalse(sdMeta.isLlamaLoadable)

        val evil = ByteArrayOutputStream().apply {
            write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
            val b = ByteBuffer.allocate(20 + 8).order(ByteOrder.LITTLE_ENDIAN)
            b.putInt(3).putLong(10).putLong(1).putLong(Long.MAX_VALUE)
            write(b.array())
        }.toByteArray()
        val evilRes = GgufHeaderParser.inspect(evil, "evil.gguf")
        assertTrue(evilRes is AppResult.Success)
        val evilMeta = (evilRes as AppResult.Success).value
        assertEquals(null, evilMeta.architecture)
        assertEquals(GgufModelCategory.UNKNOWN, evilMeta.category)
    }

    @Test
    fun separateModelQuotaDefaultsHigherThanWorkspaceAndValidates() {
        assertEquals(512L, AppSettings.DEFAULT_WORKSPACE_QUOTA_MB)
        assertEquals(4096L, AppSettings.DEFAULT_MODEL_QUOTA_MB)
        assertTrue(DefaultSettingsValidator.validateModelQuotaMb(0L) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateModelQuotaMb(8192L) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateModelQuotaMb(64L) is AppResult.Failure)
        val autoBytes = AppSettings.resolveModelQuotaBytes(0L, 10L * 1024L * 1024L * 1024L)
        assertEquals(10L * 1024L * 1024L * 1024L - AppSettings.AUTO_MODEL_QUOTA_RESERVE_BYTES, autoBytes)
    }

    private fun buildGgufWithStrings(version: Int, tensorCount: Long, kvPairs: List<Pair<String, String>>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
        val hdr = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        hdr.putInt(version).putLong(tensorCount).putLong(kvPairs.size.toLong())
        out.write(hdr.array())
        for ((k, v) in kvPairs) {
            writeGgufString(out, k)
            val t = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(8)
            out.write(t.array())
            writeGgufString(out, v)
        }
        return out.toByteArray()
    }

    private fun writeGgufString(out: ByteArrayOutputStream, s: String) {
        val bytes = s.toByteArray(Charsets.UTF_8)
        val len = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(bytes.size.toLong())
        out.write(len.array())
        out.write(bytes)
    }
}
