package io.droidnux.core.ai

/**
 * Zero-dependency parser splitting assistant Markdown responses into prose and fenced code blocks.
 * Handles unclosed trailing fences gracefully during live token streaming.
 */
sealed interface ChatContentBlock {
    data class Prose(val text: String) : ChatContentBlock
    data class Code(val language: String, val code: String, val isClosed: Boolean) : ChatContentBlock
}

object ChatMarkdownParser {
    private val FENCE_REGEX = Regex("^\\s*```\\s*([A-Za-z0-9_+#.-]*)\\s*$")

    fun parse(raw: String): List<ChatContentBlock> {
        if (raw.isEmpty()) return emptyList()
        val lines = raw.split('\n')
        val out = mutableListOf<ChatContentBlock>()
        val proseBuf = StringBuilder()
        val codeBuf = StringBuilder()
        var inCode = false
        var codeLang = ""

        fun flushProse() {
            val text = proseBuf.toString().trim('\n')
            if (text.isNotEmpty()) {
                out += ChatContentBlock.Prose(text)
            }
            proseBuf.clear()
        }

        for (line in lines) {
            val trimmedEnd = line.trimEnd('\r')
            if (!inCode) {
                val m = FENCE_REGEX.matchEntire(trimmedEnd)
                if (m != null) {
                    flushProse()
                    inCode = true
                    codeLang = m.groupValues[1].lowercase()
                    codeBuf.clear()
                } else {
                    if (proseBuf.isNotEmpty()) proseBuf.append('\n')
                    proseBuf.append(trimmedEnd)
                }
            } else {
                if (trimmedEnd.trim() == "```") {
                    out += ChatContentBlock.Code(
                        language = codeLang,
                        code = codeBuf.toString(),
                        isClosed = true,
                    )
                    inCode = false
                    codeLang = ""
                    codeBuf.clear()
                } else {
                    if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                    codeBuf.append(trimmedEnd)
                }
            }
        }

        if (inCode) {
            out += ChatContentBlock.Code(
                language = codeLang,
                code = codeBuf.toString(),
                isClosed = false,
            )
        } else {
            flushProse()
        }
        return out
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
