package com.ayaan.gamblingmytime.domain.stats

import com.ayaan.gamblingmytime.data.repository.WagerHistoryEntry

/** Win/loss/push tally for one game, plus derived win rate over decided (non-push) rounds. */
data class GameStats(val wins: Int, val losses: Int, val pushes: Int) {
    val winRate: Double
        get() {
            val decided = wins + losses
            return if (decided == 0) 0.0 else wins.toDouble() / decided
        }
}

/** Aggregated wager stats for a window of [WagerHistoryEntry] rows plus a bust count from the
 * matching ledger window. Pure math, no Android/Room dependency beyond the plain data classes. */
data class StatsSummary(
    val totalWageredMinutes: Int,
    val totalWonMinutes: Int,
    val totalLostMinutes: Int,
    val netMinutes: Int,
    val biggestWinMinutes: Int,
    val biggestLossMinutes: Int,
    val bustsCount: Int,
    val perGame: Map<String, GameStats>,
    /** Percentage of wagered minutes that ended up lost to the house, 0..100 (0 if nothing wagered). */
    val houseEdgePercent: Double
) {
    companion object {
        val EMPTY = StatsSummary(
            totalWageredMinutes = 0,
            totalWonMinutes = 0,
            totalLostMinutes = 0,
            netMinutes = 0,
            biggestWinMinutes = 0,
            biggestLossMinutes = 0,
            bustsCount = 0,
            perGame = emptyMap(),
            houseEdgePercent = 0.0
        )
    }
}

/**
 * Turns raw [WagerHistoryEntry] rows (plus a bust count from the caller's ledger query) into a
 * [StatsSummary] for display on the Stats screen. outcomeMinutes > 0 is a win, < 0 a loss, == 0
 * a push (e.g. blackjack push) and is excluded from win-rate math.
 */
object StatsAggregator {

    fun aggregate(wagers: List<WagerHistoryEntry>, bustsCount: Int): StatsSummary {
        if (wagers.isEmpty()) return StatsSummary.EMPTY.copy(bustsCount = bustsCount)

        val totalWagered = wagers.sumOf { it.wagerMinutes }
        val totalWon = wagers.filter { it.outcomeMinutes > 0 }.sumOf { it.outcomeMinutes }
        val totalLost = wagers.filter { it.outcomeMinutes < 0 }.sumOf { -it.outcomeMinutes }
        val biggestWin = wagers.maxOf { it.outcomeMinutes.coerceAtLeast(0) }
        val biggestLoss = wagers.maxOf { (-it.outcomeMinutes).coerceAtLeast(0) }

        val perGame = wagers.groupBy { it.game }.mapValues { (_, rows) ->
            GameStats(
                wins = rows.count { it.outcomeMinutes > 0 },
                losses = rows.count { it.outcomeMinutes < 0 },
                pushes = rows.count { it.outcomeMinutes == 0 }
            )
        }

        val houseEdge = if (totalWagered == 0) 0.0 else (totalLost.toDouble() / totalWagered) * 100.0

        return StatsSummary(
            totalWageredMinutes = totalWagered,
            totalWonMinutes = totalWon,
            totalLostMinutes = totalLost,
            netMinutes = totalWon - totalLost,
            biggestWinMinutes = biggestWin,
            biggestLossMinutes = biggestLoss,
            bustsCount = bustsCount,
            perGame = perGame,
            houseEdgePercent = houseEdge
        )
    }
}
