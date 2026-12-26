package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantPromptTest {

    @Test
    fun banglaPromptDemandsBengaliScript() {
        val prompt = AssistantPrompt.compose(AnswerLanguage.BANGLA)
        assertTrue(prompt.contains("OUTPUT LANGUAGE: Bengali"))
        assertTrue(prompt.contains("Bengali script"))
        assertTrue(prompt.contains("Never output Chinese"))
        assertTrue(prompt.contains("romanize"))
        assertTrue(prompt.contains("DroidNux"))
        // E17: default capabilities = online opt-in OFF, and the prompt must say so honestly.
        assertTrue(prompt.contains("online-features opt-in is off"))
    }

    @Test
    fun englishPromptForbidsFabricationAndDrift() {
        val prompt = AssistantPrompt.compose(AnswerLanguage.ENGLISH)
        assertTrue(prompt.contains("OUTPUT LANGUAGE: English"))
        assertTrue(prompt.contains("Never invent benchmark numbers"))
        assertTrue(prompt.contains("GPU LLM offload"))
        assertTrue(prompt.contains("do not know") || prompt.contains("not certain"))
        assertFalse(prompt.contains("Never output Chinese"))
    }

    @Test
    fun capabilitiesDecideWhetherGpuOffloadIsDeniedOrDescribed() {
        val cpuOnly = AssistantPrompt.compose(AnswerLanguage.ENGLISH)
        assertTrue(cpuOnly.contains("does NOT currently provide"))
        assertTrue(cpuOnly.contains("GPU LLM offload"))

        val bundled = AssistantPrompt.compose(
            AnswerLanguage.ENGLISH,
            capabilities = AssistantPrompt.AssistantCapabilities(gpuLlmOffloadBundled = true),
        )
        assertFalse(bundled.contains("GPU LLM offload"))
        assertTrue(bundled.contains("bundles ggml-vulkan GPU offload"))

        val active = AssistantPrompt.compose(
            AnswerLanguage.ENGLISH,
            capabilities = AssistantPrompt.AssistantCapabilities(
                gpuLlmOffloadBundled = true,
                gpuLlmOffloadActive = true,
            ),
        )
        assertTrue(active.contains("GPU offload active in this session"))
        assertFalse(active.contains("on the CPU only"))
    }

    @Test
    fun customInstructionsAreAppendedAfterTheSafetyRules() {
        val prompt = AssistantPrompt.compose(
            language = AnswerLanguage.ENGLISH,
            customPrompt = "Always answer as a terse engineer.",
        )
        val safetyIndex = prompt.indexOf("Never invent benchmark numbers")
        val customIndex = prompt.indexOf("Always answer as a terse engineer.")
        assertTrue(customIndex > 0)
        assertTrue("safety rules must stay above the override", safetyIndex in 0 until customIndex)
        assertTrue(prompt.contains("do not conflict with the rules above"))
    }

    @Test
    fun blankCustomInstructionsAddNothing() {
        val withBlank = AssistantPrompt.compose(AnswerLanguage.ENGLISH, customPrompt = "   ")
        val without = AssistantPrompt.compose(AnswerLanguage.ENGLISH)
        assertEquals(without, withBlank)
    }

    @Test
    fun strictRetryDirectiveTargetsTheLanguageFailure() {
        val bangla = AssistantPrompt.strictRetryDirective(AnswerLanguage.BANGLA)
        val english = AssistantPrompt.strictRetryDirective(AnswerLanguage.ENGLISH)
        assertTrue(bangla.contains("Bengali"))
        assertTrue(english.contains("English"))
        val composed = AssistantPrompt.compose(AnswerLanguage.BANGLA, strictRetry = true)
        assertTrue(composed.contains(bangla))
    }

    @Test
    fun banglaSamplingIsClamped() {
        assertEquals(
            AssistantPrompt.BANGLA_MAX_TEMPERATURE,
            AssistantPrompt.effectiveTemperature(AnswerLanguage.BANGLA, 0.9f),
            0f,
        )
        assertEquals(0.0f, AssistantPrompt.effectiveTemperature(AnswerLanguage.BANGLA, -1.0f), 0f)
        assertEquals(0.9f, AssistantPrompt.effectiveTemperature(AnswerLanguage.ENGLISH, 0.9f), 0f)
    }

    @Test
    fun banglaPromptsAreDetected() {
        val decision = ScriptDetection.detectPromptLanguage("ড্রয়েডনাক্সে জিপিইউ দিয়ে মডেল চালানো যায়?")
        assertEquals(AnswerLanguage.BANGLA, decision.language)
        assertEquals(LanguageSource.DETECTED_FROM_PROMPT, decision.source)
        assertTrue(decision.bengaliCharCount >= 3)
    }

    @Test
    fun englishPromptsStayEnglish() {
        assertEquals(
            AnswerLanguage.ENGLISH,
            ScriptDetection.detectPromptLanguage("How do I run a local model on this device?").language,
        )
    }

    @Test
    fun aSingleStrayBanglaCharacterDoesNotSwitchLanguage() {
        val decision = ScriptDetection.detectPromptLanguage("Set the variable named ক in config")
        assertEquals(AnswerLanguage.ENGLISH, decision.language)
    }

    @Test
    fun goodBanglaAnswerPassesTheGuard() {
        val quality = AnswerQualityGuard.evaluate(
            AnswerLanguage.BANGLA,
            "ড্রয়েডনাক্স হলো একটি অফলাইন অ্যান্ড্রয়েড অ্যাপ। এটি টার্মিনাল ও লোকাল এআই চালায়।",
        )
        assertTrue(quality.ok)
        assertTrue(quality.issues.isEmpty())
    }

    @Test
    fun englishAnswerToABanglaQuestionIsRejected() {
        val quality = AnswerQualityGuard.evaluate(
            AnswerLanguage.BANGLA,
            "DroidNux is an offline Android app with a terminal.",
        )
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.LANGUAGE_MISMATCH))
    }

    @Test
    fun cjkContaminationIsFlagged() {
        val quality = AnswerQualityGuard.evaluate(
            AnswerLanguage.BANGLA,
            "ড্রয়েডনাক্স একটি অ্যাপ, তবে আমি 這個 চালাতে পারি না।",
        )
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.FOREIGN_SCRIPT_CONTAMINATION))
    }

    @Test
    fun repetitionLoopsAreFlagged() {
        val loop = List(6) { "the same eight token phrase repeats again and again" }.joinToString(" ")
        val quality = AnswerQualityGuard.evaluate(AnswerLanguage.ENGLISH, loop)
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.DEGENERATE_REPETITION))
    }

    @Test
    fun emptyAnswersAreRejected() {
        val quality = AnswerQualityGuard.evaluate(AnswerLanguage.ENGLISH, "   ")
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.EMPTY_RESPONSE))
        assertEquals("ok", AnswerQuality.PASS.detail)
    }
}

