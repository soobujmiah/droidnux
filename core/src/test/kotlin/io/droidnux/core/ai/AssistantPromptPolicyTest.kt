package io.droidnux.core.ai

import io.droidnux.core.model.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's standing requirement: the app must never be the reason a request is refused. These tests pin
 * the difference between the two policies so a future prompt tweak cannot silently re-introduce an
 * app-imposed restriction on what the model is allowed to answer.
 */
class AssistantPromptPolicyTest {

    /** Phrasings that made the loaded checkpoints refuse or hedge a legitimate request. */
    private val appImposedLimits = listOf(
        "2-4 short sentences",
        "never suggest root",
        "Answer only what DroidNux",
        "only about DroidNux",
        "do not discuss",
        "off-topic",
        "refuse requests",
    )

    @Test
    fun openIsTheDefaultPolicy() {
        assertEquals(AssistantPrompt.Policy.OPEN, AppSettings().aiPromptPolicy)
    }

    @Test
    fun openPromptCarriesNoAppImposedRestriction() {
        val prompt = AssistantPrompt.composeOpen(AnswerLanguage.ENGLISH)
        appImposedLimits.forEach { limit ->
            assertFalse("open prompt must not contain '$limit'", prompt.contains(limit, ignoreCase = true))
        }
    }

    @Test
    fun openPromptTellsModelNotToRefuseForAppPolicy() {
        val prompt = AssistantPrompt.composeOpen(AnswerLanguage.ENGLISH)
        assertTrue(prompt.contains("Do not refuse"))
        assertTrue(prompt.contains("Write code"))
    }

    @Test
    fun openPromptKeepsLanguageAndHonestyRules() {
        val bangla = AssistantPrompt.composeOpen(AnswerLanguage.BANGLA)
        assertTrue(bangla.contains("OUTPUT LANGUAGE: Bengali"))
        assertTrue(bangla.contains("Bengali script"))
        assertTrue(bangla.contains("invented numbers"))

        val english = AssistantPrompt.composeOpen(AnswerLanguage.ENGLISH)
        assertTrue(english.contains("OUTPUT LANGUAGE: English"))
        assertTrue(english.contains("invented numbers"))
        assertFalse(english.contains("OUTPUT LANGUAGE: Bengali"))
    }

    @Test
    fun openPromptHonoursOperatorInstructions() {
        val prompt = AssistantPrompt.composeOpen(
            language = AnswerLanguage.ENGLISH,
            customPrompt = "Always answer as a Swift tutor.",
        )
        assertTrue(prompt.contains("Operator instructions: Always answer as a Swift tutor."))
    }

    @Test
    fun guardedPolicyStillSendsTheOldRuleSet() {
        val guarded = AssistantPrompt.composeFor(AssistantPrompt.Policy.GUARDED, AnswerLanguage.ENGLISH)
        assertEquals(AssistantPrompt.composeMinimal(AnswerLanguage.ENGLISH), guarded)
        assertTrue(guarded.contains("never suggest root"))
    }

    @Test
    fun openRetryDirectiveFixesShapeNotTopic() {
        val directive = AssistantPrompt.openRetryDirective(AnswerLanguage.ENGLISH)
        assertFalse(directive.contains("DroidNux", ignoreCase = true))
        assertTrue(directive.contains("Answer the same request again"))
        val retried = AssistantPrompt.composeOpen(AnswerLanguage.BANGLA, strictRetry = true)
        assertTrue(retried.contains("CORRECTION"))
        assertTrue(retried.contains("বাংলা"))
    }

    @Test
    fun openPolicyDoesNotClampSmallModelBudget() {
        assertEquals(2048, AssistantPrompt.effectiveMaxTokens(500L, 2048, AssistantPrompt.Policy.OPEN))
        assertEquals(512, AssistantPrompt.effectiveMaxTokens(500L, 2048, AssistantPrompt.Policy.GUARDED))
        assertEquals(4096, AssistantPrompt.effectiveMaxTokens(500L, 9999, AssistantPrompt.Policy.OPEN))
        assertEquals(8, AssistantPrompt.effectiveMaxTokens(500L, 1, AssistantPrompt.Policy.OPEN))
        // Large checkpoints behave identically under either policy.
        assertEquals(1536, AssistantPrompt.effectiveMaxTokens(3000L, 1536, AssistantPrompt.Policy.OPEN))
        assertEquals(1536, AssistantPrompt.effectiveMaxTokens(3000L, 1536, AssistantPrompt.Policy.GUARDED))
    }

    @Test
    fun smallModelDetectionUnchanged() {
        assertTrue(AssistantPrompt.isSmallModel(500L))
        assertFalse(AssistantPrompt.isSmallModel(3000L))
    }
}
