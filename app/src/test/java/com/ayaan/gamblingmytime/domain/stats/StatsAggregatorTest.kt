package com.ayaan.gamblingmytime.domain.stats

import com.ayaan.gamblingmytime.data.repository.WagerHistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsAggregatorTest {

    private fun entry(
        game: String,
        wagerMinutes: Int,
        outcomeMinutes: Int,
        id: Long = 0L,
        packageName: String = "com.example.app",
        appName: String = "Example",
        timestamp: Long = 0L
    ) = WagerHistoryEntry(
        id = id,
        packageName = packageName,
        appName = appName,
        timestamp = timestamp,
        game = game,
        wagerMinutes = wagerMinutes,
        outcomeMinutes = outcomeMinutes
    )

    @Test
    fun `empty wager list yields empty summary with only busts count set`() {
        val summary = StatsAggregator.aggregate(emptyList(), bustsCount = 3)
        assertEquals(0, summary.totalWageredMinutes)
        assertEquals(0, summary.totalWonMinutes)
        assertEquals(0, summary.totalLostMinutes)
        assertEquals(0, summary.netMinutes)
        assertEquals(0, summary.biggestWinMinutes)
        assertEquals(0, summary.biggestLossMinutes)
        assertEquals(0.0, summary.houseEdgePercent, 0.0001)
        assertEquals(3, summary.bustsCount)
        assertEquals(emptyMap<String, GameStats>(), summary.perGame)
    }

    @Test
    fun `sums wagered won and lost minutes across mixed outcomes`() {
        val wagers = listOf(
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = 5), // win
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = -5), // loss
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = 0) // push
        )
        val summary = StatsAggregator.aggregate(wagers, bustsCount = 0)
        assertEquals(15, summary.totalWageredMinutes)
        assertEquals(5, summary.totalWonMinutes)
        assertEquals(5, summary.totalLostMinutes)
        assertEquals(0, summary.netMinutes)
    }

    @Test
    fun `net minutes is won minus lost and can be negative`() {
        val wagers = listOf(
            entry("Coin Flip", wagerMinutes = 10, outcomeMinutes = 4),
            entry("Coin Flip", wagerMinutes = 10, outcomeMinutes = -10)
        )
        val summary = StatsAggregator.aggregate(wagers, bustsCount = 1)
        assertEquals(-6, summary.netMinutes)
    }

    @Test
    fun `biggest win and loss take the max magnitude regardless of order`() {
        val wagers = listOf(
            entry("Roulette", wagerMinutes = 2, outcomeMinutes = 3),
            entry("Roulette", wagerMinutes = 20, outcomeMinutes = -20),
            entry("Roulette", wagerMinutes = 8, outcomeMinutes = 70)
        )
        val summary = StatsAggregator.aggregate(wagers, bustsCount = 0)
        assertEquals(70, summary.biggestWinMinutes)
        assertEquals(20, summary.biggestLossMinutes)
    }

    @Test
    fun `house edge percent is total lost over total wagered`() {
        val wagers = listOf(
            entry("Blackjack", wagerMinutes = 50, outcomeMinutes = -25),
            entry("Blackjack", wagerMinutes = 50, outcomeMinutes = 25)
        )
        val summary = StatsAggregator.aggregate(wagers, bustsCount = 0)
        // 25 lost / 100 wagered = 25%
        assertEquals(25.0, summary.houseEdgePercent, 0.0001)
    }

    @Test
    fun `per-game win rate excludes pushes from the denominator`() {
        val wagers = listOf(
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = 5), // win
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = 5), // win
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = -5), // loss
            entry("Blackjack", wagerMinutes = 5, outcomeMinutes = 0), // push
            entry("Coin Flip", wagerMinutes = 5, outcomeMinutes = -5) // loss
        )
        val summary = StatsAggregator.aggregate(wagers, bustsCount = 0)
        val blackjack = summary.perGame.getValue("Blackjack")
        assertEquals(2, blackjack.wins)
        assertEquals(1, blackjack.losses)
        assertEquals(1, blackjack.pushes)
        assertEquals(2.0 / 3.0, blackjack.winRate, 0.0001)

        val coinFlip = summary.perGame.getValue("Coin Flip")
        assertEquals(0, coinFlip.wins)
        assertEquals(1, coinFlip.losses)
        assertEquals(0.0, coinFlip.winRate, 0.0001)
    }

    @Test
    fun `win rate is zero when there are no decided rounds`() {
        val stats = GameStats(wins = 0, losses = 0, pushes = 4)
        assertEquals(0.0, stats.winRate, 0.0001)
    }

    @Test
    fun `busts count passes through untouched from the caller`() {
        val summary = StatsAggregator.aggregate(listOf(entry("Roulette", 1, 1)), bustsCount = 7)
        assertEquals(7, summary.bustsCount)
    }
}
