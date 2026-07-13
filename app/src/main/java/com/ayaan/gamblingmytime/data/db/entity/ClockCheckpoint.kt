package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clock_checkpoint")
data class ClockCheckpoint(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val wallMillis: Long,
    val elapsedRealtimeMillis: Long,
    val bootCount: Int,
    val zoneId: String,
    val trustedSinceWallMillis: Long,
    val anomalyStartedElapsedMillis: Long? = null,
    val anomalyReason: String? = null
) {
    companion object { const val SINGLETON_ID = 1 }
}
