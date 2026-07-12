package com.ayaan.gamblingmytime.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ayaan.gamblingmytime.data.db.dao.DailyLedgerDao
import com.ayaan.gamblingmytime.data.db.dao.MonitoredAppDao
import com.ayaan.gamblingmytime.data.db.dao.WagerHistoryDao
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory

@Database(
    entities = [MonitoredApp::class, DailyLedger::class, WagerHistory::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun dailyLedgerDao(): DailyLedgerDao
    abstract fun wagerHistoryDao(): WagerHistoryDao

    companion object {
        const val DATABASE_NAME = "gamblingmytime.db"
    }
}
