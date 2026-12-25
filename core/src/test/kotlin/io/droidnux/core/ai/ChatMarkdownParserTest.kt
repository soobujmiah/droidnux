package io.droidnux.core.ai

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.settings.DefaultSettingsValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMarkdownParserTest {

    @Test
    fun parsesProseAndFencedCodeBlocksCleanly() {
        val sample = """
            Here is a Kotlin helper:
            ```kotlin
            fun greet(name: String) = "Hi ${'$'}name"
            ```
            Call it from `main()`.
        """.trimIndent()

        val blocks = ChatMarkdownParser.parse(sample)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is ChatContentBlock.Prose)
        val code = blocks[1] as ChatContentBlock.Code
        assertEquals("kotlin", code.language)
        assertTrue(code.isClosed)
        assertTrue(code.code.contains("fun greet"))
        assertTrue(blocks[2] is ChatContentBlock.Prose)
    }

    @Test
    fun handlesUnclosedStreamingFenceGracefully() {
        val streaming = "Example:\n```python\nprint('hi')"
        val blocks = ChatMarkdownParser.parse(streaming)
        assertEquals(2, blocks.size)
        val code = blocks[1] as ChatContentBlock.Code
        assertEquals("python", code.language)
        assertFalse(code.isClosed)
        assertEquals("print('hi')", code.code)
    }

    @Test
    fun formatsContextLabelsAndValidatesUpToOneMillion() {
        assertEquals("2K", ChatMarkdownParser.formatContextLabel(2048))
        assertEquals("32K", ChatMarkdownParser.formatContextLabel(32768))
        assertEquals("512K", ChatMarkdownParser.formatContextLabel(524288))
        assertEquals("1M", ChatMarkdownParser.formatContextLabel(1_048_576))

        assertTrue(DefaultSettingsValidator.validateAiContextSize(256) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateAiContextSize(1_048_576) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateAiContextSize(100) is AppResult.Failure)
        assertTrue(DefaultSettingsValidator.validateAiContextSize(2_000_000) is AppResult.Failure)

        assertTrue(DefaultSettingsValidator.validateAiMaxOutputTokens(AppSettings.MAX_AI_MAX_OUTPUT_TOKENS) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateAiMaxOutputTokens(4) is AppResult.Failure)
    }
}
