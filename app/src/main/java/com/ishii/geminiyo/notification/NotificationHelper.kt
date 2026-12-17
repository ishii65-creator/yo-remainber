package com.ishii.geminiyo.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ishii.geminiyo.MainActivity
import com.ishii.geminiyo.R

object NotificationHelper {
    const val CHANNEL_YO_MESSAGES = "yo_messages"
    const val CHANNEL_LISTENER_SERVICE = "yo_listener_service"
    const val FOREGROUND_NOTIFICATION_ID = 1001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val yoChannel = NotificationChannel(
            CHANNEL_YO_MESSAGES,
            "Yo! 通知",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "友達から届いた Yo! をすぐに知らせます"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 120L, 80L, 160L)
            enableLights(true)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_LISTENER_SERVICE,
            "受信待機ステータス",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "バックグラウンドで Yo! を受け取るための常駐ステータス"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(yoChannel)
        manager.createNotificationChannel(serviceChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showYoNotification(
        context: Context,
        senderName: String,
        message: String,
        messageId: String
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            messageId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_gemini_mascot)
        }.getOrNull()

        val notification = NotificationCompat.Builder(context, CHANNEL_YO_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_gemini_yo)
            .setLargeIcon(largeIcon)
            .setContentTitle(senderName.ifBlank { "gemini-yo" })
            .setContentText(message.ifBlank { "Yo!" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = (messageId.hashCode() and 0x7FFFFFFF).coerceAtLeast(2000)
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun buildForegroundNotification(context: Context): Notification {
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_LISTENER_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_gemini_yo)
            .setContentTitle("gemini-yo 受信待機中")
            .setContentText("友達からの Yo! を待っています")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }
}
