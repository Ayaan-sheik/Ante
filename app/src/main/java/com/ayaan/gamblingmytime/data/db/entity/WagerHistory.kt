package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

/**
 * A single record of a casino wager: minutes staked and minutes won/lost as a result.
 * A negative [outcomeMinutes] represents a loss, positive represents a win.
 */
@Entity(
    tableName = "wager_history",
    indices = [Index(value = ["roundId"], unique = true)]
)
data class WagerHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val timestamp: Long,
    val game: String,
    val wagerMinutes: Int,
    val outcomeMinutes: Int,
    /** Stable idempotency key. Null only for records migrated from pre-Ante versions. */
    val roundId: String? = null,
    val rulesVersion: Int = 1,
    val disclosedOdds: String = "legacy"
)
