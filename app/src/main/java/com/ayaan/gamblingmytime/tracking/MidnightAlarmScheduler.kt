package com.ayaan.gamblingmytime.tracking

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime
import java.time.ZoneId
import com.ayaan.gamblingmytime.di.AppContainer

/**
 * Schedules a best-effort alarm for midnight in the policy's fixed enforcement zone. Day-keyed ledger rows (by
 * epochDay) already give us the actual "new day, fresh bankroll" reset for free — this alarm's
 * job is just to nudge the tracking notification/UI to refresh promptly right at the rollover
 * instead of waiting for the next ~5s poll or app open, and to re-arm itself for the day after.
 *
 * Uses [AlarmManager.setAndAllowWhileIdle] (inexact-while-idle) rather than an exact alarm: a
 * few seconds/minutes of slack right after midnight is fine here, and it avoids needing the
 * SCHEDULE_EXACT_ALARM special permission.
 */
object MidnightAlarmScheduler {

    private const val REQUEST_CODE = 4200

    suspend fun scheduleNext(context: Context) {
        AppContainer.init(context.applicationContext)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, MidnightResetReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextMidnightMillis(
                ZoneId.of(
                    AppContainer.policyRepository().currentPolicy()?.zoneId
                        ?: ZoneId.systemDefault().id
                )
            ),
            pendingIntent
        )
    }

    private fun nextMidnightMillis(zone: ZoneId): Long {
        val now = ZonedDateTime.now(zone)
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        return nextMidnight.toInstant().toEpochMilli()
    }
}
