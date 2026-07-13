package com.ayaan.gamblingmytime.domain.time

import com.ayaan.gamblingmytime.data.db.entity.TrackingSession

/** Pure monotonic attribution rule shared by production tracking and restart tests. */
object TrackingAttribution {
    fun elapsedSeconds(
        prior: TrackingSession?,
        now: TimeEvidence,
        maximumDirectMillis: Long
    ): Long {
        if (prior == null || prior.foregroundPackage == null) return 0L
        if (prior.bootCount != now.bootCount) return 0L
        if (now.elapsedRealtimeMillis < prior.lastElapsedRealtimeMillis) return 0L
        return (now.elapsedRealtimeMillis - prior.lastElapsedRealtimeMillis)
            .coerceAtMost(maximumDirectMillis)
            .div(1_000L)
    }
}
