package io.droidnux.core.ai

/**
 * Zero-dependency parser splitting assistant Markdown responses into typed blocks.
 * Handles unclosed trailing fences gracefully during live token streaming.
 *
 * E26 extended the original prose/code split with the blockVocabulary models actually
 * emit in long answers — ATX headings, horizontal rules, blockquotes, bullet/ordered
 * lists and pipe tables — so the chat UI can render them professionally instead of
 * showing raw `###` / `---` / `>` markers (owner device screenshot, 2026-12-27).
 */
sealed interface ChatContentBlock {
    data class Prose(val text: String) : ChatContentBlock
    data class Code(val language: String, val code: String, val isClosed: Boolean, val title: String = "") : ChatContentBlock
    data class Heading(val level: Int, val text: String) : ChatContentBlock
    data object Divider : ChatContentBlock
    data class Quote(val text: String) : ChatContentBlock
    data class ListEntry(val text: String, val ordered: Boolean, val number: Int?)
    data class ListItems(val entries: List<ListEntry>) : ChatContentBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : ChatContentBlock
}

object ChatMarkdownParser {
    private val FENCE_REGEX = Regex("^\\s*```\\s*([A-Za-z0-9_+#.-]*)\\s*(.*?)\\s*$")
    private val HEADING_REGEX = Regex("^\\s{0,3}(#{1,6})\\s+(.+?)\\s*$")
    private val DIVIDER_REGEX = Regex("^\\s{0,3}(-{3,}|_{3,}|\\*{3,})\\s*$")
    private val QUOTE_REGEX = Regex("^\\s{0,3}>\\s?(.*)$")
    private val BULLET_REGEX = Regex("^\\s{0,3}[-*+]\\s+(.*)$")
    private val ORDERED_REGEX = Regex("^\\s{0,3}(\\d{1,4})[.)]\\s+(.*)$")
    private val TABLE_SEPARATOR_CELL = Regex("^:?-{1,}:?$")

