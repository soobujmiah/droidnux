package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatStatusTextTest {

    @Test
    fun contextAndOutputAreReadableLabels() {
        assertEquals("Ctx 8K · Out 1K", ChatStatusText.contextAndOutput(8_192, 1_024))
    }

    @Test
    fun usageShowsTokensAndPercent() {
        assertEquals("1684/8192 · 21%", ChatStatusText.usage(1_684, 8_192))
        assertNull(ChatStatusText.usage(1_684, 0))
    }

    @Test
    fun backendLabelsReflectTheRealEngine() {
        // E17/E16: a GPU-loaded model must never be reported as CPU.
        assertEquals(ChatBackend.GPU, ChatStatusText.parseBackendFromSummary("params=1512M; backend=GPU(vulkan,gpuLayers=28,safe)"))
        assertEquals(ChatBackend.CPU, ChatStatusText.parseBackendFromSummary("params=494M; backend=CPU"))
        assertEquals(ChatBackend.CPU, ChatStatusText.parseBackendFromSummary(""))
        assertEquals("GPU", ChatStatusText.runtimeWord(ChatBackend.GPU))
        assertEquals("CPU", ChatStatusText.runtimeWord(ChatBackend.CPU))
        assertEquals("API", ChatStatusText.runtimeWord(ChatBackend.API))
        assertEquals("GPU(vulkan)", ChatStatusText.messageBackendLabel(ChatBackend.GPU))
        assertEquals("API · Groq", ChatStatusText.messageBackendLabel(ChatBackend.API, "Groq"))
        assertEquals("API", ChatStatusText.messageBackendLabel(ChatBackend.API, " "))
    }

    @Test
    fun usageLevelWarnsBeforeTheWindowIsFull() {
        assertEquals(ChatUsageLevel.NORMAL, ChatStatusText.usageLevel(1_684, 8_192))
        assertEquals(ChatUsageLevel.WARN, ChatStatusText.usageLevel(6_800, 8_192))
        assertEquals(ChatUsageLevel.CRITICAL, ChatStatusText.usageLevel(8_000, 8_192))
        assertEquals(ChatUsageLevel.NORMAL, ChatStatusText.usageLevel(10, 0))
    }
}
