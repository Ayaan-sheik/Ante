package com.ayaan.gamblingmytime.domain.policy

import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp

data class PolicyAppDraft(
    val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int,
    val importedUsageSeconds: Long = 0L
)

data class PolicyDraft(
    val apps: List<PolicyAppDraft>,
    val zoneId: String,
    val winningsCapMultiplier: Double
)

sealed interface PolicyEligibility {
    data object Eligible : PolicyEligibility
    data class Cooldown(val eligibleAtMillis: Long) : PolicyEligibility
    data object UsageAlreadyRecorded : PolicyEligibility
    data object ClockUntrusted : PolicyEligibility
    data object ProtectionIncomplete : PolicyEligibility
}

data class PolicySnapshot(
    val revision: Long,
    val zoneId: String,
    val apps: List<MonitoredApp>,
    val eligibility: PolicyEligibility
)

sealed interface PolicyCommitResult {
    data class Applied(val revision: Long) : PolicyCommitResult
    data class Rejected(val reason: PolicyEligibility) : PolicyCommitResult
}
