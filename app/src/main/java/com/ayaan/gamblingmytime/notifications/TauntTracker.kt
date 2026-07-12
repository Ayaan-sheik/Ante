package com.ayaan.gamblingmytime.notifications

import android.content.Context
import java.time.LocalDate

/**
 * Tiny plain-SharedPreferences guard so the low-time taunt notification fires at most once per
 * app per calendar day, even though [com.ayaan.gamblingmytime.tracking.UsageTrackingService]
 * polls every ~5s while an app sits in the low-time window. Deliberately not routed through
 * [com.ayaan.gamblingmytime.data.settings.SettingsStore] (DataStore) — this needs a synchronous
 * check-and-set from inside a tight poll loop, not a Flow.
 */
object TauntTracker {

    private const val PREFS_NAME = "gamblingmytime_taunts"

    /** Returns true (and records it) the first time this is called for [packageName] on a given
     * day; returns false on subsequent calls the same day. */
    fun markLowTimeTauntedIfNeeded(context: Context, packageName: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "low_time_$packageName"
        val today = LocalDate.now().toEpochDay()
        val lastTauntedEpochDay = prefs.getLong(key, Long.MIN_VALUE)
        if (lastTauntedEpochDay == today) return false
        prefs.edit().putLong(key, today).apply()
        return true
    }
}
