package com.ayaan.gamblingmytime.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayaan.gamblingmytime.di.AppContainer

/**
 * Fires at (approximately) local midnight. Ledger rows are already day-keyed so there's no
 * data to "reset" here — this just re-arms tomorrow's alarm and kicks the tracking service so
 * its notification immediately reflects the fresh day's bankroll instead of waiting for the
 * next poll tick.
 */
class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppContainer.init(context.applicationContext)
        MidnightAlarmScheduler.scheduleNext(context)
        UsageTrackingService.start(context)
    }
}
