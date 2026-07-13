package com.ayaan.gamblingmytime.data.repository

import androidx.room.withTransaction
import com.ayaan.gamblingmytime.data.db.AppDatabase
import com.ayaan.gamblingmytime.data.db.entity.ClockCheckpoint
import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.domain.time.TimeEvidence
import com.ayaan.gamblingmytime.domain.time.TimeEvidenceProvider
import com.ayaan.gamblingmytime.domain.time.ClockAnomalyDetector

data class ClockIntegrityState(val trusted: Boolean, val reason: String? = null)

class ClockIntegrityRepository(
    private val database: AppDatabase,
    private val time: TimeEvidenceProvider
) {
    suspend fun reconcile(explicitTimeChange: Boolean = false): ClockIntegrityState = database.withTransaction {
        val dao = database.policyDao()
        val now = time.now()
        val prior = dao.getClockCheckpoint()
        var anomaly = prior?.anomalyReason

        anomaly = ClockAnomalyDetector.reason(prior, now, explicitTimeChange) ?: anomaly

        val anomalyStarted = when {
            anomaly == null -> null
            prior?.anomalyReason != null && prior.bootCount == now.bootCount ->
                prior.anomalyStartedElapsedMillis ?: prior.elapsedRealtimeMillis
            else -> now.elapsedRealtimeMillis
        }
        val coherentFor = if (anomaly != null && anomalyStarted != null) {
            now.elapsedRealtimeMillis - anomalyStarted
        } else 0L
        if (anomaly != null && coherentFor >= TRUST_RECOVERY_MILLIS) anomaly = null

        dao.upsertClockCheckpoint(
            ClockCheckpoint(
                wallMillis = now.wallMillis,
                elapsedRealtimeMillis = now.elapsedRealtimeMillis,
                bootCount = now.bootCount,
                zoneId = now.systemZoneId,
                trustedSinceWallMillis = if (anomaly == null) {
                    prior?.trustedSinceWallMillis ?: now.wallMillis
                } else now.wallMillis,
                anomalyStartedElapsedMillis = if (anomaly == null) null else anomalyStarted,
                anomalyReason = anomaly
            )
        )
        val policy = dao.getGlobalPolicy() ?: GlobalPolicy(zoneId = now.systemZoneId)
        dao.upsertGlobalPolicy(policy.copy(clockTrusted = anomaly == null))
        ClockIntegrityState(anomaly == null, anomaly)
    }

    fun currentEvidence(): TimeEvidence = time.now()

    companion object {
        const val TRUST_RECOVERY_MILLIS = 24 * 60 * 60 * 1000L
    }
}
