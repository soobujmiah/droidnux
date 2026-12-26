package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 0.6.0-m5 owner export (E10) contained an answer the guard accepted as "coherent":
 *
 * `iquer horm Bergenplete Reco cá patchifold Holroadcast … stampاع.Identity榠hi.jet sheds …`
 *
 * Twenty word-shaped tokens at ratio 0.70, five writing systems, no sentence. These tests pin the
 * detector that now rejects that shape instead of reporting it as a coherent model.
 */
class ScriptMixTest {

    private val e10Garbage =
        "iquer horm Bergenplete Reco cá patchifold Holroadcast patch done dab Holspoachs stampاع." +
            "Identity榠hi.jet sheds personalized shedchimp cherry sheds Obียง ath fatt"

    @Test
    fun polyglotSaladIsDetected() {
        assertTrue(ScriptMix.isPolyglotSalad(e10Garbage, AnswerLanguage.ENGLISH))
        assertTrue(ScriptMix.scriptsIn(e10Garbage).size >= 3)
        assertTrue(ScriptMix.foreignLetterCount(e10Garbage, AnswerLanguage.ENGLISH) >= 6)
    }

    @Test
    fun englishAnswerWithATechnicalBanglaQuoteIsNotSalad() {
        val text = "DroidNux runs offline. The terminal label reads \"বাংলা\" and nothing leaves the phone."
        assertFalse(ScriptMix.isPolyglotSalad(text, AnswerLanguage.ENGLISH))
        assertEquals(0, ScriptMix.foreignLetterCount(text, AnswerLanguage.ENGLISH))
    }

    @Test
    fun banglaAnswerWithLatinProductNamesIsNotSalad() {
        val text = "DroidNux অ্যাপে Vulkan ও llama.cpp দিয়ে লোকাল মডেল চালানো যায়।"
        assertFalse(ScriptMix.isPolyglotSalad(text, AnswerLanguage.BANGLA))
        assertEquals(0, ScriptMix.foreignLetterCount(text, AnswerLanguage.BANGLA))
    }

    @Test
    fun aCoupleOfCyrillicLettersIsEnoughToCountAsForeign() {
        val text = "The answer is here поп and the rest is English text."
        assertTrue(ScriptMix.foreignLetterCount(text, AnswerLanguage.ENGLISH) >= 3)
        assertFalse(ScriptMix.foreignLetterCount(text, AnswerLanguage.ENGLISH) >= 6)
    }

    @Test
    fun shortFragmentsAreNeverJudgedAsSalad() {
        assertFalse(ScriptMix.isPolyglotSalad("榠hi", AnswerLanguage.ENGLISH))
    }

    @Test
    fun qualityGuardReportsTheE10Shape() {
        val quality = AnswerQualityGuard.evaluate(AnswerLanguage.ENGLISH, e10Garbage)
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.MIXED_SCRIPT_SALAD))
        assertTrue(quality.issues.contains(AnswerIssue.FOREIGN_SCRIPT_CONTAMINATION))
    }

    @Test
    fun earlyAbortTripsOnTheE10ShapeButNotOnARealPrefix() {
        assertTrue(AnswerQualityGuard.shouldAbortEarly(e10Garbage, AnswerLanguage.ENGLISH))
        assertFalse(
            AnswerQualityGuard.shouldAbortEarly(
                "DroidNux runs a terminal and local models on your phone, offline.",
                AnswerLanguage.ENGLISH,
            ),
        )
    }

    @Test
    fun coherenceGuardNoLongerCallsPolyglotJunkCoherent() {
        val verdict = LlmCoherence.evaluate(e10Garbage)
        assertFalse(verdict.coherent)
        assertTrue(verdict.reason!!.contains("mixes"))
    }

    @Test
    fun minimalPromptAsksTheQuestionInsteadOfAdvertisingTheApp() {
        val prompt = AssistantPrompt.composeMinimal(AnswerLanguage.ENGLISH)
        assertFalse(prompt.contains("answer only what DroidNux is or does"))
        assertTrue(prompt.contains("answer the user's actual question"))
        assertTrue(prompt.contains("never invent measurements"))
        assertTrue(prompt.contains("OUTPUT LANGUAGE: English"))
        assertTrue(prompt.contains("root"))
        // ~60 tokens instead of the ~500-token rule book.
        assertTrue(prompt.length < AssistantPrompt.compose(AnswerLanguage.ENGLISH).length / 3)

        val bangla = AssistantPrompt.composeMinimal(AnswerLanguage.BANGLA)
        assertTrue(bangla.contains("বাংলা"))
        assertTrue(bangla.contains("Bengali script"))
    }
}
