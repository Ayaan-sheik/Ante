package com.ayaan.gamblingmytime.domain.time

import com.ayaan.gamblingmytime.data.db.entity.TrackingSession
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackingAttributionTest {
    private val prior = TrackingSession(
        foregroundPackage = "example.app",
        lastElapsedRealtimeMillis = 100_000L,
        lastWallMillis = 1_000_000L,
        bootCount = 4
    )

    @Test fun `same boot uses monotonic delta even when wall clock moves`() {
        val now = TimeEvidence(10L, 105_500L, 4, "UTC")
        assertEquals(5L, TrackingAttribution.elapsedSeconds(prior, now, 30_000L))
    }

    @Test fun `service restart gap is capped until UsageStats reconciliation`() {
        val now = TimeEvidence(9_000_000L, 4_000_000L, 4, "UTC")
        assertEquals(30L, TrackingAttribution.elapsedSeconds(prior, now, 30_000L))
    }

    @Test fun `reboot never compares elapsed realtime from different boots`() {
        val now = TimeEvidence(1_100_000L, 2_000L, 5, "UTC")
        assertEquals(0L, TrackingAttribution.elapsedSeconds(prior, now, 30_000L))
    }

    @Test fun `no foreground package accrues nothing`() {
        val idle = prior.copy(foregroundPackage = null)
        val now = TimeEvidence(1_005_000L, 105_000L, 4, "UTC")
        assertEquals(0L, TrackingAttribution.elapsedSeconds(idle, now, 30_000L))
    }
}
