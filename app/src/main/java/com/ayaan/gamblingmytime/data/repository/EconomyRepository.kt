package com.ayaan.gamblingmytime.data.repository

import com.ayaan.gamblingmytime.data.db.dao.DailyLedgerDao
import com.ayaan.gamblingmytime.data.db.AppDatabase
import com.ayaan.gamblingmytime.data.db.dao.MonitoredAppDao
import com.ayaan.gamblingmytime.data.db.dao.WagerHistoryDao
import com.ayaan.gamblingmytime.data.db.entity.DailyLedger
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.db.entity.WagerHistory
import com.ayaan.gamblingmytime.data.db.entity.TrackingSession
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.domain.economy.ScreenTimeEconomy
import com.ayaan.gamblingmytime.domain.time.TimeEvidence
import com.ayaan.gamblingmytime.domain.time.TrackingAttribution
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import androidx.room.withTransaction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi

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
    val outcomeMinutes: Int,
    val rulesVersion: Int = 1,
    val disclosedOdds: String = ""
)

/**
 * Bridges the Room DAOs and the pure [ScreenTimeEconomy] domain logic. This is the single
 * place that knows "today" (via an injectable [clock], defaulting to the system clock/zone)
 * and is responsible for read-modify-write cycles against the day-keyed ledger table.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EconomyRepository(
    private val monitoredAppDao: MonitoredAppDao,
    private val dailyLedgerDao: DailyLedgerDao,
    private val wagerHistoryDao: WagerHistoryDao,
    private val database: AppDatabase,
    private val clock: Clock = Clock.systemDefaultZone()
) {

    private suspend fun todayEpochDay(): Long {
        val zone = ZoneId.of(database.policyDao().getGlobalPolicy()?.zoneId ?: clock.zone.id)
        return Instant.ofEpochMilli(clock.millis()).atZone(zone).toLocalDate().toEpochDay()
    }

    private fun currentEpochDayFlow(): Flow<Long> = database.policyDao().observeGlobalPolicy()
        .flatMapLatest { policy ->
            val zone = ZoneId.of(policy?.zoneId ?: clock.zone.id)
            flow {
                while (true) {
                    emit(Instant.ofEpochMilli(clock.millis()).atZone(zone).toLocalDate().toEpochDay())
                    delay(DAY_CHECK_INTERVAL_MILLIS)
                }
            }
        }

    private fun currentDayStartMillisFlow(daysAgo: Long = 0): Flow<Long> =
        database.policyDao().observeGlobalPolicy().flatMapLatest { policy ->
            val zone = ZoneId.of(policy?.zoneId ?: clock.zone.id)
            flow {
                while (true) {
                    val start = Instant.ofEpochMilli(clock.millis()).atZone(zone).toLocalDate()
                        .minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
                    emit(start)
                    delay(DAY_CHECK_INTERVAL_MILLIS)
                }
            }
        }

    fun observeMonitoredApps(): Flow<List<MonitoredApp>> = monitoredAppDao.observeAll()

    /** Live economy state for every monitored app, recomputed for "today" on every change. */
    fun observeEconomyStates(): Flow<List<EconomyState>> = currentEpochDayFlow()
        .flatMapLatest { epochDay ->
            combine(
                monitoredAppDao.observeAll(),
                dailyLedgerDao.observeAllForDay(epochDay)
            ) { apps, ledgers ->
                val ledgersByPackage = ledgers.associateBy { it.packageName }
                apps.map { app -> ScreenTimeEconomy.stateFor(app, ledgersByPackage[app.packageName]) }
            }
        }

    /** Live economy state for a single monitored app, or null if it isn't monitored (yet). */
    fun observeEconomyState(packageName: String): Flow<EconomyState?> = currentEpochDayFlow()
        .flatMapLatest { epochDay ->
            combine(
                monitoredAppDao.observeAll().map { apps -> apps.firstOrNull { it.packageName == packageName } },
                dailyLedgerDao.observeForDay(packageName, epochDay)
            ) { app, ledger ->
                app?.let { ScreenTimeEconomy.stateFor(it, ledger) }
            }
        }

    /**
     * Accrues [elapsedSeconds] of foreground usage for [packageName] into today's ledger,
     * creating it if needed, and re-evaluates the busted flag. No-ops if the app isn't monitored.
     */
    suspend fun accrueUsage(packageName: String, elapsedSeconds: Long) {
        if (elapsedSeconds <= 0) return
        database.withTransaction {
            val app = monitoredAppDao.getByPackage(packageName)?.takeIf { it.active } ?: return@withTransaction
            val epochDay = todayEpochDay()
            val existing = dailyLedgerDao.getForDay(packageName, epochDay)
            var ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
            ledger = ScreenTimeEconomy.accrueUsage(ledger, elapsedSeconds)
            ledger = ScreenTimeEconomy.applyBustCheck(ledger, app.dailyLimitMinutes).copy(
                firstUsageAtMillis = ledger.firstUsageAtMillis ?: clock.millis(),
                updatedAtMillis = clock.millis()
            )
            dailyLedgerDao.upsert(ledger)
        }
    }

    /**
     * Atomically closes the prior monotonic polling slice and persists the newly observed
     * foreground package. A short cap prevents a killed service from charging one app for an
     * unknowable multi-hour gap; [reconcileObservedUsage] restores that gap from Android's own
     * UsageStats aggregate when the service returns.
     */
    suspend fun recordTrackingSample(foregroundPackage: String?, evidence: TimeEvidence) {
        database.withTransaction {
            val dao = database.policyDao()
            val prior = dao.getTrackingSession()
            val elapsedSeconds = TrackingAttribution.elapsedSeconds(
                prior,
                evidence,
                MAX_DIRECT_ATTRIBUTION_MILLIS
            )
            val priorPackage = prior?.foregroundPackage
            if (priorPackage != null && elapsedSeconds > 0L) {
                accrueUsageLocked(priorPackage, elapsedSeconds, evidence.wallMillis)
            }
            dao.upsertTrackingSession(
                TrackingSession(
                    foregroundPackage = foregroundPackage,
                    lastElapsedRealtimeMillis = evidence.elapsedRealtimeMillis,
                    lastWallMillis = evidence.wallMillis,
                    bootCount = evidence.bootCount
                )
            )
        }
    }

    /** Raises today's usage to Android's durable aggregate; it never decreases local usage. */
    suspend fun reconcileObservedUsage(packageName: String, observedSeconds: Long) {
        if (observedSeconds <= 0) return
        database.withTransaction {
            val app = monitoredAppDao.getByPackage(packageName)?.takeIf { it.active } ?: return@withTransaction
            val epochDay = todayEpochDay()
            val existing = dailyLedgerDao.getForDay(packageName, epochDay)
            var ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
            if (observedSeconds <= ledger.usedSeconds) return@withTransaction
            ledger = ledger.copy(
                usedSeconds = observedSeconds,
                firstUsageAtMillis = ledger.firstUsageAtMillis ?: clock.millis(),
                updatedAtMillis = clock.millis()
            )
            dailyLedgerDao.upsert(ScreenTimeEconomy.applyBustCheck(ledger, app.dailyLimitMinutes))
        }
    }

    private suspend fun accrueUsageLocked(packageName: String, elapsedSeconds: Long, wallMillis: Long) {
        val app = monitoredAppDao.getByPackage(packageName)?.takeIf { it.active } ?: return
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        var ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
        ledger = ScreenTimeEconomy.accrueUsage(ledger, elapsedSeconds)
        ledger = ScreenTimeEconomy.applyBustCheck(ledger, app.dailyLimitMinutes).copy(
            firstUsageAtMillis = ledger.firstUsageAtMillis ?: wallMillis,
            updatedAtMillis = wallMillis
        )
        dailyLedgerDao.upsert(ledger)
    }

    /**
     * Applies a casino wager result to today's ledger and logs it to wager history. Used by
     * Phase 4's casino games. [outcomeMinutes] positive = win, negative = loss; wins are clamped
     * so today's total bankroll never exceeds the winnings-cap multiplier * dailyLimit ("table
     * limit"). The wager history logs the *applied* (post-clamp) outcome.
     */
    suspend fun applyWagerResult(
        packageName: String,
        game: String,
        wagerMinutes: Int,
        outcomeMinutes: Int,
        roundId: String = UUID.randomUUID().toString(),
        disclosedOdds: String = "See game rules"
    ): WagerOutcome = database.withTransaction {
        wagerHistoryDao.getByRoundId(roundId)?.let { prior ->
            val state = monitoredAppDao.getByPackage(packageName)?.let { app ->
                ScreenTimeEconomy.stateFor(app, dailyLedgerDao.getForDay(packageName, todayEpochDay()))
            }
            return@withTransaction WagerOutcome(prior.outcomeMinutes, clamped = false, busted = state?.isBusted == true)
        }
        check(database.policyDao().getGlobalPolicy()?.clockTrusted != false) {
            "Cannot settle a wager while device time is untrusted"
        }
        val app = monitoredAppDao.getByPackage(packageName)?.takeIf { it.active }
            ?: return@withTransaction WagerOutcome(0, clamped = false, busted = false)
        val epochDay = todayEpochDay()
        val existing = dailyLedgerDao.getForDay(packageName, epochDay)
        val ledger = ScreenTimeEconomy.ledgerForToday(existing, packageName, epochDay)
        check(!ScreenTimeEconomy.stateFor(app, ledger).isBusted) { "Cannot wager against a blocked balance" }
        check(wagerMinutes in 1..ScreenTimeEconomy.stateFor(app, ledger).wagerableMinutes) {
            "Wager exceeds the available balance"
        }
        val capMultiplier = database.policyDao().getGlobalPolicy()?.winningsCapMultiplier ?: 3.0
        val application = ScreenTimeEconomy.applyWagerResultWithCap(ledger, app.dailyLimitMinutes, outcomeMinutes, capMultiplier)
        val settledLedger = ScreenTimeEconomy.applyBustCheck(application.ledger, app.dailyLimitMinutes)
            .copy(updatedAtMillis = clock.millis())
        dailyLedgerDao.upsert(settledLedger)
        wagerHistoryDao.insert(
            WagerHistory(
                packageName = packageName,
                timestamp = clock.millis(),
                game = game,
                wagerMinutes = wagerMinutes,
                outcomeMinutes = application.appliedOutcomeMinutes,
                roundId = roundId,
                rulesVersion = 1,
                disclosedOdds = disclosedOdds
            )
        )
        WagerOutcome(application.appliedOutcomeMinutes, application.clamped, settledLedger.busted)
    }

    /** All wager history, newest first, joined with each app's display name. */
    fun observeWagerHistory(): Flow<List<WagerHistoryEntry>> = combine(
        wagerHistoryDao.observeAll(),
        monitoredAppDao.observeAllIncludingInactive()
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
                outcomeMinutes = wager.outcomeMinutes,
                rulesVersion = wager.rulesVersion,
                disclosedOdds = wager.disclosedOdds
            )
        }
    }

    /** Wager history restricted to "today" (local date, per [clock]) — used for the daily won/lost totals. */
    fun observeTodayWagerHistory(): Flow<List<WagerHistoryEntry>> {
        return currentDayStartMillisFlow().flatMapLatest { startOfDayMillis ->
            observeWagerHistory().map { entries -> entries.filter { it.timestamp >= startOfDayMillis } }
        }
    }

    /** Wager history from [daysAgo] days back (inclusive of today) — used by the Stats screen's
     * "last 7 days" window. */
    fun observeWagerHistorySince(daysAgo: Long): Flow<List<WagerHistoryEntry>> {
        return currentDayStartMillisFlow(daysAgo).flatMapLatest { cutoffMillis ->
            observeWagerHistory().map { entries -> entries.filter { it.timestamp >= cutoffMillis } }
        }
    }

    /** Every ledger row ever written, for lifetime bust counts on the Stats screen. */
    fun observeAllDailyLedgers(): Flow<List<DailyLedger>> = dailyLedgerDao.observeAllRows()

    /** Ledger rows from [daysAgo] days back (inclusive of today). */
    fun observeDailyLedgersSince(daysAgo: Long): Flow<List<DailyLedger>> =
        currentEpochDayFlow().flatMapLatest { dailyLedgerDao.observeSince(it - daysAgo) }

    companion object {
        private const val DAY_CHECK_INTERVAL_MILLIS = 30_000L
        private const val MAX_DIRECT_ATTRIBUTION_MILLIS = 30_000L
    }
}
