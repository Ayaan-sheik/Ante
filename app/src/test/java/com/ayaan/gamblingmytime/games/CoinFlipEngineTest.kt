package com.ayaan.gamblingmytime.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoinFlipEngineTest {

    /** A Random whose nextBoolean() always returns [always], for deterministic win/lose scripting. */
    private class FixedBooleanRandom(private val always: Boolean) : Random() {
        override fun nextBits(bitCount: Int): Int = if (always) 1 else 0
        override fun nextBoolean(): Boolean = always
    }

    private fun winningEngine() = CoinFlipEngine(FixedBooleanRandom(true))
    private fun losingEngine(): CoinFlipEngine {
        // Rig nextBoolean() to always differ from the player's pick by picking HEADS and forcing TAILS.
        return CoinFlipEngine(FixedBooleanRandom(false))
    }

    @Test
    fun `a win doubles the pot and stays active`() {
        val engine = winningEngine()
        val state = engine.startFlip(wagerMinutes = 5, pick = CoinSide.HEADS)
        assertEquals(CoinSide.HEADS, state.lastResult)
        assertEquals(10, state.potMinutes)
        assertTrue(state.active)
        assertFalse(state.busted)
    }

    @Test
    fun `a loss zeroes the whole pot and loses the wager`() {
        val engine = losingEngine()
        val state = engine.startFlip(wagerMinutes = 5, pick = CoinSide.HEADS)
        assertEquals(CoinSide.TAILS, state.lastResult)
        assertEquals(0, state.potMinutes)
        assertFalse(state.active)
        assertTrue(state.busted)
        assertEquals(-5, state.outcomeMinutes)
    }

    @Test
    fun `riding a winning streak keeps doubling the pot`() {
        val engine = winningEngine()
        var state = engine.startFlip(wagerMinutes = 4, pick = CoinSide.HEADS)
        assertEquals(8, state.potMinutes)
        state = engine.ride(state, CoinSide.HEADS)
        assertEquals(16, state.potMinutes)
        state = engine.ride(state, CoinSide.HEADS)
        assertEquals(32, state.potMinutes)
        assertEquals(3, state.flips)
        assertTrue(state.active)
    }

    @Test
    fun `riding into a loss zeroes the pot and loses only the original wager`() {
        val engine = CoinFlipEngine(FixedBooleanRandom(true))
        var state = engine.startFlip(wagerMinutes = 4, pick = CoinSide.HEADS)
        state = engine.ride(state, CoinSide.HEADS)
        assertEquals(16, state.potMinutes)

        // Now force a loss on the next ride by swapping in a losing engine's flip semantics:
        // simulate by directly invoking the losing path via a fresh engine bound to this state shape.
        val losingRide = CoinFlipEngine(FixedBooleanRandom(false)).ride(state, CoinSide.HEADS)
        assertEquals(0, losingRide.potMinutes)
        assertFalse(losingRide.active)
        assertTrue(losingRide.busted)
        assertEquals(-4, losingRide.outcomeMinutes) // net loss is always the original wager, not the pot
    }

    @Test
    fun `cash out returns net minutes vs the original wager`() {
        val engine = winningEngine()
        var state = engine.startFlip(wagerMinutes = 5, pick = CoinSide.HEADS) // pot 10
        state = engine.ride(state, CoinSide.HEADS) // pot 20
        val cashedOut = engine.cashOut(state)
        assertFalse(cashedOut.active)
        assertTrue(cashedOut.cashedOut)
        assertEquals(20 - 5, cashedOut.outcomeMinutes)
    }

    @Test
    fun `cash out immediately after first win nets the wager itself`() {
        val engine = winningEngine()
        val state = engine.startFlip(wagerMinutes = 6, pick = CoinSide.HEADS)
        val cashedOut = engine.cashOut(state)
        assertEquals(6, cashedOut.outcomeMinutes) // pot 12 - wager 6 = 6
    }

    @Test
    fun `cannot ride or cash out once the pot is no longer active`() {
        val engine = losingEngine()
        val state = engine.startFlip(wagerMinutes = 5, pick = CoinSide.HEADS)
        try {
            engine.ride(state, CoinSide.HEADS)
            org.junit.Assert.fail("Expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            engine.cashOut(state)
            org.junit.Assert.fail("Expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
        }
    }

    // --- fairness with a seeded Random: over many flips, roughly 50/50 -------------

    @Test
    fun `fairness — seeded random produces a roughly even heads-tails split over many flips`() {
        val random = Random(12345)
        var heads = 0
        var tails = 0
        repeat(10_000) {
            if (random.nextBoolean()) heads++ else tails++
        }
        val ratio = heads.toDouble() / (heads + tails)
        assertTrue("expected roughly 50/50 split, got heads=$heads tails=$tails", ratio in 0.47..0.53)
    }

    @Test
    fun `same seed produces the same sequence of outcomes (determinism)`() {
        val stateA = CoinFlipEngine(Random(999)).startFlip(5, CoinSide.HEADS)
        val stateB = CoinFlipEngine(Random(999)).startFlip(5, CoinSide.HEADS)
        assertEquals(stateA.lastResult, stateB.lastResult)
        assertEquals(stateA.potMinutes, stateB.potMinutes)
    }
}
