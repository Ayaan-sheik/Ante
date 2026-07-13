package com.ayaan.gamblingmytime.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface WagerHistoryDao {

    @Query("SELECT * FROM wager_history WHERE packageName = :packageName ORDER BY timestamp DESC")
    fun observeForApp(packageName: String): Flow<List<WagerHistory>>

    @Query("SELECT * FROM wager_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WagerHistory>>

    @Insert
    suspend fun insert(wager: WagerHistory): Long

    @Query("SELECT * FROM wager_history WHERE roundId = :roundId LIMIT 1")
    suspend fun getByRoundId(roundId: String): WagerHistory?
}
