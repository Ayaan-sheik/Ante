package com.ayaan.gamblingmytime.data.repository

import androidx.room.withTransaction
import com.ayaan.gamblingmytime.data.db.AppDatabase
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.PolicyMutation
import com.ayaan.gamblingmytime.domain.policy.PolicyCommitResult
import com.ayaan.gamblingmytime.domain.policy.PolicyDraft
import com.ayaan.gamblingmytime.domain.policy.PolicyEligibility
import com.ayaan.gamblingmytime.domain.policy.PolicyRules
import java.time.Instant
import java.time.ZoneId

class PolicyRepository(
    private val database: AppDatabase,
    private val clockIntegrity: ClockIntegrityRepository
) {
    suspend fun currentPolicy(): GlobalPolicy? = database.policyDao().getGlobalPolicy()

    suspend fun eligibility(protectionReady: Boolean): PolicyEligibility {
        clockIntegrity.reconcile()
        return database.withTransaction { eligibilityLocked(protectionReady) }
    }

    suspend fun commit(draft: PolicyDraft, protectionReady: Boolean): PolicyCommitResult {
        clockIntegrity.reconcile()
        return database.withTransaction {
            val eligibility = eligibilityLocked(protectionReady)
            if (eligibility != PolicyEligibility.Eligible) {
                return@withTransaction PolicyCommitResult.Rejected(eligibility)
            }
            require(draft.apps.map { it.packageName }.distinct().size == draft.apps.size)
            require(draft.apps.all { it.dailyLimitMinutes in 5..240 && it.dailyLimitMinutes % 5 == 0 })
            require(draft.winningsCapMultiplier in listOf(2.0, 3.0, 5.0))
            ZoneId.of(draft.zoneId)

            val evidence = clockIntegrity.currentEvidence()
            val policyDao = database.policyDao()
            val appDao = database.monitoredAppDao()
            val ledgerDao = database.dailyLedgerDao()
            val prior = policyDao.getGlobalPolicy() ?: GlobalPolicy(zoneId = draft.zoneId)
            val revision = prior.revision + 1
            val activeBefore = appDao.getAllActive().associateBy { it.packageName }
            val requested = draft.apps.associateBy { it.packageName }

            activeBefore.keys.filterNot(requested::containsKey).forEach { pkg ->
                appDao.retire(pkg, evidence.wallMillis)
            }
            val epochDay = Instant.ofEpochMilli(evidence.wallMillis).atZone(ZoneId.of(draft.zoneId)).toLocalDate().toEpochDay()
            draft.apps.forEach { item ->
                val existing = appDao.getByPackage(item.packageName)
                appDao.upsert(
                    MonitoredApp(
                        packageName = item.packageName,
                        appName = item.appName,
                        dailyLimitMinutes = item.dailyLimitMinutes,
                        active = true,
                        createdAtMillis = existing?.createdAtMillis?.takeIf { it > 0 } ?: evidence.wallMillis,
                        retiredAtMillis = null
                    )
                )
                if (item.importedUsageSeconds > 0 && ledgerDao.getForDay(item.packageName, epochDay) == null) {
                    ledgerDao.upsert(
                        DailyLedger(
                            packageName = item.packageName,
                            epochDay = epochDay,
                            usedSeconds = item.importedUsageSeconds,
                            importedSeconds = item.importedUsageSeconds,
                            firstUsageAtMillis = evidence.wallMillis,
                            updatedAtMillis = evidence.wallMillis,
                            busted = item.importedUsageSeconds >= item.dailyLimitMinutes * 60L
                        )
                    )
                }
            }
            policyDao.upsertGlobalPolicy(
                prior.copy(
                    revision = revision,
                    zoneId = draft.zoneId,
                    lastMutationWallMillis = evidence.wallMillis,
                    lastMutationElapsedMillis = evidence.elapsedRealtimeMillis,
                    lastMutationBootCount = evidence.bootCount,
                    winningsCapMultiplier = draft.winningsCapMultiplier,
                    clockTrusted = true
                )
            )
            policyDao.insertMutation(
                PolicyMutation(
                    revision = revision,
                    timestampMillis = evidence.wallMillis,
                    summary = "Committed ${draft.apps.size} active app policies"
                )
            )
            PolicyCommitResult.Applied(revision)
        }
    }

    private suspend fun eligibilityLocked(protectionReady: Boolean): PolicyEligibility {
        val evidence = clockIntegrity.currentEvidence()
        val policy = database.policyDao().getGlobalPolicy()
        val zone = ZoneId.of(policy?.zoneId ?: evidence.systemZoneId)
        val epochDay = Instant.ofEpochMilli(evidence.wallMillis).atZone(zone).toLocalDate().toEpochDay()
        return PolicyRules.eligibility(
            policy = policy,
            evidence = evidence,
            protectionReady = protectionReady,
            currentDayHasUsage = database.dailyLedgerDao().getAllForDay(epochDay).any { it.usedSeconds > 0 }
        )
    }

}
