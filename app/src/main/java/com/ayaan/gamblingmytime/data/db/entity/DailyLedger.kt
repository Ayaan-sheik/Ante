package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

/**
 * Per-app, per-day accounting of screen-time usage and gambling outcomes.
 * [epochDay] is the day identifier (e.g. java.time.LocalDate.toEpochDay()).
 *
 * Usage is tracked in [usedSeconds] (not minutes) so the foreground tracking
 * service can accrue sub-minute precision between its ~5s polls without losing
 * time to integer-minute rounding; minute-granularity values are derived from it.
 */
@Entity(
    tableName = "daily_ledger",
    indices = [Index(value = ["packageName", "epochDay"], unique = true)]
)
data class DailyLedger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val epochDay: Long,
    val usedSeconds: Long = 0,
    val wonMinutes: Int = 0,
    val lostMinutes: Int = 0,
    val busted: Boolean = false,
    /** Usage found before a newly selected app's policy was committed. Included in usedSeconds. */
    val importedSeconds: Long = 0L,
    val firstUsageAtMillis: Long? = null,
    val updatedAtMillis: Long = 0L
) {
    val usedMinutes: Int
        get() = (usedSeconds / 60).toInt()
}
