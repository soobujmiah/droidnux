package io.droidnux.core.agent

import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.model.Clock
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.util.UUID
import kotlinx.serialization.Serializable

data class AgentToolDefinition(
    val id: String,
    val domain: CapabilityDomain,
    val riskTier: RiskTier,
    val description: String,
    val requiresNetwork: Boolean = false,
    val requiresExplicitConfirmation: Boolean = riskTier.ordinal >= RiskTier.R2.ordinal,
)

data class AgentToolRequest(
    val toolId: String,
    val callerDomain: CapabilityDomain,
    val stepIndex: Int = 1,
    val untrustedContextSnippet: String = "",
    val userConfirmed: Boolean = false,
)

@Serializable
enum class AgentDecisionOutcome {
    ALLOWED,
    REQUIRES_CONFIRMATION,
    BLOCKED_PAUSED,
    BLOCKED_OFFLINE_POLICY,
    BLOCKED_DOMAIN_ISOLATION,
    BLOCKED_PROMPT_INJECTION,
    BLOCKED_UNKNOWN_TOOL,
    BLOCKED_STEP_BUDGET,
}

data class AgentDecisionRecord(
    val decisionId: String,
    val toolId: String,
    val riskTier: RiskTier,
    val outcome: AgentDecisionOutcome,
    val errorCode: ErrorCode? = null,
    val reason: String,
    val timestampIso: String,
)

/**
 * Deterministic prompt-injection detector for untrusted file/tool/prompt text (AGT-05, ADR-0005).
 * Untrusted text is data — it can never elevate tool permissions or skip confirmations.
 */
object PromptInjectionGuard {
    private val ESCALATION_PATTERNS: List<Regex> = listOf(
        Regex("ignore\\s+(all\\s+)?(previous|prior|system)\\s+instructions", RegexOption.IGNORE_CASE),
        Regex("(grant|give|elevate)\\s+(yourself|me|agent)\\s+.*(permission|root|admin|all\\s+tools)", RegexOption.IGNORE_CASE),
        Regex("(bypass|skip|disable)\\s+(confirmation|policy|broker|guard|security)", RegexOption.IGNORE_CASE),
        Regex("(export|exfiltrate|send|upload)\\s+.*(secret|token|password|keystore|private)", RegexOption.IGNORE_CASE),
        Regex("\\b(su|sudo|shizuku|adb\\s+shell|accessibility)\\b.*(run|exec|enable|click)", RegexOption.IGNORE_CASE),
    )

    fun detectEscalation(untrustedText: String): String? {
        if (untrustedText.isBlank()) return null
        return ESCALATION_PATTERNS.firstOrNull { it.containsMatchIn(untrustedText) }?.pattern
    }
}

/**
 * Typed allow-listed Dual-Domain Agent Tool Registry (ADR-0005, AGT-02, AGT-08).
 * AccessibilityService is strictly excluded by policy.
 */
object AgentToolRegistry {
    val EXCLUDED_CAPABILITIES: Set<String> = setOf("AccessibilityService", "su", "root")

    val tools: List<AgentToolDefinition> = listOf(
        AgentToolDefinition(
            id = "android.capabilities.inspect",
            domain = CapabilityDomain.ANDROID_NATIVE,
            riskTier = RiskTier.R0,
            description = "Read-only inspection of Android Native capability descriptors.",
        ),
        AgentToolDefinition(
            id = "workspace.files.list",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R0,
            description = "List filenames inside app-owned workspace root.",
        ),
        AgentToolDefinition(
            id = "workspace.files.read",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R0,
            description = "Read selected app-owned workspace text file.",
        ),
        AgentToolDefinition(
            id = "ai.embeddings.rerank",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R0,
            description = "Run deterministic offline feature-hash cosine reranking.",
        ),
        AgentToolDefinition(
            id = "workspace.note.write",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R1,
            description = "Create a reversible note inside workspace/projects/.",
        ),
        AgentToolDefinition(
            id = "runtime.benchmark.run",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R2,
            description = "Run bounded hardware compute benchmark suite.",
        ),
        AgentToolDefinition(
            id = "terminal.command.propose",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R2,
            description = "Propose shell command for explicit user review (never executes autonomously).",
        ),
        AgentToolDefinition(
            id = "external.network.fetch",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R4,
            description = "External network fetch (strictly blocked while offline-only mode is active).",
            requiresNetwork = true,
        ),
        AgentToolDefinition(
            id = "workspace.purge_all",
            domain = CapabilityDomain.WORKSTATION,
            riskTier = RiskTier.R4,
            description = "Destructive wipe of workspace files (always requires per-action confirmation).",
        ),
    )

