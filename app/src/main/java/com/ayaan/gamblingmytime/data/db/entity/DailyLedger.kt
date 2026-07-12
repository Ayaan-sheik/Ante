package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-app, per-day accounting of screen-time usage and gambling outcomes.
 * [epochDay] is the day identifier (e.g. java.time.LocalDate.toEpochDay()).
 */
@Entity(tableName = "daily_ledger")
data class DailyLedger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val epochDay: Long,
    val usedMinutes: Int = 0,
    val wonMinutes: Int = 0,
    val lostMinutes: Int = 0,
    val busted: Boolean = false
)
