package com.ayaan.gamblingmytime.domain.policy

import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.domain.time.TimeEvidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyRulesTest {
    private val now = TimeEvidence(200_000_000L, 100_000_000L, 7, "Asia/Kolkata")

    @Test fun `incomplete protection always rejects mutation`() {
        assertEquals(
            PolicyEligibility.ProtectionIncomplete,
            PolicyRules.eligibility(null, now, protectionReady = false, currentDayHasUsage = false)
        )
    }

    @Test fun `usage locks the global policy after cooldown`() {
        val policy = GlobalPolicy(lastMutationWallMillis = 1, lastMutationElapsedMillis = 1, lastMutationBootCount = 7)
        assertEquals(
            PolicyEligibility.UsageAlreadyRecorded,
            PolicyRules.eligibility(policy, now, protectionReady = true, currentDayHasUsage = true)
        )
    }

    @Test fun `same boot cooldown uses monotonic time`() {
        val policy = GlobalPolicy(
            lastMutationWallMillis = now.wallMillis - PolicyRules.MUTATION_COOLDOWN_MILLIS * 2,
            lastMutationElapsedMillis = now.elapsedRealtimeMillis - 60_000,
            lastMutationBootCount = now.bootCount
        )
        val result = PolicyRules.eligibility(policy, now, protectionReady = true, currentDayHasUsage = false)
        assertTrue(result is PolicyEligibility.Cooldown)
    }

    @Test fun `untrusted clock rejects otherwise eligible mutation`() {
        assertEquals(
            PolicyEligibility.ClockUntrusted,
            PolicyRules.eligibility(GlobalPolicy(clockTrusted = false), now, true, false)
        )
    }
}