    fun parse(raw: String): List<ChatContentBlock> {
        if (raw.isEmpty()) return emptyList()
        val lines = raw.split('\n')
        val out = mutableListOf<ChatContentBlock>()
        val proseBuf = StringBuilder()
        val quoteBuf = StringBuilder()
        val listBuf = mutableListOf<ChatContentBlock.ListEntry>()
        val tableLines = mutableListOf<String>()
        var inCode = false
        var codeLang = ""
        var codeTitle = ""
        val codeBuf = StringBuilder()

        fun flushProse() {
            val text = proseBuf.toString().trim('\n')
            if (text.isNotEmpty()) {
                out += ChatContentBlock.Prose(text)
            }
            proseBuf.clear()
        }

        fun flushQuote() {
            val text = quoteBuf.toString().trim('\n')
            if (text.isNotEmpty()) {
                out += ChatContentBlock.Quote(text)
            }
            quoteBuf.clear()
        }

        fun flushList() {
            if (listBuf.isNotEmpty()) {
                out += ChatContentBlock.ListItems(listBuf.toList())
                listBuf.clear()
            }
        }

        fun flushTable() {
            if (tableLines.isEmpty()) return
            val table = parseTable(tableLines)
            if (table != null) {
                out += table
            } else {
                // Not actually a table (missing/invalid separator row): keep the raw
                // lines as prose rather than dropping model output.
                out += ChatContentBlock.Prose(tableLines.joinToString("\n"))
            }
            tableLines.clear()
        }

        fun flushAll() {
            flushProse()
            flushQuote()
            flushList()
            flushTable()
        }

        for (line in lines) {
            val trimmedEnd = line.trimEnd('\r')
            if (inCode) {
                if (trimmedEnd.trim() == "```") {
                    out += ChatContentBlock.Code(
                        language = codeLang,
                        code = codeBuf.toString(),
                        isClosed = true,
                        title = codeTitle,
                    )
                    inCode = false
                    codeLang = ""
                    codeTitle = ""
                    codeBuf.clear()
                } else {
                    if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                    codeBuf.append(trimmedEnd)
                }
                continue
            }

            val fence = FENCE_REGEX.matchEntire(trimmedEnd)
            if (fence != null) {
                flushAll()
                inCode = true
                codeLang = fence.groupValues[1].lowercase()
                codeTitle = fence.groupValues[2].trim().removePrefix(":").trim()
                codeBuf.clear()
                continue
            }

            val heading = HEADING_REGEX.matchEntire(trimmedEnd)
            if (heading != null) {
                flushAll()
                out += ChatContentBlock.Heading(
                    level = heading.groupValues[1].length,
                    text = heading.groupValues[2],
                )
                continue
            }

            if (DIVIDER_REGEX.matches(trimmedEnd)) {
                flushAll()
                out += ChatContentBlock.Divider
                continue
            }

            val quote = QUOTE_REGEX.matchEntire(trimmedEnd)
            if (quote != null) {
                flushProse()
                flushList()
                flushTable()
                if (quoteBuf.isNotEmpty()) quoteBuf.append('\n')
                quoteBuf.append(quote.groupValues[1])
                continue
            }

            val bullet = BULLET_REGEX.matchEntire(trimmedEnd)
            val ordered = if (bullet == null) ORDERED_REGEX.matchEntire(trimmedEnd) else null
            if (bullet != null || ordered != null) {
                flushProse()
                flushQuote()
                flushTable()
                val entry = if (bullet != null) {
                    ChatContentBlock.ListEntry(
                        text = bullet.groupValues[1].trim(),
                        ordered = false,
                        number = null,
                    )
                } else {
                    ChatContentBlock.ListEntry(
                        text = ordered!!.groupValues[2].trim(),
                        ordered = true,
                        number = ordered.groupValues[1].toIntOrNull(),
                    )
                }
                // A bullet run and a numbered run are two distinct lists.
                if (listBuf.isNotEmpty() && listBuf.last().ordered != entry.ordered) flushList()
                listBuf += entry
                continue
            }

            val trimmed = trimmedEnd.trim()
            if (trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2) {
                flushProse()
                flushQuote()
                flushList()
                tableLines += trimmedEnd
                continue
            }

            if (trimmedEnd.isBlank()) {
                flushQuote()
                flushList()
                flushTable()
                if (proseBuf.isNotEmpty()) proseBuf.append('\n')
                continue
            }

            flushQuote()
            flushList()
            flushTable()
            if (proseBuf.isNotEmpty()) proseBuf.append('\n')
            proseBuf.append(trimmedEnd)
        }

        if (inCode) {
            out += ChatContentBlock.Code(
                language = codeLang,
                code = codeBuf.toString(),
                isClosed = false,
                title = codeTitle,
            )
        } else {
            flushAll()
        }
        return out
    }

    private fun splitCells(line: String): List<String> {
        val body = line.trim().removePrefix("|").removeSuffix("|")
        if (body.isBlank()) return emptyList()
        return body.split('|').map { it.trim() }
    }

    private fun parseTable(lines: List<String>): ChatContentBlock.Table? {
        if (lines.size < 2) return null
        val header = splitCells(lines[0])
        if (header.isEmpty()) return null
        val separator = splitCells(lines[1])
        if (separator.isEmpty() || !separator.all { TABLE_SEPARATOR_CELL.matches(it) }) return null
        val rows = lines.drop(2).map { row ->
            val cells = splitCells(row)
            (cells + List(header.size) { "" }).take(header.size)
        }
        return ChatContentBlock.Table(header = header, rows = rows)
    }

    /** Approximate token count (used purely for UI meter when native tokenizer isn't running). */
    fun estimateTokensRough(text: String): Int =
        if (text.isBlank()) 0 else ((text.length + 3) / 4).coerceAtLeast(1)

    /** Human-friendly token count label (e.g., 2048 -> "2K", 524288 -> "512K", 1048576 -> "1M"). */
    fun formatContextLabel(tokens: Int): String = when {
        tokens >= 1_048_576 && tokens % 1_048_576 == 0 -> "${tokens / 1_048_576}M"
        tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
        tokens >= 1_024 && tokens % 1_024 == 0 -> "${tokens / 1_024}K"
        tokens >= 1_000 -> "${String.format(java.util.Locale.US, "%.1f", tokens / 1024f)}K"
        else -> "$tokens"
    }
}
