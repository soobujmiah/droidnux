package io.droidnux.core.terminal

/**
 * Input synchronization mode for DroidNux's native terminal.
 *
 * - [LINE_IME_SAFE]: Default mode. Keeps the user's draft inside an IME-safe buffer, renders
 *   every character (including active Bangla/Indic composing syllables) LIVE right after the
 *   shell cursor inside the terminal viewport, and submits atomically once on Enter — zero
 *   double echo, full soft-keyboard Backspace & composition safety.
 * - [LIVE_PTY]: Streams committed UTF-8 keystrokes straight to the PTY master fd as they are
 *   typed (with Backspace mapped to DEL 0x7F and Enter mapped to CR 0x0D). Active IME composing
 *   text is held back until committed so multi-step conjuncts never corrupt the PTY stream.
 *   Committed characters are NOT duplicated as a draft overlay because the PTY echoes them once.
 */
enum class TerminalInputMode {
    LINE_IME_SAFE,
    LIVE_PTY,
}

data class LivePtyTransition(
    val nextCommittedText: String,
    val bytesToSend: ByteArray,
    val consumedCtrl: Boolean,
    val consumedAlt: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LivePtyTransition) return false
        return nextCommittedText == other.nextCommittedText &&
            bytesToSend.contentEquals(other.bytesToSend) &&
            consumedCtrl == other.consumedCtrl &&
            consumedAlt == other.consumedAlt
    }

    override fun hashCode(): Int {
        var result = nextCommittedText.hashCode()
        result = 31 * result + bytesToSend.contentHashCode()
        result = 31 * result + consumedCtrl.hashCode()
        result = 31 * result + consumedAlt.hashCode()
        return result
    }
}

/**
 * Pure-Kotlin input diff, IME composition guard, viewport draft helper, and duplicate-submit
 * guard backing TERM-01 live terminal typing. Zero Android imports for deterministic JVM tests.
 */
object TerminalInputController {

    const val ASCII_DEL: Byte = 0x7F
    const val ASCII_ESC: Byte = 0x1B
    const val ASCII_CR: Byte = 0x0D

    /**
     * Computes the exact byte delta to send to a live PTY for a text-field update.
     *
     * Guarantees:
     * - While [composingText] is active (e.g. Bangla/Indic syllable composition), zero bytes are
     *   emitted and [previousCommitted] is preserved unchanged.
     * - Identical committed text emits zero bytes (prevents double echo on duplicate IME events).
     * - Deleted Unicode code points emit one ASCII DEL (0x7F) each (no split UTF-16 surrogates).
     * - Sticky Ctrl/Alt modifiers apply to newly committed text and report consumption.
     */
    fun computeLivePtyDelta(
        previousCommitted: String,
        fullText: String,
        compositionStart: Int?,
        compositionEnd: Int?,
        ctrlActive: Boolean,
        altActive: Boolean,
    ): LivePtyTransition {
        val committedText = if (compositionStart != null && compositionEnd != null &&
            compositionStart in 0..fullText.length && compositionEnd in compositionStart..fullText.length &&
            compositionStart < compositionEnd
        ) {
            fullText.removeRange(compositionStart, compositionEnd)
        } else {
            fullText
        }

        if (committedText == previousCommitted) {
            return LivePtyTransition(
                nextCommittedText = previousCommitted,
                bytesToSend = ByteArray(0),
                consumedCtrl = false,
                consumedAlt = false,
            )
        }

        val lcp = longestCommonCodePointPrefixIndex(previousCommitted, committedText)
        val removed = previousCommitted.substring(lcp)
        val added = committedText.substring(lcp)
        val deletedCodePoints = removed.codePointCount(0, removed.length)

        val out = mutableListOf<Byte>()
        repeat(deletedCodePoints) {
            out.add(ASCII_DEL)
        }

        var consumedCtrl = false
        var consumedAlt = false
        if (added.isNotEmpty()) {
            when {
                ctrlActive && added.length == 1 && added[0].uppercaseChar() in '@'..'_' -> {
                    out.add((added[0].uppercaseChar().code - 64).toByte())
                    consumedCtrl = true
                }
                altActive -> {
                    out.add(ASCII_ESC)
                    added.toByteArray(Charsets.UTF_8).forEach { out.add(it) }
                    consumedAlt = true
                }
                else -> {
                    added.toByteArray(Charsets.UTF_8).forEach { out.add(it) }
                }
            }
        }

        return LivePtyTransition(
            nextCommittedText = committedText,
            bytesToSend = out.toByteArray(),
            consumedCtrl = consumedCtrl,
            consumedAlt = consumedAlt,
        )
    }

    /**
     * Returns the exact uncommitted text to display at the terminal viewport cursor:
     * - In [TerminalInputMode.LINE_IME_SAFE], returns the full draft (incl. composing text).
     * - In [TerminalInputMode.LIVE_PTY], returns ONLY the active IME composing slice so
     *   committed characters echoed by the PTY are never rendered twice.
     */
    fun viewportDraftOverlay(
        mode: TerminalInputMode,
        fullText: String,
        compositionStart: Int?,
        compositionEnd: Int?,
    ): String {
        return when (mode) {
            TerminalInputMode.LINE_IME_SAFE -> fullText
            TerminalInputMode.LIVE_PTY -> {
                if (compositionStart != null && compositionEnd != null &&
                    compositionStart in 0..fullText.length && compositionEnd in compositionStart..fullText.length &&
                    compositionStart < compositionEnd
                ) {
                    fullText.substring(compositionStart, compositionEnd)
                } else {
                    ""
                }
            }
        }
    }

    /**
     * Computes trailing spaces needed after a row's rendered text so draft input starts at the
     * shell's actual cursor column (e.g. preserving the space after `$ `).
     */
    fun cursorSpacer(renderedLength: Int, cursorCol: Int): String {
        val gap = (cursorCol - renderedLength).coerceIn(0, 16)
        return if (gap > 0) " ".repeat(gap) else ""
    }

    /**
     * Simple monotonic guard preventing rapid double-Enter / dual IME+KeyEvent submissions.
     */
    class SubmitDedupeGuard(private val minWindowMillis: Long = 120L) {
        private var lastSubmitMillis: Long = -1L
        private var lastPayload: String = ""

        fun shouldAllow(payload: String, nowMillis: Long): Boolean {
            val withinWindow = lastSubmitMillis >= 0L && (nowMillis - lastSubmitMillis) < minWindowMillis
            if (withinWindow && (payload == lastPayload || payload.isEmpty())) {
                return false
            }
            lastSubmitMillis = nowMillis
            lastPayload = payload
            return true
        }
    }

    private fun longestCommonCodePointPrefixIndex(a: String, b: String): Int {
        var i = 0
        val minLen = minOf(a.length, b.length)
        while (i < minLen) {
            val cpA = a.codePointAt(i)
            val cpB = b.codePointAt(i)
            if (cpA != cpB) break
            i += Character.charCount(cpA)
        }
        return i
    }
}