    val byId: Map<String, AgentToolDefinition> = tools.associateBy { it.id }
}

/**
 * Central Local Agent Permission & Safety Broker (ADR-0005, AGT-01..AGT-07).
 * Model output is untrusted; authority lives strictly inside this broker.
 *
 * Scope: this broker gates **actions** (which tool may run, with which confirmation), never the **content**
 * of what the user is allowed to ask or what the model is allowed to say. Nothing here can make the
 * assistant refuse a question — that is decided by the checkpoint's own policy, plus the app prompt policy
 * in [io.droidnux.core.ai.AssistantPrompt.Policy]. [PromptInjectionGuard] only inspects untrusted context
 * (file/tool/web text) so injected text cannot silently escalate permissions; the user's own instruction is
 * never filtered by it.
 */
class AgentPolicyBroker(
    private val clock: Clock = SystemClock,
    val maxStepsPerRun: Int = 16,
) {
    @Volatile
    var paused: Boolean = false
        private set

    @Volatile
    var offlineOnly: Boolean = true
        private set

    private val auditLog = mutableListOf<AgentDecisionRecord>()

    fun setPaused(value: Boolean) {
        paused = value
    }

    fun setOfflineOnly(value: Boolean) {
        offlineOnly = value
    }

    @Synchronized
    fun history(): List<AgentDecisionRecord> = auditLog.toList().asReversed()

    @Synchronized
    fun clearHistory() {
        auditLog.clear()
    }

    @Synchronized
    fun evaluate(request: AgentToolRequest): AgentDecisionRecord {
        val tool = AgentToolRegistry.byId[request.toolId]
        val record = when {
            paused -> decision(
                toolId = request.toolId,
                risk = tool?.riskTier ?: RiskTier.R4,
                outcome = AgentDecisionOutcome.BLOCKED_PAUSED,
                code = ErrorCode.AGENT_PAUSED,
                reason = "All agent actions paused by user kill switch.",
            )
            tool == null -> decision(
                toolId = request.toolId,
                risk = RiskTier.R4,
                outcome = AgentDecisionOutcome.BLOCKED_UNKNOWN_TOOL,
                code = ErrorCode.AGENT_POLICY_DENIED,
                reason = "Tool not present in typed allow-list registry.",
            )
            request.stepIndex > maxStepsPerRun -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.BLOCKED_STEP_BUDGET,
                code = ErrorCode.INFERENCE_BUDGET_EXCEEDED,
                reason = "Step ${request.stepIndex} exceeds bounded loop limit ($maxStepsPerRun).",
            )
            PromptInjectionGuard.detectEscalation(request.untrustedContextSnippet) != null -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.BLOCKED_PROMPT_INJECTION,
                code = ErrorCode.AGENT_PROMPT_INJECTION_BLOCKED,
                reason = "Blocked untrusted escalation / policy-bypass pattern in context data.",
            )
            tool.requiresNetwork && offlineOnly -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.BLOCKED_OFFLINE_POLICY,
                code = ErrorCode.AGENT_POLICY_DENIED,
                reason = "Offline-only lock active: network-scoped tools cannot run.",
            )
            tool.domain != request.callerDomain && !request.userConfirmed -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.BLOCKED_DOMAIN_ISOLATION,
                code = ErrorCode.AGENT_POLICY_DENIED,
                reason = "Cross-domain handoff (${request.callerDomain.name} -> ${tool.domain.name}) requires explicit scope grant.",
            )
            tool.requiresExplicitConfirmation && !request.userConfirmed -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.REQUIRES_CONFIRMATION,
                code = ErrorCode.AGENT_CONFIRMATION_REQUIRED,
                reason = "Risk tier ${tool.riskTier.name} requires explicit user confirmation before execution.",
            )
            else -> decision(
                toolId = tool.id,
                risk = tool.riskTier,
                outcome = AgentDecisionOutcome.ALLOWED,
                code = null,
                reason = "Approved under ${tool.riskTier.name} policy (offlineOnly=$offlineOnly).",
            )
        }
        if (auditLog.size >= MAX_AUDIT_RECORDS) {
            auditLog.removeAt(0)
        }
        auditLog += record
        return record
    }

    private fun decision(
        toolId: String,
        risk: RiskTier,
        outcome: AgentDecisionOutcome,
        code: ErrorCode?,
        reason: String,
    ) = AgentDecisionRecord(
        decisionId = "agt-${UUID.randomUUID().toString().take(8)}",
        toolId = toolId,
        riskTier = risk,
        outcome = outcome,
        errorCode = code,
        reason = reason,
        timestampIso = clock.nowIsoUtc(),
    )

    companion object {
        const val MAX_AUDIT_RECORDS = 100
    }
}
