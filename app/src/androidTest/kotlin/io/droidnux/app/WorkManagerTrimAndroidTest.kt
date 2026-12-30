package io.droidnux.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import io.droidnux.app.platform.WorkspaceIntegrityWorker
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F-SEC-05 permission-trim proof (2026-12-29): `RECEIVE_BOOT_COMPLETED` and the bare
 * `FOREGROUND_SERVICE` permission are removed from the merged manifest via
 * `tools:node="remove"` because DroidNux schedules only one unique OneTimeWork
 * (workspace integrity, on demand). This test executes the production scheduling path
 * on a real Android runtime and asserts (a) the trimmed permissions are absent from
 * the installed package and (b) the unique work still enqueues and runs to SUCCEEDED
 * — the guard against WorkManager's persisted-job scheduling rejecting the removal.
 *
 * Emulator evidence held at E2 tier; physical-device execution remains pending.
 */
@RunWith(AndroidJUnit4::class)
class WorkManagerTrimAndroidTest {

    private fun requestedPermissions(context: Context): List<String> {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        return info.requestedPermissions?.toList().orEmpty()
    }

    @Test
    fun bootAndFgsPermissionsAreTrimmedFromInstalledPackage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val permissions = requestedPermissions(context)
        assertFalse(
            "RECEIVE_BOOT_COMPLETED must stay trimmed: $permissions",
            permissions.any { it.endsWith(".RECEIVE_BOOT_COMPLETED") },
        )
        assertFalse(
            "bare FOREGROUND_SERVICE must stay trimmed (typed FOREGROUND_SERVICE_* also denied in CI): $permissions",
            permissions.any { it.endsWith(".FOREGROUND_SERVICE") },
        )
    }

    @Test
    fun integrityWorkerEnqueuesAndSucceedsWithoutBootOrFgsPermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val workManager = WorkManager.getInstance(context)

        // Same unique-work shape as WorkManagerTaskScheduler.enqueueIntegrityCheck,
        // minus user constraints (constraint satisfaction is emulator-state dependent
        // and irrelevant to the scheduling/persistence path under test).
        val request = OneTimeWorkRequestBuilder<WorkspaceIntegrityWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(WorkspaceIntegrityWorker.KEY_QUOTA_BYTES, 512L * 1024 * 1024)
                    .putBoolean(WorkspaceIntegrityWorker.KEY_NOTIFY, false)
                    .build(),
            )
            .build()

        // Enqueue must be accepted: persisted JobScheduler scheduling is the exact
        // path that would reject a missing RECEIVE_BOOT_COMPLETED if it were required.
        workManager.enqueueUniqueWork(
            WorkspaceIntegrityWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        ).result.get(30, TimeUnit.SECONDS)

        assertNotNull(workManager.getWorkInfoById(request.id).get(10, TimeUnit.SECONDS))

        val deadline = System.currentTimeMillis() + 90_000
        var state: WorkInfo.State? = null
        while (System.currentTimeMillis() < deadline) {
            state = workManager.getWorkInfoById(request.id).get(10, TimeUnit.SECONDS)?.state
            if (state == WorkInfo.State.SUCCEEDED || state == WorkInfo.State.FAILED) break
            Thread.sleep(1_000)
        }
        assertEquals("workspace integrity worker must succeed without BOOT/FGS permissions", WorkInfo.State.SUCCEEDED, state)
    }
}
