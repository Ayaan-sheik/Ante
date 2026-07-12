package com.ayaan.gamblingmytime.data.repository

import com.ayaan.gamblingmytime.data.db.dao.DailyLedgerDao
import com.ayaan.gamblingmytime.data.db.dao.MonitoredAppDao
import com.ayaan.gamblingmytime.data.db.dao.WagerHistoryDao
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.domain.economy.ScreenTimeEconomy
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Bridges the Room DAOs and the pure [ScreenTimeEconomy] domain logic. This is the single
 * place that knows "today" (via an injectable [clock], defaulting to the system clock/zone)
 * and is responsible for read-modify-write cycles against the day-keyed ledger table.
 */
class EconomyRepository(
    private val monitoredAppDao: MonitoredAppDao,
    private val dailyLedgerDao: DailyLedgerDao,
    private val wagerHistoryDao: WagerHistoryDao,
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
     * Phase 4's casino games. [outcomeMinutes] positive = win, negative = loss.
     */
    suspend fun applyWagerResult(packageName: String, game: String, wagerMinutes: Int, outcomeMinutes: Int) {
        val app = monitoredAppDao.getByPackage(packageName) ?: return
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        var ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
        ledger = ScreenTimeEconomy.applyWagerResult(ledger, outcomeMinutes)
        ledger = ScreenTimeEconomy.applyBustCheck(ledger, app.dailyLimitMinutes)
        dailyLedgerDao.upsert(ledger)
        wagerHistoryDao.insert(
            WagerHistory(
                packageName = packageName,
                timestamp = clock.millis(),
                game = game,
                wagerMinutes = wagerMinutes,
                outcomeMinutes = outcomeMinutes
            )
        )
    }
}
