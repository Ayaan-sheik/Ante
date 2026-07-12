package com.ayaan.gamblingmytime.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.notifications.Taunts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fires at (approximately) local midnight. Ledger rows are already day-keyed so there's no
 * data to "reset" here — this just re-arms tomorrow's alarm, kicks the tracking service so its
 * notification immediately reflects the fresh day's bankroll instead of waiting for the next
 * poll tick, and taunts the user with a "fresh bankroll" notification per monitored app.
 */
class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        AppContainer.init(appContext)
        MidnightAlarmScheduler.scheduleNext(context)
        UsageTrackingService.start(context)

        // goAsync() so the process isn't killed mid-coroutine before the notifications post.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                val apps = AppContainer.economyRepository().observeMonitoredApps().first()
                apps.forEach { app ->
                    Taunts.postMorningReset(appContext, app.packageName, app.appName, app.dailyLimitMinutes)
                }
            }
            pendingResult.finish()
        }
    }
}
