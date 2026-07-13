package com.ayaan.gamblingmytime.domain.economy

/**
 * Computed, read-only snapshot of a monitored app's screen-time "bankroll" for a single day.
 * Pure data — no Android/DB types — so it can be produced and asserted on in plain unit tests.
 */
data class EconomyState(
    val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int,
    val usedSeconds: Long,
    val wonMinutes: Int,
    val lostMinutes: Int,
    val busted: Boolean
) {
    /** Whole minutes of screen time already consumed today. */
    val usedMinutes: Int
        get() = (usedSeconds / 60).toInt()

    /** Exact authoritative balance. Usage is never rounded down for blocking. */
    val remainingSeconds: Long
        get() = maxOf(0L, (dailyLimitMinutes + wonMinutes - lostMinutes) * 60L - usedSeconds)

    /** Human-friendly whole-minute display, rounded up while partial time remains. */
    val remainingMinutes: Int
        get() = ((remainingSeconds + 59) / 60).toInt()

    /** Whole minutes that can safely be placed at risk. */
    val wagerableMinutes: Int
        get() = (remainingSeconds / 60).toInt()

    /** True once the bankroll has hit zero, even if the persisted [busted] flag hasn't caught up yet. */
    val isBusted: Boolean
        get() = busted || remainingSeconds <= 0

    /** Whether the user is currently allowed to place a casino wager against this app's bankroll. */
    val canWager: Boolean
        get() = !isBusted && wagerableMinutes > 0

    /** Fraction in [0, 1] of the daily limit consumed, for progress bars. */
    val usedFraction: Float
        get() = if (dailyLimitMinutes <= 0) 1f
        else (usedSeconds.toFloat() / (dailyLimitMinutes * 60f)).coerceIn(0f, 1f)
}
