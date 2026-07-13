package com.ayaan.gamblingmytime.domain.economy

import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp

/**
 * Pure-Kotlin domain logic for the screen-time-as-bankroll economy. Contains no Android or
 * Room dependencies so it is directly unit-testable; [com.ayaan.gamblingmytime.data.repository.EconomyRepository]
 * is the Android-facing adapter that wires this to DAOs and a real clock.
 */
object ScreenTimeEconomy {

    /** Projects a [MonitoredApp] + (possibly absent) today's [DailyLedger] into an [EconomyState]. */
    fun stateFor(app: MonitoredApp, ledger: DailyLedger?): EconomyState = EconomyState(
        packageName = app.packageName,
        appName = app.appName,
        dailyLimitMinutes = app.dailyLimitMinutes,
        usedSeconds = ledger?.usedSeconds ?: 0L,
        wonMinutes = ledger?.wonMinutes ?: 0,
        lostMinutes = ledger?.lostMinutes ?: 0,
        busted = ledger?.busted ?: false
    )

    /**
     * Returns the ledger row that should be used for [epochDay]. If [existing] belongs to a
     * different (earlier) day, a fresh, blank ledger is returned instead — this is the day
     * rollover: nothing needs to be explicitly "reset", a new epochDay just starts a new row.
     */
    fun ledgerForToday(existing: DailyLedger?, packageName: String, epochDay: Long): DailyLedger {
        if (existing != null && existing.epochDay == epochDay) return existing
        return DailyLedger(packageName = packageName, epochDay = epochDay)
    }

    /** Accrues elapsed foreground time (seconds) onto a ledger. */
    fun accrueUsage(ledger: DailyLedger, elapsedSeconds: Long): DailyLedger {
        if (elapsedSeconds <= 0) return ledger
        return ledger.copy(usedSeconds = ledger.usedSeconds + elapsedSeconds)
    }

    /** Applies a casino wager outcome: positive [outcomeMinutes] is a win, negative is a loss. */
    fun applyWagerResult(ledger: DailyLedger, outcomeMinutes: Int): DailyLedger = when {
        outcomeMinutes > 0 -> ledger.copy(wonMinutes = ledger.wonMinutes + outcomeMinutes)
        outcomeMinutes < 0 -> ledger.copy(lostMinutes = ledger.lostMinutes - outcomeMinutes)
        else -> ledger
    }

    /** Sets the persisted busted flag once remaining bankroll has hit zero. Never un-busts. */
    fun applyBustCheck(ledger: DailyLedger, dailyLimitMinutes: Int): DailyLedger {
        if (ledger.busted) return ledger
        val remaining = maxOf(0L, (dailyLimitMinutes + ledger.wonMinutes - ledger.lostMinutes) * 60L - ledger.usedSeconds)
        return if (remaining <= 0) ledger.copy(busted = true) else ledger
    }

    /** Result of applying a wager once the winnings cap has been considered. */
    data class WagerApplication(
        val ledger: DailyLedger,
        /** The outcome actually applied, after clamping a win against the table limit. */
        val appliedOutcomeMinutes: Int,
        /** True if a win had to be reduced (or zeroed) to respect the winnings cap. */
        val clamped: Boolean
    )

    /**
     * Applies a casino wager outcome, enforcing that today's total bankroll (dailyLimit + won -
     * lost, i.e. before subtracting usage) never exceeds [winningsCapMultiplier] * dailyLimit.
     * Losses (and pushes) are never clamped — only wins can be capped ("table limit").
     */
    fun applyWagerResultWithCap(
        ledger: DailyLedger,
        dailyLimitMinutes: Int,
        outcomeMinutes: Int,
        winningsCapMultiplier: Double
    ): WagerApplication {
        if (outcomeMinutes <= 0) {
            return WagerApplication(applyWagerResult(ledger, outcomeMinutes), outcomeMinutes, clamped = false)
        }
        val cap = (dailyLimitMinutes * winningsCapMultiplier).toInt()
        val currentBankroll = dailyLimitMinutes + ledger.wonMinutes - ledger.lostMinutes
        val allowed = (cap - currentBankroll).coerceAtLeast(0)
        val applied = minOf(outcomeMinutes, allowed)
        return WagerApplication(
            ledger = applyWagerResult(ledger, applied),
            appliedOutcomeMinutes = applied,
            clamped = applied < outcomeMinutes
        )
    }
}
