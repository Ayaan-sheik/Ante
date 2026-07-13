package com.ayaan.gamblingmytime.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyLedgerDao {

    @Query("SELECT * FROM daily_ledger WHERE packageName = :packageName AND epochDay = :epochDay LIMIT 1")
    suspend fun getForDay(packageName: String, epochDay: Long): DailyLedger?

    @Query("SELECT * FROM daily_ledger WHERE epochDay = :epochDay")
    suspend fun getAllForDay(epochDay: Long): List<DailyLedger>

    @Query("SELECT * FROM daily_ledger WHERE packageName = :packageName AND epochDay = :epochDay LIMIT 1")
    fun observeForDay(packageName: String, epochDay: Long): Flow<DailyLedger?>

    @Query("SELECT * FROM daily_ledger WHERE epochDay = :epochDay")
    fun observeAllForDay(epochDay: Long): Flow<List<DailyLedger>>

    /** Every ledger row ever written — lifetime stats. */
    @Query("SELECT * FROM daily_ledger")
    fun observeAllRows(): Flow<List<DailyLedger>>

    /** Ledger rows for [sinceEpochDay] onward — e.g. a rolling last-7-days window. */
    @Query("SELECT * FROM daily_ledger WHERE epochDay >= :sinceEpochDay")
    fun observeSince(sinceEpochDay: Long): Flow<List<DailyLedger>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ledger: DailyLedger): Long

    @Update
    suspend fun update(ledger: DailyLedger)
}
