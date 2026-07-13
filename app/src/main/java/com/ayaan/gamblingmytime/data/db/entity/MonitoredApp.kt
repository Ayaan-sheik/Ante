package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * An app the user has chosen to monitor/gate with a daily screen-time budget.
 */
@Entity(tableName = "monitored_apps")
data class MonitoredApp(
    @PrimaryKey val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int,
    /** Retired policies remain in storage so remove/re-add never resets history or today's lock. */
    val active: Boolean = true,
    val createdAtMillis: Long = 0L,
    val retiredAtMillis: Long? = null
)
