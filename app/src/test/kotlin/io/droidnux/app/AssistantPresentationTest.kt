package io.droidnux.app

import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.assistant.AssistantRuntimeInput
import io.droidnux.app.ui.assistant.AssistantVisualState
import io.droidnux.app.ui.assistant.resolveAssistantPresentation
import io.droidnux.app.ui.assistant.toAssistantRuntimeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantPresentationTest {

    @Test
    fun idleDoesNotInventActivityOrVoiceStates() {
        val presentation = resolveAssistantPresentation(AssistantRuntimeInput(localReady = true))

        assertEquals(AssistantVisualState.IDLE, presentation.state)
        assertFalse(presentation.animate)
        assertFalse(presentation.cancellable)
        assertTrue(presentation.localReady)
        assertFalse(
            presentation.state in setOf(
                AssistantVisualState.LISTENING,
                AssistantVisualState.TRANSCRIBING,
                AssistantVisualState.SPEAKING,
                AssistantVisualState.TOOL_EXECUTING,
            ),
        )
    }

    @Test
    fun generationAndProcessingHaveDistinctRealMotionAndCancellation() {
        val generating = resolveAssistantPresentation(AssistantRuntimeInput(isGenerating = true))
        val processing = resolveAssistantPresentation(AssistantRuntimeInput(isLoadingModel = true))

        assertEquals(AssistantVisualState.GENERATING, generating.state)
        assertTrue(generating.animate)
        assertTrue(generating.cancellable)
        assertEquals(AssistantVisualState.PROCESSING, processing.state)
        assertTrue(processing.animate)
        assertFalse(processing.cancellable)
    }

    @Test
    fun confirmationTakesPriorityOverBackgroundGeneration() {
        val presentation = resolveAssistantPresentation(
            AssistantRuntimeInput(isGenerating = true, awaitingConfirmation = true),
        )

        assertEquals(AssistantVisualState.AWAITING_CONFIRMATION, presentation.state)
        assertFalse(presentation.animate)
        assertFalse(presentation.cancellable)
    }

    @Test
    fun offlineModeKeepsLocalReadinessHonest() {
        val presentation = resolveAssistantPresentation(
            AssistantRuntimeInput(offlineMode = true, localReady = true),
        )

        assertEquals(AssistantVisualState.OFFLINE, presentation.state)
        assertTrue(presentation.localReady)
        assertFalse(presentation.animate)
    }

    @Test
    fun onlyLatestAssistantFailureMapsToAssistantError() {
        val state = MainUiState(
            chatMessages = listOf(
                io.droidnux.app.ui.ChatMessage(
                    id = "a-1",
                    isUser = false,
                    text = "failed",
                    qualityOk = false,
                ),
            ),
        )

        assertTrue(state.toAssistantRuntimeInput().assistantError)
        assertEquals(
            AssistantVisualState.ERROR,
            resolveAssistantPresentation(state.toAssistantRuntimeInput()).state,
        )
    }
}
