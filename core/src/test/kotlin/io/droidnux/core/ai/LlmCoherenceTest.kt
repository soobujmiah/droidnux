package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmCoherenceTest {

    /**
     * Verbatim head of the `ai_answer_language_bangla` excerpt from the owner's E6 export
     * (`0.5.6-m4`, 2026-12-25T15:29Z). It was produced with greedy sampling, so no sampler can be
     * blamed for it: the token distribution itself was corrupt.
     */
    private val e6Garbage =
        "Kardashianbarabarachurchpreciengopreci沽 '\\'قيقओebra脖琐أجر Interviewsผม olduklarıإش监事会qw监事会منهجمنهج监事会esso(uuid Shotgunلعب GREинфекинфекqwunicode赌博<<<<<<hsiإش.loc"

    @Test
    fun realEnglishAnswerIsCoherent() {
        val verdict = LlmCoherence.evaluate(
            "DroidNux runs a terminal, local AI models and benchmarks on your phone, all offline.",
        )
        assertTrue(verdict.coherent)
        assertTrue(verdict.wordCount >= 10)
        assertTrue(verdict.wordLikeRatio > 0.9)
    }

    @Test
    fun realBanglaAnswerIsCoherent() {
        val verdict = LlmCoherence.evaluate("DroidNux একটি ফোনে ছোট পরিসরে টার্মিনাল ও লোকাল মডেল চালায়।")
        assertTrue(verdict.coherent)
    }

    @Test
    fun e6ExcerptAtGreedySamplingIsNotCoherent() {
        val verdict = LlmCoherence.evaluate(e6Garbage)
        assertFalse(verdict.coherent)
        assertNotNull(verdict.reason)
        assertTrue(verdict.wordLikeRatio < LlmCoherence.MIN_WORD_RATIO)
    }

    @Test
    fun aTrailingForeignGlyphIsEnoughToDisqualifyAToken() {
        assertFalse(LlmCoherence.isWordLike("preciengopreci沽"))
        assertFalse(LlmCoherence.isWordLike("olduklarıإش"))
        assertFalse(LlmCoherence.isWordLike("<<<<<<"))
        assertTrue(LlmCoherence.isWordLike("DroidNux,"))
        assertTrue(LlmCoherence.isWordLike("চালায়।"))
    }

    @Test
    fun tooFewWordsMeansNoWordBoundaries() {
        val verdict = LlmCoherence.evaluate("Kardashianbarabarachurchpreciengopreci")
        assertFalse(verdict.coherent)
        assertEquals(1, verdict.wordCount)
        assertTrue(verdict.reason!!.contains("no word boundaries"))
    }

    @Test
    fun emptyOutputIsNotCoherent() {
        assertFalse(LlmCoherence.evaluate("   ").coherent)
    }
}
