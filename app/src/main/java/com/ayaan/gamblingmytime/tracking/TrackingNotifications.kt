package com.ayaan.gamblingmytime.tracking

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ayaan.gamblingmytime.MainActivity
import com.ayaan.gamblingmytime.R

/** Builds the persistent notification [UsageTrackingService] runs as a foreground service. */
object TrackingNotifications {

    const val CHANNEL_ID = "usage_tracking"
    const val ALERT_CHANNEL_ID = "enforcement_alerts"
    const val NOTIFICATION_ID = 1001
    const val ENFORCEMENT_NAG_NOTIFICATION_ID = 1002

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Screen-time tracking",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Ongoing notification showing Ante protection and remaining time"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Enforcement alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Warnings when a permission needed to enforce your limits is revoked"
        }
        manager.createNotificationChannel(alertChannel)
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun tracking(context: Context, contentText: String) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("Ante protection is active")
        .setContentText(contentText)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setContentIntent(contentIntent(context))
        .build()

    fun permissionMissing(context: Context) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("Usage Access needed")
        .setContentText("Open Ante to restore Usage Access and your committed limits.")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(contentIntent(context))
        .build()

    /**
     * High-priority nag posted by [UsageTrackingService] when a permission the enforcement
     * pipeline needs (e.g. the Accessibility service) gets revoked after onboarding. Tapping it
     * opens MainActivity, which lands on the Onboarding checklist while anything is missing.
     */
    fun enforcementDisabled(context: Context, missing: List<String>) =
        NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Protection needs repair")
            .setContentText("Missing: ${missing.joinToString(", ")}. Ante cannot report protection as active.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Missing: ${missing.joinToString(", ")}. Ante cannot confirm enforcement right now. Open the permission checklist to repair protection."
                )
            )
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent(context))
            .setAutoCancel(true)
            .build()
}
