package io.droidnux.core.ai

import kotlin.math.roundToInt

/** How full the context window is, used to colour the (read-only) chat status caption. */
enum class ChatUsageLevel { NORMAL, WARN, CRITICAL }

/**
 * Which engine actually produced (or will produce) the chat answer. The E16 report showed the
 * header stuck on "READY • CPU" while a model was loaded on ggml-vulkan, because the badge text
 * was a hard-coded CPU string. The badge now derives from the real backend of the loaded handle.
 */
enum class ChatBackend { CPU, GPU, API }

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

    /** Short runtime word for badges: `CPU`, `GPU` or `API`. */
    fun runtimeWord(backend: ChatBackend): String = when (backend) {
        ChatBackend.CPU -> "CPU"
        ChatBackend.GPU -> "GPU"
        ChatBackend.API -> "API"
    }

    /**
     * Recovers the backend from a native load summary (`backend=GPU(vulkan,gpuLayers=28)` /
     * `backend=CPU`). Used as a fallback when the structured load result is unavailable.
     */
    fun parseBackendFromSummary(summary: String): ChatBackend {
        val marker = "backend="
        val at = summary.indexOf(marker, ignoreCase = true)
        if (at < 0) return ChatBackend.CPU
        val tail = summary.substring(at + marker.length)
        return if (tail.startsWith("GPU", ignoreCase = true)) ChatBackend.GPU else ChatBackend.CPU
    }

    /** Per-message backend caption, e.g. `GPU(vulkan)`, `CPU`, `API · Groq`. */
    fun messageBackendLabel(backend: ChatBackend, apiProviderLabel: String? = null): String =
        when (backend) {
            ChatBackend.CPU -> "CPU"
            ChatBackend.GPU -> "GPU(vulkan)"
            ChatBackend.API -> {
                val provider = apiProviderLabel?.trim().orEmpty()
                if (provider.isEmpty()) "API" else "API · $provider"
            }
        }
}
