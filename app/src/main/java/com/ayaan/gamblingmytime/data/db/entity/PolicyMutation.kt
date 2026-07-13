package com.ayaan.gamblingmytime.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "policy_mutations")
data class PolicyMutation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val revision: Long,
    val timestampMillis: Long,
    val summary: String
)
