package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Last foreground attribution checkpoint. Keeping this in the encrypted database means a normal
 * process restart cannot silently discard the uncommitted polling interval.
 */
@Entity(tableName = "tracking_session")
data class TrackingSession(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val foregroundPackage: String?,
    val lastElapsedRealtimeMillis: Long,
    val lastWallMillis: Long,
    val bootCount: Int
) {
    companion object { const val SINGLETON_ID = 1 }
}
