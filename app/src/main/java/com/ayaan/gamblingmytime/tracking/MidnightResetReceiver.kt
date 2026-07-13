package com.ayaan.gamblingmytime.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayaan.gamblingmytime.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fires at (approximately) local midnight. Ledger rows are already day-keyed so there's no
 * data to "reset" here — this just re-arms tomorrow's alarm, kicks the tracking service so its
 * notification immediately reflects the fresh day's balance instead of waiting for the next
 * poll tick.
 */
class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        AppContainer.init(appContext)
        UsageTrackingService.start(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { MidnightAlarmScheduler.scheduleNext(context) }
            pending.finish()
        }
    }
}
