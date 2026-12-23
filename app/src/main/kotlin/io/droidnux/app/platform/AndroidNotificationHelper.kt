package io.droidnux.app.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.droidnux.app.R

class AndroidNotificationHelper(
    context: Context,
) {
    private val appContext = context.applicationContext

    companion object {
        const val CHANNEL_ID_TASKS = "droidnux_tasks"
        const val NOTIFICATION_ID_INTEGRITY = 1001
    }

    fun ensureChannels() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID_TASKS,
            appContext.getString(R.string.notification_channel_tasks),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = appContext.getString(R.string.notification_channel_tasks_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyIntegrityComplete(directories: Int, files: Int, issueCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return

        ensureChannels()
        val body = if (issueCount == 0) {
            appContext.getString(R.string.notification_integrity_done_healthy, directories, files)
        } else {
            appContext.getString(R.string.notification_integrity_done_issues, issueCount)
        }
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID_TASKS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(appContext.getString(R.string.notification_integrity_done_title))
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_INTEGRITY, notification)
        }
    }
}
