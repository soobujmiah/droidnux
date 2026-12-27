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

    // E26: the block vocabulary long answers actually contain (owner screenshot showed
    // raw ###, --- and > markers reaching the screen).
    @Test
    fun parsesHeadingsDividersQuotesAndLists() {
        val sample = """
            Intro line.
            ### হারানো পরিবার
            ---
            > quoted line one
            > quoted line two
            - first bullet
            - second bullet
            1. first step
            2. second step
            Closing prose.
        """.trimIndent()

        val blocks = ChatMarkdownParser.parse(sample)
        val heading = blocks.filterIsInstance<ChatContentBlock.Heading>().single()
        assertEquals(3, heading.level)
        assertEquals("হারানো পরিবার", heading.text)
        assertEquals(1, blocks.count { it is ChatContentBlock.Divider })
        val quote = blocks.filterIsInstance<ChatContentBlock.Quote>().single()
        assertEquals("quoted line one\nquoted line two", quote.text)
        val lists = blocks.filterIsInstance<ChatContentBlock.ListItems>()
        assertEquals(2, lists.size)
        assertEquals(listOf("first bullet", "second bullet"), lists[0].entries.map { it.text })
        assertFalse(lists[0].entries[0].ordered)
        assertEquals(listOf(1, 2), lists[1].entries.map { it.number })
        assertTrue(lists[1].entries.all { it.ordered })
        assertEquals("Closing prose.", (blocks.last() as ChatContentBlock.Prose).text)
    }

    @Test
    fun parsesPipeTablesAndFallsBackToProseWithoutSeparator() {
        val table = """
            | Name | Value |
            | :--- | ---: |
            | Ctx  | 8K     |
            | Out  | 1K     |
        """.trimIndent()
        val blocks = ChatMarkdownParser.parse(table)
        val parsed = blocks.filterIsInstance<ChatContentBlock.Table>().single()
        assertEquals(listOf("Name", "Value"), parsed.header)
        assertEquals(listOf(listOf("Ctx", "8K"), listOf("Out", "1K")), parsed.rows)

        val notTable = ChatMarkdownParser.parse("| just | pipes |\nplain follow-up")
        assertTrue(notTable.none { it is ChatContentBlock.Table })
        assertTrue(notTable.any { it is ChatContentBlock.Prose })
    }

    @Test
    fun flushesStreamingQuoteAndListAtEnd() {
        val blocks = ChatMarkdownParser.parse("Lead:\n> still streaming\n- dangling item")
        assertTrue(blocks.any { it is ChatContentBlock.Quote })
        assertTrue(blocks.any { it is ChatContentBlock.ListItems })
    }

    @Test
    fun fencedCodeCarriesOptionalFileTitle() {
        val titled = ChatMarkdownParser.parse("```kotlin:Main.kt\nfun x() {}\n```")
        val code = titled.single() as ChatContentBlock.Code
        assertEquals("kotlin", code.language)
        assertEquals("Main.kt", code.title)
        assertTrue(code.isClosed)

        val spaced = ChatMarkdownParser.parse("```python tools/run.py\nprint(1)\n```")
        val code2 = spaced.single() as ChatContentBlock.Code
        assertEquals("python", code2.language)
        assertEquals("tools/run.py", code2.title)
    }

    @Test
    fun shortDividerInsideProseDoesNotSwallowText() {
        val blocks = ChatMarkdownParser.parse("alpha\n\n---\n\nbeta")
        assertEquals("alpha", (blocks[0] as ChatContentBlock.Prose).text)
        assertEquals("beta", (blocks.last() as ChatContentBlock.Prose).text)
    }
}
