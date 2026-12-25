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
    fun usageLevelWarnsBeforeTheWindowIsFull() {
        assertEquals(ChatUsageLevel.NORMAL, ChatStatusText.usageLevel(1_684, 8_192))
        assertEquals(ChatUsageLevel.WARN, ChatStatusText.usageLevel(6_800, 8_192))
        assertEquals(ChatUsageLevel.CRITICAL, ChatStatusText.usageLevel(8_000, 8_192))
        assertEquals(ChatUsageLevel.NORMAL, ChatStatusText.usageLevel(10, 0))
    }
}
