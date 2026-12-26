package io.droidnux.core.ai

import java.util.Locale

/** Verdict of the word-likeness guard applied to real model output. */
data class CoherenceVerdict(
    val coherent: Boolean,
    val wordCount: Int,
    val wordLikeRatio: Double,
    val reason: String?,
)

/**
 * Word-likeness guard for on-device LLM output.
 *
 * The `0.5.6-m4` owner export (E6) contained an answer that was 96 tokens of near-uniform noise
 * (`Kardashianbarabarachurchpreciengopreci沽 '\'قيقओebra脖琐أجر ...`) even though the strict retry
 * ran with greedy sampling. Sampling noise therefore cannot explain it: the next-token
 * distribution itself was wrong. A real answer is made of Latin or Bengali words; corrupt logits
 * look like a soup of scripts without word boundaries.
 *
 * The app runs this guard on the GPU result and, when it fails, on a CPU reference pass, which
 * separates "the checkpoint answers badly" from "the backend returns wrong logits" in one run.
 */
object LlmCoherence {

    const val MIN_WORDS = 4
    const val MIN_WORD_RATIO = 0.6

    fun words(text: String): List<String> = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun isBengali(c: Char): Boolean = c in '\u0980'..'\u09FF'

    private fun isLatin(c: Char): Boolean = (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9')

    private fun isWordChar(c: Char): Boolean = isLatin(c) || isBengali(c)

    /**
     * A token is word-like only when every letter in it belongs to the Latin or Bengali script.
     * One stray CJK/Arabic/Devanagari/Turkish character is enough to disqualify the token, which is
     * exactly what a wrong logits tensor produces.
     */
    fun isWordLike(token: String): Boolean {
        // Trim only punctuation/symbols: a trailing CJK glyph must never be trimmed away, because a
        // single foreign letter is the strongest signal that the logits are corrupt.
        val core = token.trim { !it.isLetterOrDigit() && !isBengali(it) }
        if (core.count { it.isLetter() } < 2) return false
        return core.all { isWordChar(it) }
    }

    fun evaluate(text: String): CoherenceVerdict {
        val tokens = words(text)
        if (tokens.isEmpty()) {
            return CoherenceVerdict(false, 0, 0.0, "empty output")
        }
        val like = tokens.count { isWordLike(it) }
        val ratio = like.toDouble() / tokens.size.toDouble()
        if (tokens.size < MIN_WORDS) {
            return CoherenceVerdict(
                false,
                tokens.size,
                ratio,
                "${text.length} characters produced only ${tokens.size} word(s), so the output has no word boundaries",
            )
        }
        // E10: 20 "words" with ratio 0.70 were reported as coherent while the text was a polyglot salad
        // (Latin fragments + Cyrillic/Arabic/CJK/Thai pieces). Word-shape alone cannot see that; the
        // script mix can, and it is the check that actually matches what the owner saw on screen.
        if (ScriptMix.isPolyglotSalad(text, AnswerLanguage.ENGLISH, minChars = MIN_WORDS)) {
            val scripts = ScriptMix.scriptsIn(text).joinToString("+") { it.name }
            return CoherenceVerdict(
                false,
                tokens.size,
                ratio,
                "output mixes $scripts in one answer, which is babble rather than a sentence",
            )
        }
        if (ratio < MIN_WORD_RATIO) {
            return CoherenceVerdict(
                false,
                tokens.size,
                ratio,
                "only $like of ${tokens.size} tokens are Latin/Bengali words " +
                    "(ratio=${String.format(Locale.US, "%.2f", ratio)})",
            )
        }
        return CoherenceVerdict(true, tokens.size, ratio, null)
    }
}
