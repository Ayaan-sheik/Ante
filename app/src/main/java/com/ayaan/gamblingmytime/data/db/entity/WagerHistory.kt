package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A single record of a casino wager: minutes staked and minutes won/lost as a result.
 * A negative [outcomeMinutes] represents a loss, positive represents a win.
 */
@Entity(tableName = "wager_history")
data class WagerHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val timestamp: Long,
    val game: String,
    val wagerMinutes: Int,
    val outcomeMinutes: Int
)
