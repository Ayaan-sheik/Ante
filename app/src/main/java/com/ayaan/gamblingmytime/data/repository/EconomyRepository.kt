package com.ayaan.gamblingmytime.data.repository

import com.ayaan.gamblingmytime.data.db.dao.DailyLedgerDao
import com.ayaan.gamblingmytime.data.db.dao.MonitoredAppDao
import com.ayaan.gamblingmytime.data.db.dao.WagerHistoryDao
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory
import com.ayaan.gamblingmytime.data.settings.SettingsStore
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.domain.economy.ScreenTimeEconomy
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Result of a settled casino wager, for the calling game screen to react to. */
data class WagerOutcome(
    /** The outcome actually applied to the ledger, after winnings-cap clamping. */
    val appliedOutcomeMinutes: Int,
    /** True if a win had to be reduced to respect the table limit (winnings cap). */
    val clamped: Boolean,
    /** True if this wager result busted the app for the rest of the day. */
    val busted: Boolean
)

/** A [WagerHistory] row joined with the app's display name, for the history screen. */
data class WagerHistoryEntry(
    val id: Long,
    val packageName: String,
    val appName: String,
    val timestamp: Long,
    val game: String,
    val wagerMinutes: Int,
    val outcomeMinutes: Int
)

/**
 * Bridges the Room DAOs and the pure [ScreenTimeEconomy] domain logic. This is the single
 * place that knows "today" (via an injectable [clock], defaulting to the system clock/zone)
 * and is responsible for read-modify-write cycles against the day-keyed ledger table.
 */
