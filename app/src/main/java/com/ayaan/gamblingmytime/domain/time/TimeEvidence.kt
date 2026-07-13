package com.ayaan.gamblingmytime.domain.time

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

data class TimeEvidence(
    val wallMillis: Long,
    val elapsedRealtimeMillis: Long,
    val bootCount: Int,
    val systemZoneId: String,
    val automaticTimeEnabled: Boolean = true
)

fun interface TimeEvidenceProvider {
    fun now(): TimeEvidence

    companion object {
        fun system(context: Context) = TimeEvidenceProvider {
            TimeEvidence(
                wallMillis = System.currentTimeMillis(),
                elapsedRealtimeMillis = SystemClock.elapsedRealtime(),
                bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0),
                systemZoneId = java.time.ZoneId.systemDefault().id,
                automaticTimeEnabled = Settings.Global.getInt(
                    context.contentResolver,
                    Settings.Global.AUTO_TIME,
                    1
                ) == 1
            )
        }
    }
}
