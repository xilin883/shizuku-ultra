package moe.shizuku.manager.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.R
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.ui.UiSettings
import rikka.shizuku.Shizuku

object StatusNotificationHelper {

    private const val CHANNEL_ID = "service_status"
    private const val NOTIFICATION_ID = 1002
    const val ACTION_STOP_SERVER = "xilin.shizuku.ultra.action.STOP_SERVER"

    fun update(context: Context, status: ServiceStatus?) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!UiSettings.statusNotification || status == null || !status.isRunning) {
            nm.cancel(NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.settings_status_notification),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }

        val modeLabel = when (status.uid) {
            0 -> "ROOT"
            1000 -> "SYSTEM"
            else -> if (status.permission) "ADB" else context.getString(R.string.home_mode_adb_limited)
        }
        val contentText = "$modeLabel · API ${status.apiVersion}.${status.patchVersion}"

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            flags
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, StatusNotificationReceiver::class.java).setAction(ACTION_STOP_SERVER),
            flags
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(R.drawable.ic_system_icon)
            .setColor(context.getColor(R.color.notification))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    null,
                    context.getString(R.string.action_stop),
                    stopIntent
                ).build()
            )
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    fun cancel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIFICATION_ID)
    }
}

class StatusNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != StatusNotificationHelper.ACTION_STOP_SERVER) return
        StatusNotificationHelper.cancel(context)
        Thread {
            runCatching { Shizuku.exit() }
        }.start()
    }
}
