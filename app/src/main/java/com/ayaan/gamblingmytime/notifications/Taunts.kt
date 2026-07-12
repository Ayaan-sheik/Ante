package com.ayaan.gamblingmytime.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.ayaan.gamblingmytime.MainActivity
import com.ayaan.gamblingmytime.R
import kotlin.random.Random

/**
 * Rotating taunting-notification message pools plus the plumbing to post them on the "taunts"
 * channel. Message *selection* is pure (`pick*Message`, injectable [Random]) so it's unit
 * testable without an Android context; posting is a thin wrapper around [NotificationCompat].
 *
 * Three triggers, per the intrusive/aversive concept:
 *  - low-time (<=5 min left) on a monitored app, fired once per app per day by
 *    [com.ayaan.gamblingmytime.tracking.UsageTrackingService].
 *  - a gambling bust, fired by [com.ayaan.gamblingmytime.ui.components.BustInterstitial] the
 *    moment it's shown.
 *  - the morning bankroll reset, fired per monitored app by
 *    [com.ayaan.gamblingmytime.tracking.MidnightResetReceiver].
 */
object Taunts {

    const val CHANNEL_ID = "taunts"
    private const val LOW_TIME_NOTIFICATION_ID_BASE = 3000
    private const val BUST_NOTIFICATION_ID_BASE = 4000
    private const val MORNING_NOTIFICATION_ID_BASE = 5000

    // All three placeholders must stay in (minutesLeft: %d, plural: %s, appName: %s) order —
    // pickLowTimeMessage always calls String.format with args in that order.
    private val LOW_TIME_TEMPLATES = listOf(
        "You have %d minute%s left on %s. Feeling lucky? 🎲",
        "%d minute%s left on %s. The house is warming up the tables.",
        "Tick tock — %d minute%s on %s. Double or nothing?",
        "Down to %d minute%s on %s. Time to press your luck.",
        "%d minute%s left on %s. Cash out now, or spin for more?"
    )

    private val BUST_TEMPLATES = listOf(
        "You gambled away %s for today. The house always wins. 🎰",
        "Busted on %s. Come back tomorrow with a fresh bankroll.",
        "%s is closed for business. Should've walked away.",
        "That's a bust — %s is locked until midnight.",
        "The house just took your %s time. Better luck tomorrow."
    )

    // Both placeholders must stay in (minutes: %d, appName: %s) order — pickMorningMessage always
    // calls String.format with args in that order.
    private val MORNING_TEMPLATES = listOf(
        "Fresh bankroll! You have %d minutes on %s. Try not to lose it all by 9am.",
        "New day, new bankroll: %d minutes on %s. The tables are open.",
        "Reset to %d minutes on %s. Let's see if today goes better.",
        "%d minutes on %s, freshly dealt. Don't blow it before breakfast.",
        "Rise and gamble — %d minutes available on %s."
    )

    fun pickLowTimeMessage(appName: String, minutesLeft: Int, random: Random = Random.Default): String {
        val template = LOW_TIME_TEMPLATES.random(random)
        val plural = if (minutesLeft == 1) "" else "s"
        return String.format(template, minutesLeft, plural, appName)
    }

    fun pickBustMessage(appName: String, random: Random = Random.Default): String =
        String.format(BUST_TEMPLATES.random(random), appName)

    fun pickMorningMessage(appName: String, minutes: Int, random: Random = Random.Default): String =
        String.format(MORNING_TEMPLATES.random(random), minutes, appName)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Taunts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "The house talking trash about your screen-time gambling"
        }
        manager.createNotificationChannel(channel)
    }

    fun postLowTime(context: Context, packageName: String, appName: String, minutesLeft: Int) {
        post(
            context,
            id = LOW_TIME_NOTIFICATION_ID_BASE + packageName.hashCode(),
            title = "Feeling lucky?",
            text = pickLowTimeMessage(appName, minutesLeft)
        )
    }

    fun postBust(context: Context, packageName: String, appName: String) {
        post(
            context,
            id = BUST_NOTIFICATION_ID_BASE + packageName.hashCode(),
            title = "You went bust",
            text = pickBustMessage(appName)
        )
    }

    fun postMorningReset(context: Context, packageName: String, appName: String, minutes: Int) {
        post(
            context,
            id = MORNING_NOTIFICATION_ID_BASE + packageName.hashCode(),
            title = "Fresh bankroll",
            text = pickMorningMessage(appName, minutes)
        )
    }

    private fun post(context: Context, id: Int, title: String, text: String) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(id, notification)
    }
}
