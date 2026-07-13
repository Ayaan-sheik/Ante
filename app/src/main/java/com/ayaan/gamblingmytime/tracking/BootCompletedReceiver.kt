package com.ayaan.gamblingmytime.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayaan.gamblingmytime.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restarts usage tracking (and re-arms the midnight reset alarm) after a device reboot, since
 * foreground services and AlarmManager alarms don't survive one.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        AppContainer.init(context.applicationContext)
        UsageTrackingService.start(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { MidnightAlarmScheduler.scheduleNext(context) }
            pending.finish()
        }
    }
}
