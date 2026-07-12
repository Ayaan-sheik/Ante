package com.ayaan.gamblingmytime.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RouletteEngineTest {

    // --- color mapping ---------------------------------------------------------------

    @Test
    fun `zero is green`() {
        assertEquals(PocketColor.GREEN, Roulette.colorOf(0))
    }

    @Test
    fun `known red and black numbers map correctly`() {
        assertEquals(PocketColor.RED, Roulette.colorOf(1))
        assertEquals(PocketColor.RED, Roulette.colorOf(36))
        assertEquals(PocketColor.BLACK, Roulette.colorOf(2))
        assertEquals(PocketColor.BLACK, Roulette.colorOf(35))
    }

    @Test
    fun `every non-zero pocket is exactly red or black, 18 of each`() {
        val colors = (1..36).map { Roulette.colorOf(it) }
        assertEquals(18, colors.count { it == PocketColor.RED })
        assertEquals(18, colors.count { it == PocketColor.BLACK })
    }

    // --- payout math for every bet type ----------------------------------------------

    @Test
    fun `color bet pays 1 to 1 on a match`() {
        assertEquals(10, Roulette.payout(RouletteBet.ColorBet(PocketColor.RED), 10, number = 1))
        assertEquals(-10, Roulette.payout(RouletteBet.ColorBet(PocketColor.RED), 10, number = 2))
    }

    @Test
    fun `parity bet pays 1 to 1 on a match`() {
        assertEquals(10, Roulette.payout(RouletteBet.Parity(even = true), 10, number = 4))
        assertEquals(-10, Roulette.payout(RouletteBet.Parity(even = true), 10, number = 5))
        assertEquals(10, Roulette.payout(RouletteBet.Parity(even = false), 10, number = 5))
    }

    @Test
    fun `dozen bet pays 2 to 1 on a match`() {
        assertEquals(20, Roulette.payout(RouletteBet.Dozen(1), 10, number = 7)) // 1-12
        assertEquals(20, Roulette.payout(RouletteBet.Dozen(2), 10, number = 13)) // 13-24
        assertEquals(20, Roulette.payout(RouletteBet.Dozen(3), 10, number = 36)) // 25-36
        assertEquals(-10, Roulette.payout(RouletteBet.Dozen(1), 10, number = 13))
    }

    @Test
    fun `straight number bet pays 35 to 1 on a match`() {
        assertEquals(350, Roulette.payout(RouletteBet.Straight(7), 10, number = 7))
        assertEquals(-10, Roulette.payout(RouletteBet.Straight(7), 10, number = 8))
    }

    @Test
    fun `straight bet on zero pays 35 to 1 like any other number`() {
        assertEquals(350, Roulette.payout(RouletteBet.Straight(0), 10, number = 0))
    }

    // --- zero loses all outside bets ---------------------------------------------------

    @Test
    fun `zero loses color, parity, and dozen bets`() {
        assertEquals(-10, Roulette.payout(RouletteBet.ColorBet(PocketColor.RED), 10, number = 0))
        assertEquals(-10, Roulette.payout(RouletteBet.ColorBet(PocketColor.BLACK), 10, number = 0))
        assertEquals(-10, Roulette.payout(RouletteBet.Parity(even = true), 10, number = 0))
        assertEquals(-10, Roulette.payout(RouletteBet.Parity(even = false), 10, number = 0))
        assertEquals(-10, Roulette.payout(RouletteBet.Dozen(1), 10, number = 0))
    }

    // --- seeded-spin determinism -------------------------------------------------------

    @Test
    fun `same seed produces the same spin sequence`() {
        val a = RouletteEngine(Random(42))
        val b = RouletteEngine(Random(42))
        val spinsA = List(20) { a.spin() }
        val spinsB = List(20) { b.spin() }
        assertEquals(spinsA, spinsB)
    }

    @Test
    fun `spins always land within the 37 european pockets`() {
        val engine = RouletteEngine(Random(7))
        repeat(1000) {
            val number = engine.spin()
            assertTrue(number in 0..36)
        }
    }

    @Test
    fun `spinAndSettle combines a spin and its payout consistently`() {
        val engine = RouletteEngine(Random(1))
        val bet = RouletteBet.ColorBet(PocketColor.RED)
        val result = engine.spinAndSettle(bet, 10)
        assertEquals(Roulette.colorOf(result.number), result.color)
        assertEquals(Roulette.payout(bet, 10, result.number), result.outcomeMinutes)
    }
}
