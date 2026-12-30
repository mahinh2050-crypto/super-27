package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object Super27Notifier {
    const val CHANNEL_ALERTS = "super27_alerts"
    const val CHANNEL_MESSAGES = "super27_messages"
    const val EXTRA_OPEN_TARGET = "extra_open_target"
    const val TARGET_NOTIFICATIONS = "notifications"
    const val TARGET_COMMUNITY = "community"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "SUPER 27 Announcements & Updates",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Class updates, exams, results, and community announcements."
            enableVibration(true)
            setShowBadge(true)
        }
        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "SUPER 27 Community Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "New messages from SUPER 27 group members."
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(alertsChannel)
        manager.createNotificationChannel(messagesChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore if settings intent unavailable on device
        }
    }

    fun postNotification(
        context: Context,
        notificationKey: String,
        title: String,
        body: String,
        isChatMessage: Boolean = false,
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val channelId = if (isChatMessage) CHANNEL_MESSAGES else CHANNEL_ALERTS
        val target = if (isChatMessage) TARGET_COMMUNITY else TARGET_NOTIFICATIONS
        val safeTitle = title.ifBlank { "SUPER 27" }.take(120)
        val safeBody = body.ifBlank { "Open SUPER 27 to view details." }.take(600)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TARGET, target)
        }
        val reqCode = notificationKey.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_super27)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(
                if (isChatMessage) NotificationCompat.CATEGORY_MESSAGE
                else NotificationCompat.CATEGORY_STATUS
            )
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(reqCode, builder.build())
        } catch (_: SecurityException) {
            // User revoked permission between check and notify
        }
    }
}
