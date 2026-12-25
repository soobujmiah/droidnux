package io.droidnux.core.ai

import kotlin.math.roundToInt

/** How full the context window is, used to colour the (read-only) chat status caption. */
enum class ChatUsageLevel { NORMAL, WARN, CRITICAL }

/**
 * Pure text helpers for the chat status line.
 *
 * The `0.5.7-m4` chat header carried an interactive "Ctx 8K • Out 1K" pill *and* an Unload button,
 * duplicating the settings button next to the composer. Both controls moved into the settings sheet;
 * the numbers stay visible as a non-interactive caption, so nothing is hidden, but every control now
 * lives in exactly one place.
 */
object ChatStatusText {

    /** e.g. `Ctx 8K · Out 1K`. */
    fun contextAndOutput(contextTokens: Int, maxOutputTokens: Int): String =
        "Ctx ${ChatMarkdownParser.formatContextLabel(contextTokens)} · " +
            "Out ${ChatMarkdownParser.formatContextLabel(maxOutputTokens)}"

    /** e.g. `1684/8192 · 21%`; null when the context size is unknown. */
    fun usage(usedTokens: Int, contextTokens: Int): String? {
        if (contextTokens <= 0) return null
        val used = usedTokens.coerceAtLeast(0)
        val percent = ((used.toDouble() / contextTokens.toDouble()) * 100.0).roundToInt()
        return "$used/$contextTokens · $percent%"
    }

    fun usageLevel(usedTokens: Int, contextTokens: Int): ChatUsageLevel {
        if (contextTokens <= 0) return ChatUsageLevel.NORMAL
        val ratio = usedTokens.toDouble() / contextTokens.toDouble()
        return when {
            ratio >= 0.95 -> ChatUsageLevel.CRITICAL
            ratio >= 0.80 -> ChatUsageLevel.WARN
            else -> ChatUsageLevel.NORMAL
        }
    }
}
