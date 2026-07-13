package com.ayaan.gamblingmytime.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayaan.gamblingmytime.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Re-validates time evidence when Android reports a user-visible wall-clock change. */
class ClockChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        AppContainer.init(appContext)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                val explicitWallChange = intent.action == Intent.ACTION_TIME_CHANGED
                AppContainer.clockIntegrityRepository().reconcile(explicitWallChange)
                UsageTrackingService.start(appContext)
                MidnightAlarmScheduler.scheduleNext(appContext)
            }
            pending.finish()
        }
    }
}