class GpuOffloadGuardTest {

    private fun guard(store: GpuLatchStore, clock: () -> Long = { 1_700_000_000_000L }) =
        GpuOffloadGuard(store = store, clockMillis = clock)

    @Test
    fun unbundledBackendIsReportedAsNotBundled() {
        val decision = guard(InMemoryGpuLatchStore()).evaluate(
            userOptIn = true,
            backendBundled = false,
            runtimeSupportsGpuOffload = false,
        )
        assertEquals(GpuGuardState.BACKEND_NOT_BUNDLED, decision.state)
        assertFalse(decision.allowed)
        assertTrue(decision.reason.contains("not compiled"))
    }

    @Test
    fun userOptOutKeepsOffloadDisabled() {
        val decision = guard(InMemoryGpuLatchStore()).evaluate(
            userOptIn = false,
            backendBundled = true,
            runtimeSupportsGpuOffload = true,
        )
        assertEquals(GpuGuardState.DISABLED_BY_USER, decision.state)
        assertFalse(decision.allowed)
    }

    @Test
    fun bundledBackendWithOptInIsAllowed() {
        val decision = guard(InMemoryGpuLatchStore()).evaluate(
            userOptIn = true,
            backendBundled = true,
            runtimeSupportsGpuOffload = true,
        )
        assertEquals(GpuGuardState.ALLOWED, decision.state)
        assertTrue(decision.allowed)
    }

    @Test
    fun leftoverInFlightMarkerMeansPreviousCrash() {
        val store = InMemoryGpuLatchStore(
            GpuLatchCodec.encode(GpuLatchCodec.STATE_IN_FLIGHT, 1_700_000_000_000L, "load"),
        )
        val decision = guard(store).evaluate(
            userOptIn = true,
            backendBundled = true,
            runtimeSupportsGpuOffload = true,
        )
        assertEquals(GpuGuardState.TRIPPED_PREVIOUS_CRASH, decision.state)
        assertFalse(decision.allowed)
    }

