package com.ayaan.gamblingmytime.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ayaan.gamblingmytime.data.db.dao.DailyLedgerDao
import com.ayaan.gamblingmytime.data.db.dao.MonitoredAppDao
import com.ayaan.gamblingmytime.data.db.dao.PolicyDao
import com.ayaan.gamblingmytime.data.db.dao.WagerHistoryDao
import com.ayaan.gamblingmytime.data.db.entity.ClockCheckpoint
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.GlobalPolicy
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.PolicyMutation
import com.ayaan.gamblingmytime.data.db.entity.ProtectionEvent
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory
import com.ayaan.gamblingmytime.data.db.entity.TrackingSession

@Database(
    entities = [
        MonitoredApp::class,
        DailyLedger::class,
        WagerHistory::class,
        GlobalPolicy::class,
        ClockCheckpoint::class,
        PolicyMutation::class,
        ProtectionEvent::class,
        TrackingSession::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun dailyLedgerDao(): DailyLedgerDao
    abstract fun wagerHistoryDao(): WagerHistoryDao
    abstract fun policyDao(): PolicyDao

    companion object { const val DATABASE_NAME = "gamblingmytime.db" }
}