class EconomyRepository(
    private val monitoredAppDao: MonitoredAppDao,
    private val dailyLedgerDao: DailyLedgerDao,
    private val wagerHistoryDao: WagerHistoryDao,
    private val settingsStore: SettingsStore,
    private val clock: Clock = Clock.systemDefaultZone()
) {

    private fun todayEpochDay(): Long = LocalDate.now(clock).toEpochDay()

    fun observeMonitoredApps(): Flow<List<MonitoredApp>> = monitoredAppDao.observeAll()

    /** Live economy state for every monitored app, recomputed for "today" on every change. */
    fun observeEconomyStates(): Flow<List<EconomyState>> {
        val epochDay = todayEpochDay()
        return combine(
            monitoredAppDao.observeAll(),
            dailyLedgerDao.observeAllForDay(epochDay)
        ) { apps, ledgers ->
            val ledgersByPackage = ledgers.associateBy { it.packageName }
            apps.map { app -> ScreenTimeEconomy.stateFor(app, ledgersByPackage[app.packageName]) }
        }
    }

    /** Live economy state for a single monitored app, or null if it isn't monitored (yet). */
    fun observeEconomyState(packageName: String): Flow<EconomyState?> {
        val epochDay = todayEpochDay()
        return combine(
            monitoredAppDao.observeAll().map { apps -> apps.firstOrNull { it.packageName == packageName } },
            dailyLedgerDao.observeForDay(packageName, epochDay)
        ) { app, ledger ->
            app?.let { ScreenTimeEconomy.stateFor(it, ledger) }
        }
    }

    suspend fun addOrUpdateApp(app: MonitoredApp) {
        monitoredAppDao.upsert(app)
    }

    suspend fun removeApp(packageName: String) {
        monitoredAppDao.deleteByPackage(packageName)
    }

    /**
     * Accrues [elapsedSeconds] of foreground usage for [packageName] into today's ledger,
     * creating it if needed, and re-evaluates the busted flag. No-ops if the app isn't monitored.
     */
    suspend fun accrueUsage(packageName: String, elapsedSeconds: Long) {
        if (elapsedSeconds <= 0) return
        val app = monitoredAppDao.getByPackage(packageName) ?: return
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        var ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
        ledger = ScreenTimeEconomy.accrueUsage(ledger, elapsedSeconds)
        ledger = ScreenTimeEconomy.applyBustCheck(ledger, app.dailyLimitMinutes)
        dailyLedgerDao.upsert(ledger)
    }

    /** Explicitly marks today's ledger for [packageName] as busted (e.g. a losing wager that zeroes the bankroll). */
    suspend fun markBusted(packageName: String) {
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        val ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay).copy(busted = true)
        dailyLedgerDao.upsert(ledger)
    }

    /**
     * Applies a casino wager result to today's ledger and logs it to wager history. Used by
     * Phase 4's casino games. [outcomeMinutes] positive = win, negative = loss; wins are clamped
     * so today's total bankroll never exceeds the winnings-cap multiplier * dailyLimit ("table
     * limit"). The wager history logs the *applied* (post-clamp) outcome.
     */
    suspend fun applyWagerResult(packageName: String, game: String, wagerMinutes: Int, outcomeMinutes: Int): WagerOutcome {
        val app = monitoredAppDao.getByPackage(packageName)
            ?: return WagerOutcome(appliedOutcomeMinutes = 0, clamped = false, busted = false)
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        val ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
        val capMultiplier = settingsStore.winningsCapMultiplier.first()
        val application = ScreenTimeEconomy.applyWagerResultWithCap(ledger, app.dailyLimitMinutes, outcomeMinutes, capMultiplier)
        val settledLedger = ScreenTimeEconomy.applyBustCheck(application.ledger, app.dailyLimitMinutes)
        dailyLedgerDao.upsert(settledLedger)
        wagerHistoryDao.insert(
            WagerHistory(
                packageName = packageName,
                timestamp = clock.millis(),
                game = game,
                wagerMinutes = wagerMinutes,
                outcomeMinutes = application.appliedOutcomeMinutes
            )
        )
        return WagerOutcome(
            appliedOutcomeMinutes = application.appliedOutcomeMinutes,
            clamped = application.clamped,
            busted = settledLedger.busted
        )
    }

    /** All wager history, newest first, joined with each app's display name. */
    fun observeWagerHistory(): Flow<List<WagerHistoryEntry>> = combine(
        wagerHistoryDao.observeAll(),
        monitoredAppDao.observeAll()
    ) { wagers, apps ->
        val nameByPackage = apps.associate { it.packageName to it.appName }
        wagers.map { wager ->
            WagerHistoryEntry(
                id = wager.id,
                packageName = wager.packageName,
                appName = nameByPackage[wager.packageName] ?: wager.packageName,
                timestamp = wager.timestamp,
                game = wager.game,
                wagerMinutes = wager.wagerMinutes,
                outcomeMinutes = wager.outcomeMinutes
            )
        }
    }

    /** Wager history restricted to "today" (local date, per [clock]) — used for the daily won/lost totals. */
    fun observeTodayWagerHistory(): Flow<List<WagerHistoryEntry>> {
        val startOfDayMillis = LocalDate.now(clock).atStartOfDay(clock.zone).toInstant().toEpochMilli()
        return observeWagerHistory().map { entries -> entries.filter { it.timestamp >= startOfDayMillis } }
    }

    /** Wager history from [daysAgo] days back (inclusive of today) — used by the Stats screen's
     * "last 7 days" window. */
    fun observeWagerHistorySince(daysAgo: Long): Flow<List<WagerHistoryEntry>> {
        val cutoffMillis = LocalDate.now(clock).minusDays(daysAgo).atStartOfDay(clock.zone).toInstant().toEpochMilli()
        return observeWagerHistory().map { entries -> entries.filter { it.timestamp >= cutoffMillis } }
    }

    /** Every ledger row ever written, for lifetime bust counts on the Stats screen. */
    fun observeAllDailyLedgers(): Flow<List<DailyLedger>> = dailyLedgerDao.observeAllRows()

    /** Ledger rows from [daysAgo] days back (inclusive of today). */
    fun observeDailyLedgersSince(daysAgo: Long): Flow<List<DailyLedger>> =
        dailyLedgerDao.observeSince(todayEpochDay() - daysAgo)
}
