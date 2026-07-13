package com.ayaan.gamblingmytime.domain.policy

import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.domain.time.TimeEvidence

object PolicyRules {
    const val MUTATION_COOLDOWN_MILLIS = 24 * 60 * 60 * 1000L

    fun eligibility(
        policy: GlobalPolicy?,
        evidence: TimeEvidence,
        protectionReady: Boolean,
        currentDayHasUsage: Boolean
    ): PolicyEligibility {
        if (!protectionReady) return PolicyEligibility.ProtectionIncomplete
        if (policy == null) return PolicyEligibility.Eligible
        if (!policy.clockTrusted) return PolicyEligibility.ClockUntrusted
        if (policy.lastMutationWallMillis > 0) {
            val elapsed = if (policy.lastMutationBootCount == evidence.bootCount) {
                evidence.elapsedRealtimeMillis - policy.lastMutationElapsedMillis
            } else {
                evidence.wallMillis - policy.lastMutationWallMillis
            }
            if (elapsed < MUTATION_COOLDOWN_MILLIS) {
                return PolicyEligibility.Cooldown(policy.lastMutationWallMillis + MUTATION_COOLDOWN_MILLIS)
            }
        }
        if (currentDayHasUsage) return PolicyEligibility.UsageAlreadyRecorded
        return PolicyEligibility.Eligible
    }
}
