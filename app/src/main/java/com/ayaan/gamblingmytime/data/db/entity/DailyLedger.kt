package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-app, per-day accounting of screen-time usage and gambling outcomes.
 * [epochDay] is the day identifier (e.g. java.time.LocalDate.toEpochDay()).
 *
 * Usage is tracked in [usedSeconds] (not minutes) so the foreground tracking
 * service can accrue sub-minute precision between its ~5s polls without losing
 * time to integer-minute rounding; minute-granularity values are derived from it.
 */
@Entity(tableName = "daily_ledger")
data class DailyLedger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val epochDay: Long,
    val usedSeconds: Long = 0,
    val wonMinutes: Int = 0,
    val lostMinutes: Int = 0,
    val busted: Boolean = false
) {
    val usedMinutes: Int
        get() = (usedSeconds / 60).toInt()
}
