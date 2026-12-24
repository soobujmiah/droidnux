package io.droidnux.app.platform

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.droidnux.app.DroidNuxApplication
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.lifecycle.TaskConstraintsSpec
import io.droidnux.core.lifecycle.TaskKind
import io.droidnux.core.lifecycle.TaskScheduler
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.lifecycle.TaskStatus
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class WorkspaceIntegrityWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_QUOTA_BYTES = "quota_bytes"
        const val KEY_NOTIFY = "notify_on_complete"
        const val KEY_PROGRESS = "progress_percent"
        const val KEY_MESSAGE = "status_message"
        const val KEY_ERROR_CODE = "error_code"
        const val UNIQUE_WORK_NAME = "droidnux_workspace_integrity_check"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? DroidNuxApplication
            ?: return Result.failure(
                workDataOf(
                    KEY_MESSAGE to "Application container unavailable",
                    KEY_ERROR_CODE to ErrorCode.TASK_EXECUTION_FAILED.name,
                ),
            )
        val container = app.container
        val quotaBytes = inputData.getLong(KEY_QUOTA_BYTES, 512L * 1024L * 1024L)
        val notify = inputData.getBoolean(KEY_NOTIFY, false)

        return try {
            setProgress(workDataOf(KEY_PROGRESS to 20, KEY_MESSAGE to "Scanning workspace structure"))
            container.logStore.append(LogLevel.INFO, "worker", "Started workspace integrity check (attempt=${runAttemptCount + 1})")

            val result = container.workspaceRepository.runIntegrityCheck(quotaBytes)
            setProgress(workDataOf(KEY_PROGRESS to 90, KEY_MESSAGE to "Finalizing integrity report"))

            when (result) {
                is AppResult.Success -> {
                    val report = result.value
                    val msg = if (report.healthy) {
                        val dirWord = if (report.directoriesVerified == 1) "dir" else "dirs"
                        val fileWord = if (report.filesScanned == 1) "file" else "files"
                        "Verified ${report.directoriesVerified} $dirWord, ${report.filesScanned} $fileWord (healthy)"
                    } else {
                        val issueWord = if (report.issues.size == 1) "issue" else "issues"
                        "Completed with ${report.issues.size} $issueWord"
                    }
                    container.logStore.append(
                        if (report.healthy) LogLevel.INFO else LogLevel.WARN,
                        "worker",
                        msg,
                    )
                    container.auditLogStore.record(
                        actor = "workmanager",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "integrity_check",
                        riskTier = RiskTier.R0,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = msg,
                    )
                    if (notify) {
                        container.notificationHelper.notifyIntegrityComplete(
                            directories = report.directoriesVerified,
                            files = report.filesScanned,
                            issueCount = report.issues.size,
                        )
                    }
                    Result.success(
                        workDataOf(
                            KEY_PROGRESS to 100,
                            KEY_MESSAGE to msg,
                        ),
                    )
                }
                is AppResult.Failure -> {
                    container.logStore.append(
                        LogLevel.ERROR,
                        "worker",
                        result.error.message,
                        errorCode = result.error.code.name,
                    )
                    container.auditLogStore.record(
                        actor = "workmanager",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "integrity_check",
                        riskTier = RiskTier.R0,
                        outcome = AuditOutcome.FAILED,
                        errorCode = result.error.code.name,
                        detail = result.error.message,
                    )
                    Result.failure(
                        workDataOf(
                            KEY_MESSAGE to result.error.message,
                            KEY_ERROR_CODE to result.error.code.name,
                        ),
                    )
                }
            }
        } catch (cancel: CancellationException) {
            container.logStore.append(LogLevel.INFO, "worker", "Integrity check cancelled")
            container.auditLogStore.record(
                actor = "workmanager",
                domain = CapabilityDomain.ANDROID_NATIVE,
                capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                action = "integrity_check",
                riskTier = RiskTier.R0,
                outcome = AuditOutcome.CANCELLED,
                errorCode = ErrorCode.TASK_CANCELLED.name,
            )
            throw cancel
        } catch (e: Exception) {
            container.logStore.append(
                LogLevel.ERROR,
                "worker",
                "Unexpected worker exception: ${e.javaClass.simpleName}",
                errorCode = ErrorCode.TASK_EXECUTION_FAILED.name,
            )
            Result.failure(
                workDataOf(
                    KEY_MESSAGE to "Unexpected failure (${e.javaClass.simpleName})",
                    KEY_ERROR_CODE to ErrorCode.TASK_EXECUTION_FAILED.name,
                ),
            )
        }
    }
}

