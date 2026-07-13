package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.ZoneId

@Entity(tableName = "global_policy")
data class GlobalPolicy(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val revision: Long = 0L,
    val zoneId: String = ZoneId.systemDefault().id,
    val pendingZoneId: String? = null,
    val pendingZoneEffectiveAtMillis: Long? = null,
    val lastMutationWallMillis: Long = 0L,
    val lastMutationElapsedMillis: Long = 0L,
    val lastMutationBootCount: Int = 0,
    val winningsCapMultiplier: Double = 3.0,
    val clockTrusted: Boolean = true
) {
    companion object { const val SINGLETON_ID = 1 }
}
