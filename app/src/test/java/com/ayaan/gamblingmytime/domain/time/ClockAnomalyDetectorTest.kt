package com.ayaan.gamblingmytime.domain.time

import com.ayaan.gamblingmytime.data.db.entity.ClockCheckpoint
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClockAnomalyDetectorTest {
    private val prior = ClockCheckpoint(1, 1_000_000, 500_000, 3, "UTC", 1_000_000)

    @Test fun `matching wall and elapsed deltas are trusted`() {
        assertNull(ClockAnomalyDetector.reason(prior, TimeEvidence(1_060_000, 560_000, 3, "UTC"), false))
    }

    @Test fun `large wall jump in same boot is anomalous`() {
        assertNotNull(ClockAnomalyDetector.reason(prior, TimeEvidence(9_000_000, 560_000, 3, "UTC"), false))
    }

    @Test fun `backward wall clock across reboot is anomalous`() {
        assertNotNull(ClockAnomalyDetector.reason(prior, TimeEvidence(900_000, 1_000, 4, "UTC"), false))
    }

    @Test fun `explicit time change is anomalous`() {
        assertNotNull(ClockAnomalyDetector.reason(prior, TimeEvidence(1_060_000, 560_000, 3, "UTC"), true))
    }

    @Test fun `manual time mode is anomalous even after reboot`() {
        assertNotNull(
            ClockAnomalyDetector.reason(
                prior,
                TimeEvidence(9_000_000, 1_000, 4, "UTC", automaticTimeEnabled = false),
                false
            )
        )
    }
}