class WorkManagerTaskScheduler(
    context: Context,
    private val quotaBytesProvider: suspend () -> Long,
) : TaskScheduler {
    private val appContext = context.applicationContext
    private val workManager: WorkManager
        get() = WorkManager.getInstance(appContext)

    override fun observeIntegrityCheck(): Flow<TaskSnapshot> =
        workManager.getWorkInfosForUniqueWorkFlow(WorkspaceIntegrityWorker.UNIQUE_WORK_NAME)
            .map { infos ->
                val info = infos.firstOrNull()
                if (info == null) {
                    TaskSnapshot(
                        kind = TaskKind.WORKSPACE_INTEGRITY_CHECK,
                        status = TaskStatus.IDLE,
                        progressPercent = 0,
                        message = "No integrity check run yet",
                    )
                } else {
                    mapWorkInfo(info)
                }
            }

    override suspend fun enqueueIntegrityCheck(
        constraints: TaskConstraintsSpec,
        notifyOnComplete: Boolean,
    ): AppResult<String> {
        return try {
            val quotaBytes = quotaBytesProvider()
            val workConstraints = Constraints.Builder()
                .setRequiresBatteryNotLow(constraints.requiresBatteryNotLow)
                .setRequiresStorageNotLow(constraints.requiresStorageNotLow)
                .setRequiresCharging(constraints.requiresCharging)
                .build()

            val request = OneTimeWorkRequestBuilder<WorkspaceIntegrityWorker>()
                .setConstraints(workConstraints)
                .setInputData(
                    Data.Builder()
                        .putLong(WorkspaceIntegrityWorker.KEY_QUOTA_BYTES, quotaBytes)
                        .putBoolean(WorkspaceIntegrityWorker.KEY_NOTIFY, notifyOnComplete)
                        .build(),
                )
                .addTag(WorkspaceIntegrityWorker.UNIQUE_WORK_NAME)
                .build()

            workManager.enqueueUniqueWork(
                WorkspaceIntegrityWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
            AppResult.Success(request.id.toString())
        } catch (e: Exception) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.TASK_EXECUTION_FAILED,
                    message = "Failed to schedule workspace integrity check",
                    subsystem = "lifecycle",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
    }

    override suspend fun cancelIntegrityCheck(): AppResult<Unit> {
        return try {
            workManager.cancelUniqueWork(WorkspaceIntegrityWorker.UNIQUE_WORK_NAME)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.TASK_EXECUTION_FAILED,
                    message = "Failed to cancel workspace integrity check",
                    subsystem = "lifecycle",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
    }

    suspend fun currentSnapshot(): TaskSnapshot = observeIntegrityCheck().first()

    internal fun mapWorkInfo(info: WorkInfo): TaskSnapshot {
        val status = when (info.state) {
            WorkInfo.State.ENQUEUED -> TaskStatus.ENQUEUED
            WorkInfo.State.RUNNING -> TaskStatus.RUNNING
            WorkInfo.State.SUCCEEDED -> TaskStatus.SUCCEEDED
            WorkInfo.State.FAILED -> TaskStatus.FAILED
            WorkInfo.State.BLOCKED -> TaskStatus.BLOCKED
            WorkInfo.State.CANCELLED -> TaskStatus.CANCELLED
        }
        val progress = when (status) {
            TaskStatus.SUCCEEDED -> 100
            TaskStatus.RUNNING -> info.progress.getInt(WorkspaceIntegrityWorker.KEY_PROGRESS, 0)
            else -> 0
        }
        val message = info.outputData.getString(WorkspaceIntegrityWorker.KEY_MESSAGE)
            ?: info.progress.getString(WorkspaceIntegrityWorker.KEY_MESSAGE)
            ?: status.name
        val errorCodeRaw = info.outputData.getString(WorkspaceIntegrityWorker.KEY_ERROR_CODE)
        val errorCode = errorCodeRaw?.let { raw ->
            ErrorCode.entries.firstOrNull { it.name == raw }
        }
        return TaskSnapshot(
            taskId = info.id.toString(),
            kind = TaskKind.WORKSPACE_INTEGRITY_CHECK,
            status = status,
            progressPercent = progress,
            message = message,
            errorCode = errorCode,
            updatedAtEpochMillis = System.currentTimeMillis(),
            completedAtEpochMillis = if (info.state.isFinished) System.currentTimeMillis() else null,
        )
    }
}
