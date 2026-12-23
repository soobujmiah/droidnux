package io.droidnux.core.audit

import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.logging.LogRedactor
import io.droidnux.core.model.Clock
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class AuditOutcome {
    ALLOWED,
    DENIED,
    REVOKED,
    SUCCEEDED,
    FAILED,
    CANCELLED,
}

@Serializable
data class AuditEvent(
    @SerialName("id") val id: String,
    @SerialName("timestamp") val timestampIso: String,
    @SerialName("actor") val actor: String,
    @SerialName("domain") val domain: CapabilityDomain,
    @SerialName("capability_id") val capabilityId: String,
    @SerialName("action") val action: String,
    @SerialName("risk_tier") val riskTier: RiskTier,
    @SerialName("outcome") val outcome: AuditOutcome,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("detail") val detail: String = "",
)

interface AuditLogRepository {
    fun record(
        actor: String,
        domain: CapabilityDomain,
        capabilityId: String,
        action: String,
        riskTier: RiskTier,
        outcome: AuditOutcome,
        errorCode: String? = null,
        detail: String = "",
    ): AuditEvent

    fun recent(limit: Int = 100): List<AuditEvent>
    fun clear()
}

class BoundedAuditLogStore(
    private val maxEvents: Int = 250,
    private val clock: Clock = SystemClock,
    private val onPersist: ((List<AuditEvent>) -> Unit)? = null,
) : AuditLogRepository {

    private val lock = ReentrantLock()
    private val events = mutableListOf<AuditEvent>()

    fun seed(initial: List<AuditEvent>) {
        lock.withLock {
            events.clear()
            events.addAll(initial.takeLast(maxEvents))
        }
    }

    override fun record(
        actor: String,
        domain: CapabilityDomain,
        capabilityId: String,
        action: String,
        riskTier: RiskTier,
        outcome: AuditOutcome,
        errorCode: String?,
        detail: String,
    ): AuditEvent {
        val event = AuditEvent(
            id = UUID.randomUUID().toString(),
            timestampIso = clock.nowIsoUtc(),
            actor = LogRedactor.redact(actor).sanitized.take(48),
            domain = domain,
            capabilityId = LogRedactor.redact(capabilityId).sanitized.take(80),
            action = LogRedactor.redact(action).sanitized.take(80),
            riskTier = riskTier,
            outcome = outcome,
            errorCode = errorCode?.take(64),
            detail = LogRedactor.redact(detail).sanitized.take(256),
        )
        val snapshot = lock.withLock {
            events.add(event)
            while (events.size > maxEvents) {
                events.removeAt(0)
            }
            events.toList()
        }
        onPersist?.invoke(snapshot)
        return event
    }

    override fun recent(limit: Int): List<AuditEvent> = lock.withLock {
        events.takeLast(limit.coerceIn(1, maxEvents)).reversed()
    }

    override fun clear() {
        lock.withLock { events.clear() }
        onPersist?.invoke(emptyList())
    }
}
