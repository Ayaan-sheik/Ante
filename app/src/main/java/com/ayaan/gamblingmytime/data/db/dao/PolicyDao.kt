package com.ayaan.gamblingmytime.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ayaan.gamblingmytime.data.db.entity.ClockCheckpoint
import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.data.db.entity.PolicyMutation
import com.ayaan.gamblingmytime.data.db.entity.ProtectionEvent
import com.ayaan.gamblingmytime.data.db.entity.TrackingSession
import kotlinx.coroutines.flow.Flow

@Dao
interface PolicyDao {
    @Query("SELECT * FROM global_policy WHERE id = 1")
    fun observeGlobalPolicy(): Flow<GlobalPolicy?>

    @Query("SELECT * FROM global_policy WHERE id = 1")
    suspend fun getGlobalPolicy(): GlobalPolicy?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalPolicy(policy: GlobalPolicy)

    @Query("SELECT * FROM clock_checkpoint WHERE id = 1")
    suspend fun getClockCheckpoint(): ClockCheckpoint?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClockCheckpoint(checkpoint: ClockCheckpoint)

    @Insert
    suspend fun insertMutation(mutation: PolicyMutation)

    @Insert
    suspend fun insertProtectionEvent(event: ProtectionEvent)

    @Query("SELECT * FROM tracking_session WHERE id = 1")
    suspend fun getTrackingSession(): TrackingSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackingSession(session: TrackingSession)
}
