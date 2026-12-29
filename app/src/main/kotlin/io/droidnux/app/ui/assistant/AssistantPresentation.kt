package io.droidnux.app.ui.assistant

import io.droidnux.app.ui.MainUiState

/** Complete presentation contract. Voice/tool states are supported by the design, not invented at runtime. */
enum class AssistantVisualState {
    IDLE,
    LISTENING,
    TRANSCRIBING,
    PROCESSING,
    GENERATING,
    SPEAKING,
    TOOL_EXECUTING,
    AWAITING_CONFIRMATION,
    PAUSED,
    OFFLINE,
    ERROR,
}

/** Pure inputs make the state policy testable without an Android device or a fake model. */
data class AssistantRuntimeInput(
    val isGenerating: Boolean = false,
    val isLoadingModel: Boolean = false,
    val isFetchingRemoteModels: Boolean = false,
    val awaitingConfirmation: Boolean = false,
    val agentsPaused: Boolean = false,
    val offlineMode: Boolean = false,
    val localReady: Boolean = false,
    val remoteReady: Boolean = false,
    val assistantError: Boolean = false,
)

data class AssistantPresentation(
    val state: AssistantVisualState,
    val animate: Boolean,
    val cancellable: Boolean,
    val localReady: Boolean,
    val remoteReady: Boolean,
    val offline: Boolean,
)

/**
 * Resolve only states that have a real source in the existing UI state.
 *
 * In particular, there is no voice pipeline in this slice, so LISTENING, TRANSCRIBING and SPEAKING
 * are never returned here. TOOL_EXECUTING likewise requires a real unified tool-operation state in a
 * later slice. Global error banners are deliberately not treated as assistant errors.
 */
fun resolveAssistantPresentation(input: AssistantRuntimeInput): AssistantPresentation {
    val state = when {
        input.awaitingConfirmation -> AssistantVisualState.AWAITING_CONFIRMATION
        input.isGenerating -> AssistantVisualState.GENERATING
        input.isLoadingModel || input.isFetchingRemoteModels -> AssistantVisualState.PROCESSING
        input.assistantError -> AssistantVisualState.ERROR
        input.agentsPaused -> AssistantVisualState.PAUSED
        input.offlineMode -> AssistantVisualState.OFFLINE
        else -> AssistantVisualState.IDLE
    }
    return AssistantPresentation(
        state = state,
        animate = state == AssistantVisualState.PROCESSING ||
            state == AssistantVisualState.GENERATING,
        cancellable = state == AssistantVisualState.GENERATING,
        localReady = input.localReady,
        remoteReady = input.remoteReady,
        offline = input.offlineMode,
    )
}

/** Map the existing ViewModel state without adding a second source of truth. */
fun MainUiState.toAssistantRuntimeInput(): AssistantRuntimeInput = AssistantRuntimeInput(
    isGenerating = isGeneratingText,
    isLoadingModel = isLoadingLlama,
    isFetchingRemoteModels = remoteModelsLoading,
    awaitingConfirmation = pendingModelSwitchId != null,
    agentsPaused = agentsPaused,
    offlineMode = settings.offlineMode,
    localReady = loadedLlamaModelId != null,
    remoteReady = settings.networkOptIn && !settings.offlineMode && settings.remoteChatEnabled,
    assistantError = chatMessages.lastOrNull { !it.isUser }?.let { !it.qualityOk } == true,
)
