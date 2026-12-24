package io.droidnux.core.lifecycle

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
enum class TaskKind {
    WORKSPACE_INTEGRITY_CHECK,
    CACHE_CLEANUP,
}

@Serializable
enum class TaskStatus {
    IDLE,
    ENQUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    BLOCKED,
}

@Serializable
data class TaskConstraintsSpec(
    val requiresBatteryNotLow: Boolean = true,
    val requiresStorageNotLow: Boolean = true,
    val requiresCharging: Boolean = false,
)

@Serializable
data class TaskSnapshot(
    val taskId: String? = null,
    val kind: TaskKind = TaskKind.WORKSPACE_INTEGRITY_CHECK,
    val status: TaskStatus = TaskStatus.IDLE,
    val progressPercent: Int = 0,
    val message: String = "",
    val errorCode: ErrorCode? = null,
    val updatedAtEpochMillis: Long = 0L,
    val completedAtEpochMillis: Long? = null,
    val constraints: TaskConstraintsSpec = TaskConstraintsSpec(),
)

interface TaskScheduler {
    fun observeIntegrityCheck(): Flow<TaskSnapshot>
    suspend fun enqueueIntegrityCheck(
        constraints: TaskConstraintsSpec = TaskConstraintsSpec(),
        notifyOnComplete: Boolean = false,
    ): AppResult<String>
    suspend fun cancelIntegrityCheck(): AppResult<Unit>
}

/**
 * Documents M1 compliance with ADR-0003.
 * A foreground service is intentionally NOT registered or started in M1 because there is no
 * continuous user-visible operation requiring one. Deferrable maintenance uses WorkManager.
 */
object ForegroundServicePolicy {
    const val M1_FOREGROUND_SERVICE_REQUIRED = false
    const val RATIONALE =
        "M1 contains only short, deferrable maintenance tasks executed via WorkManager. " +
            "No persistent foreground daemon, boot restoration or exact alarm is used in M1."
}