    @Test
    fun healthySessionClearsTheLatch() {
        val store = InMemoryGpuLatchStore()
        val guard = guard(store)
        guard.onAttemptStarted()
        assertFalse(guard.evaluate(true, true, true).allowed)
        guard.onSessionHealthy()
        assertTrue(guard.evaluate(true, true, true).allowed)
    }

    @Test
    fun hardFailureLatchesAndResetAllowsRetry() {
        val guard = guard(InMemoryGpuLatchStore())
        guard.onAttemptFailed("VK_ERROR_DEVICE_LOST during decode")
        val latched = guard.evaluate(true, true, true)
        assertEquals(GpuGuardState.TRIPPED_PREVIOUS_FAILURE, latched.state)
        assertTrue(latched.reason.contains("VK_ERROR_DEVICE_LOST"))
        guard.resetLatch()
        assertTrue(guard.evaluate(true, true, true).allowed)
    }

    @Test
    fun markerRoundTripsThroughTheCodec() {
        val encoded = GpuLatchCodec.encode("IN_FLIGHT", 123L, "gpu-offload-model-load")
        val decoded = GpuLatchCodec.decode(encoded)!!
        assertEquals("IN_FLIGHT", decoded.state)
        assertEquals(123L, decoded.timestampEpochMs)
        assertEquals("gpu-offload-model-load", decoded.reason)
        assertNull(GpuLatchCodec.decode(""))
        assertNull(GpuLatchCodec.decode(null))
    }

    @Test
    fun `compact prompt is much shorter than the full prompt and keeps the language rule`() {
        val full = AssistantPrompt.compose(AnswerLanguage.BANGLA)
        val compact = AssistantPrompt.composeCompact(AnswerLanguage.BANGLA)
        assertTrue(compact.length * 3 < full.length)
        assertTrue(compact.contains("বাংলা"))
        assertTrue(compact.contains("Never output Chinese"))
        assertFalse(compact.contains("Rules you must follow"))
    }

    /** E9 burned 13-26 s to emit 512 tokens of token salad; the streaming probe must cut that short. */
    @Test
    fun `streaming probe aborts early on foreign script but not on a healthy prefix`() {
        assertFalse(AnswerQualityGuard.shouldAbortEarly("অর্ধেক উত্তর"))
        // A healthy prefix of the same length must not trip the probe.
        assertFalse(AnswerQualityGuard.shouldAbortEarly("Here is the answer to your question."))
        val cjk = "Here is the answer " + "\u4F60\u597D\u4E16\u754C".repeat(6)
        assertTrue(AnswerQualityGuard.shouldAbortEarly(cjk))
        val loop = ("the model keeps repeating this same eight token phrase ").repeat(4)
        assertTrue(AnswerQualityGuard.shouldAbortEarly(loop))
        // Short fragments are never judged: a two-word prefix is not evidence of anything.
        assertFalse(AnswerQualityGuard.shouldAbortEarly("\u4F60\u597D"))
    }

    @Test
    fun `quality guard still rejects the e9 failure shape`() {
        val salad = "\u4F60\u597D\u4E16\u754C answer tokens here"
        val quality = AnswerQualityGuard.evaluate(AnswerLanguage.ENGLISH, salad)
        assertFalse(quality.ok)
        assertTrue(quality.issues.contains(AnswerIssue.FOREIGN_SCRIPT_CONTAMINATION))
    }

    @Test
    fun `small checkpoints are detected and get a bounded output budget`() {
        assertTrue(AssistantPrompt.isSmallModel(630L))
        assertFalse(AssistantPrompt.isSmallModel(3_212L))
        assertFalse(AssistantPrompt.isSmallModel(0L))
        assertEquals(512, AssistantPrompt.effectiveMaxTokens(630L, 1024))
        assertEquals(1_024, AssistantPrompt.effectiveMaxTokens(3_212L, 1_024))
        // An unknown size keeps whatever the caller asked for.
        assertEquals(1_024, AssistantPrompt.effectiveMaxTokens(0L, 1_024))
    }
}
