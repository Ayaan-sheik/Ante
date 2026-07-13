package com.ayaan.gamblingmytime.domain.time

import com.ayaan.gamblingmytime.data.db.entity.ClockCheckpoint
import kotlin.math.abs

object ClockAnomalyDetector {
    const val MAX_CLOCK_DRIFT_MILLIS = 120_000L

    fun reason(prior: ClockCheckpoint?, now: TimeEvidence, explicitTimeChange: Boolean): String? {
        if (!now.automaticTimeEnabled) return "Automatic date and time is disabled"
        if (explicitTimeChange) return "Device date, time, or timezone changed"
        if (prior == null) return null
        if (prior.bootCount == now.bootCount) {
            val wallDelta = now.wallMillis - prior.wallMillis
            val elapsedDelta = now.elapsedRealtimeMillis - prior.elapsedRealtimeMillis
            if (wallDelta < 0 || elapsedDelta < 0 || abs(wallDelta - elapsedDelta) > MAX_CLOCK_DRIFT_MILLIS) {
                return "Wall clock no longer matches monotonic time"
            }
        } else if (now.wallMillis < prior.wallMillis) {
            return "Wall clock moved backward across a reboot"
        }
        return null
    }
}
