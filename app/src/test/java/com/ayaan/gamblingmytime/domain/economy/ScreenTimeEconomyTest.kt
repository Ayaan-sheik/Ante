package com.ayaan.gamblingmytime.domain.economy

import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeEconomyTest {

    private val app = MonitoredApp(
        packageName = "com.example.doomscroll",
        appName = "Doomscroll",
        dailyLimitMinutes = 30
    )

    // --- remaining-minute math -------------------------------------------------

    @Test
    fun `remaining minutes with no usage equals daily limit`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 0))
        assertEquals(30, state.remainingMinutes)
    }

    @Test
    fun `remaining minutes subtracts used minutes`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 10 * 60))
        assertEquals(20, state.remainingMinutes)
    }

    @Test
    fun `winnings increase remaining minutes`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 10 * 60, wonMinutes = 15))
        assertEquals(35, state.remainingMinutes)
    }

    @Test
    fun `losses decrease remaining minutes beyond usage`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 5 * 60, lostMinutes = 10))
        assertEquals(15, state.remainingMinutes)
    }

    @Test
    fun `wins and losses combine with usage`() {
        val state = ScreenTimeEconomy.stateFor(
            app,
            ledger(usedSeconds = 5 * 60, wonMinutes = 20, lostMinutes = 8)
        )
        // 30 + 20 - 8 - 5 = 37
        assertEquals(37, state.remainingMinutes)
    }

    @Test
    fun `sub-minute usage does not round up against the player`() {
        // 59 seconds used should still floor to 0 used minutes, not 1.
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 59))
        assertEquals(0, state.usedMinutes)
        assertEquals(30, state.remainingMinutes)
    }

    // --- floor at zero -----------------------------------------------------------

    @Test
    fun `remaining minutes floors at zero when usage exceeds limit`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 90 * 60))
        assertEquals(0, state.remainingMinutes)
    }

    @Test
    fun `remaining minutes floors at zero when losses exceed limit`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 0, lostMinutes = 100))
        assertEquals(0, state.remainingMinutes)
    }

    @Test
    fun `remaining minutes never goes negative even with large losses and usage`() {
        val state = ScreenTimeEconomy.stateFor(
            app,
            ledger(usedSeconds = 40 * 60, wonMinutes = 5, lostMinutes = 50)
        )
        assertEquals(0, state.remainingMinutes)
    }

    // --- busted / canWager logic ---------------------------------------------------

    @Test
    fun `not busted while remaining minutes above zero`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 10 * 60))
        assertFalse(state.isBusted)
        assertTrue(state.canWager)
    }

    @Test
    fun `busted flag is respected even if remaining math would allow more`() {
        // Explicit busted=true should stick regardless of what the arithmetic says.
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 0, busted = true))
        assertTrue(state.isBusted)
        assertFalse(state.canWager)
    }

    @Test
    fun `hitting zero remaining minutes implies busted even without the persisted flag`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 30 * 60, busted = false))
        assertTrue(state.isBusted)
        assertFalse(state.canWager)
    }

    @Test
    fun `applyBustCheck sets busted flag once remaining hits zero`() {
        val busted = ScreenTimeEconomy.applyBustCheck(
            ledger(usedSeconds = 30 * 60, busted = false),
            dailyLimitMinutes = 30
        )
        assertTrue(busted.busted)
    }

    @Test
    fun `applyBustCheck leaves ledger alone while bankroll remains`() {
        val notBusted = ScreenTimeEconomy.applyBustCheck(
            ledger(usedSeconds = 10 * 60, busted = false),
            dailyLimitMinutes = 30
        )
        assertFalse(notBusted.busted)
    }

    @Test
    fun `applyBustCheck never un-busts a ledger`() {
        // Even if a win would mathematically restore bankroll, once busted stays busted for the day.
        val stillBusted = ScreenTimeEconomy.applyBustCheck(
            ledger(usedSeconds = 0, wonMinutes = 100, busted = true),
            dailyLimitMinutes = 30
        )
        assertTrue(stillBusted.busted)
    }

    // --- accrual / wager application -----------------------------------------------

    @Test
    fun `accrueUsage adds elapsed seconds`() {
        val updated = ScreenTimeEconomy.accrueUsage(ledger(usedSeconds = 60), elapsedSeconds = 45)
        assertEquals(105L, updated.usedSeconds)
    }

    @Test
    fun `accrueUsage ignores non-positive elapsed time`() {
        val original = ledger(usedSeconds = 60)
        assertEquals(original, ScreenTimeEconomy.accrueUsage(original, elapsedSeconds = 0))
        assertEquals(original, ScreenTimeEconomy.accrueUsage(original, elapsedSeconds = -5))
    }

    @Test
    fun `applyWagerResult positive outcome adds to wonMinutes`() {
        val updated = ScreenTimeEconomy.applyWagerResult(ledger(), outcomeMinutes = 12)
        assertEquals(12, updated.wonMinutes)
        assertEquals(0, updated.lostMinutes)
    }

    @Test
    fun `applyWagerResult negative outcome adds to lostMinutes as a positive magnitude`() {
        val updated = ScreenTimeEconomy.applyWagerResult(ledger(), outcomeMinutes = -7)
        assertEquals(0, updated.wonMinutes)
        assertEquals(7, updated.lostMinutes)
    }

    // --- day rollover ------------------------------------------------------------

    @Test
    fun `ledgerForToday reuses existing ledger for the same epoch day`() {
        val existing = ledger(usedSeconds = 500, epochDay = 20000)
        val result = ScreenTimeEconomy.ledgerForToday(existing, app.packageName, epochDay = 20000)
        assertEquals(existing, result)
    }

    @Test
    fun `ledgerForToday starts a fresh ledger when the epoch day has advanced`() {
        val yesterday = ledger(
            usedSeconds = 30 * 60,
            wonMinutes = 5,
            lostMinutes = 40,
            busted = true,
            epochDay = 20000
        )
        val today = ScreenTimeEconomy.ledgerForToday(yesterday, app.packageName, epochDay = 20001)

        assertEquals(20001L, today.epochDay)
        assertEquals(0L, today.usedSeconds)
        assertEquals(0, today.wonMinutes)
        assertEquals(0, today.lostMinutes)
        assertFalse(today.busted)
    }

    @Test
    fun `ledgerForToday with no existing ledger creates a blank one`() {
        val today = ScreenTimeEconomy.ledgerForToday(null, app.packageName, epochDay = 12345)
        assertEquals(app.packageName, today.packageName)
        assertEquals(12345L, today.epochDay)
        assertEquals(0L, today.usedSeconds)
    }

    @Test
    fun `fresh day state reflects the full daily limit as remaining`() {
        val today = ScreenTimeEconomy.ledgerForToday(
            ledger(usedSeconds = 30 * 60, busted = true, epochDay = 1),
            app.packageName,
            epochDay = 2
        )
        val state = ScreenTimeEconomy.stateFor(app, today)
        assertEquals(30, state.remainingMinutes)
        assertFalse(state.isBusted)
    }

    @Test
    fun `partial final minute is displayed but cannot be wagered`() {
        val state = ScreenTimeEconomy.stateFor(app, ledger(usedSeconds = 30 * 60L - 1L))
        assertEquals(1L, state.remainingSeconds)
        assertEquals(1, state.remainingMinutes)
        assertEquals(0, state.wagerableMinutes)
        assertFalse(state.canWager)
        assertFalse(state.isBusted)
    }

    // --- winnings cap clamping -----------------------------------------------------

    @Test
    fun `win under the cap is applied in full`() {
        // dailyLimit 30, cap multiplier 3 => cap 90. Currently at 30 (no prior wins/losses), win 20 -> 50, under cap.
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            ledger(), dailyLimitMinutes = 30, outcomeMinutes = 20, winningsCapMultiplier = 3.0
        )
        assertEquals(20, application.appliedOutcomeMinutes)
        assertFalse(application.clamped)
        assertEquals(20, application.ledger.wonMinutes)
    }

    @Test
    fun `win that would exceed the cap is clamped to the remaining headroom`() {
        // cap = 30*3 = 90. Already won 70 (bankroll 100)... wait bankroll = 30+70 = 100 > cap already;
        // use a case where prior bankroll is under cap and the new win would push over it.
        val existing = ledger(wonMinutes = 55) // bankroll = 30 + 55 = 85, cap = 90, headroom = 5
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            existing, dailyLimitMinutes = 30, outcomeMinutes = 20, winningsCapMultiplier = 3.0
        )
        assertEquals(5, application.appliedOutcomeMinutes)
        assertTrue(application.clamped)
        assertEquals(60, application.ledger.wonMinutes) // 55 + 5
    }

    @Test
    fun `win is fully zeroed once bankroll already sits at or above the cap`() {
        val existing = ledger(wonMinutes = 60) // bankroll = 90 == cap
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            existing, dailyLimitMinutes = 30, outcomeMinutes = 10, winningsCapMultiplier = 3.0
        )
        assertEquals(0, application.appliedOutcomeMinutes)
        assertTrue(application.clamped)
    }

    @Test
    fun `losses are never clamped by the winnings cap`() {
        val existing = ledger(wonMinutes = 60)
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            existing, dailyLimitMinutes = 30, outcomeMinutes = -15, winningsCapMultiplier = 3.0
        )
        assertEquals(-15, application.appliedOutcomeMinutes)
        assertFalse(application.clamped)
        assertEquals(15, application.ledger.lostMinutes)
    }

    @Test
    fun `push is never clamped`() {
        val existing = ledger(wonMinutes = 60)
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            existing, dailyLimitMinutes = 30, outcomeMinutes = 0, winningsCapMultiplier = 3.0
        )
        assertEquals(0, application.appliedOutcomeMinutes)
        assertFalse(application.clamped)
    }

    @Test
    fun `higher cap multiplier allows a larger bankroll before clamping kicks in`() {
        val existing = ledger(wonMinutes = 60) // bankroll 90
        val application = ScreenTimeEconomy.applyWagerResultWithCap(
            existing, dailyLimitMinutes = 30, outcomeMinutes = 20, winningsCapMultiplier = 5.0 // cap 150
        )
        assertEquals(20, application.appliedOutcomeMinutes)
        assertFalse(application.clamped)
    }

    private fun ledger(
        usedSeconds: Long = 0,
        wonMinutes: Int = 0,
        lostMinutes: Int = 0,
        busted: Boolean = false,
        epochDay: Long = 19000
    ) = DailyLedger(
        packageName = app.packageName,
        epochDay = epochDay,
        usedSeconds = usedSeconds,
        wonMinutes = wonMinutes,
        lostMinutes = lostMinutes,
        busted = busted
    )
}
