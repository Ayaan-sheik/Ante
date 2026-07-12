package com.ayaan.gamblingmytime.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BlackjackEngineTest {

    private fun card(rank: Rank, suit: Suit = Suit.SPADES) = Card(rank, suit)

    // --- hand value math, incl. soft aces -----------------------------------------

    @Test
    fun `ace and ten value as 21 blackjack`() {
        val hand = listOf(card(Rank.ACE), card(Rank.KING, Suit.HEARTS))
        assertEquals(21, Cards.bestHandValue(hand))
        assertTrue(Cards.isBlackjack(hand))
    }

    @Test
    fun `soft ace counts as 11 while under 21`() {
        val hand = listOf(card(Rank.ACE), card(Rank.SIX, Suit.HEARTS))
        assertEquals(17, Cards.bestHandValue(hand))
        assertTrue(Cards.isSoft(hand))
    }

    @Test
    fun `ace softens to 1 to avoid busting`() {
        val hand = listOf(card(Rank.ACE), card(Rank.SIX, Suit.HEARTS), card(Rank.NINE, Suit.CLUBS))
        // 11 + 6 + 9 = 26 -> soften ace to 1 -> 16
        assertEquals(16, Cards.bestHandValue(hand))
        assertFalse(Cards.isSoft(hand))
    }

    @Test
    fun `two aces only soften one at a time`() {
        val hand = listOf(card(Rank.ACE), card(Rank.ACE, Suit.HEARTS))
        // 11 + 11 = 22 -> soften one -> 12, still soft (one ace still counted as 11)
        assertEquals(12, Cards.bestHandValue(hand))
        assertTrue(Cards.isSoft(hand))
    }

    @Test
    fun `bust total is reported even when unavoidable`() {
        val hand = listOf(card(Rank.KING), card(Rank.QUEEN, Suit.HEARTS), card(Rank.TWO, Suit.CLUBS))
        assertEquals(22, Cards.bestHandValue(hand))
        assertTrue(Cards.isBust(hand))
    }

    // --- naturals ------------------------------------------------------------------

    @Test
    fun `player natural blackjack beats a non-blackjack dealer`() {
        val player = listOf(card(Rank.ACE), card(Rank.KING, Suit.HEARTS))
        val dealer = listOf(card(Rank.NINE, Suit.CLUBS), card(Rank.EIGHT, Suit.DIAMONDS))
        assertEquals(BlackjackResult.PLAYER_BLACKJACK, BlackjackRules.resolveNaturals(player, dealer))
    }

    @Test
    fun `dealer natural blackjack beats a non-blackjack player`() {
        val player = listOf(card(Rank.NINE, Suit.CLUBS), card(Rank.EIGHT, Suit.DIAMONDS))
        val dealer = listOf(card(Rank.ACE), card(Rank.QUEEN, Suit.HEARTS))
        assertEquals(BlackjackResult.DEALER_WIN, BlackjackRules.resolveNaturals(player, dealer))
    }

    @Test
    fun `both naturals is a push`() {
        val player = listOf(card(Rank.ACE), card(Rank.KING, Suit.HEARTS))
        val dealer = listOf(card(Rank.ACE, Suit.CLUBS), card(Rank.QUEEN, Suit.DIAMONDS))
        assertEquals(BlackjackResult.PUSH, BlackjackRules.resolveNaturals(player, dealer))
    }

    @Test
    fun `no natural when neither hand is a blackjack`() {
        val player = listOf(card(Rank.NINE, Suit.CLUBS), card(Rank.EIGHT, Suit.DIAMONDS))
        val dealer = listOf(card(Rank.TEN, Suit.CLUBS), card(Rank.SEVEN, Suit.DIAMONDS))
        assertEquals(null, BlackjackRules.resolveNaturals(player, dealer))
    }

    // --- dealer stands on all 17s ---------------------------------------------------

    @Test
    fun `dealer stands on hard 17`() {
        val dealerStart = listOf(card(Rank.TEN, Suit.CLUBS), card(Rank.SEVEN, Suit.DIAMONDS))
        var drawCalls = 0
        val finalHand = BlackjackRules.playDealer(dealerStart) { drawCalls++; card(Rank.TWO) }
        assertEquals(0, drawCalls)
        assertEquals(dealerStart, finalHand)
    }

    @Test
    fun `dealer stands on soft 17`() {
        val dealerStart = listOf(card(Rank.ACE, Suit.CLUBS), card(Rank.SIX, Suit.DIAMONDS))
        var drawCalls = 0
        val finalHand = BlackjackRules.playDealer(dealerStart) { drawCalls++; card(Rank.TWO) }
        assertEquals(0, drawCalls) // stands on ALL 17s, including soft
        assertEquals(17, Cards.bestHandValue(finalHand))
    }

    @Test
    fun `dealer hits on 16 and below until reaching 17 or more`() {
        val dealerStart = listOf(card(Rank.TEN, Suit.CLUBS), card(Rank.SIX, Suit.DIAMONDS)) // 16
        val extraCards = ArrayDeque(listOf(card(Rank.TWO, Suit.HEARTS), card(Rank.THREE, Suit.SPADES)))
        val finalHand = BlackjackRules.playDealer(dealerStart) { extraCards.removeFirst() }
        // 16 -> +2 = 18, stands (only one extra card needed)
        assertEquals(18, Cards.bestHandValue(finalHand))
        assertEquals(3, finalHand.size)
    }

    // --- showdown --------------------------------------------------------------------

    @Test
    fun `higher total wins the showdown`() {
        assertEquals(BlackjackResult.PLAYER_WIN, BlackjackRules.resolveShowdown(playerTotal = 20, dealerTotal = 18))
        assertEquals(BlackjackResult.DEALER_WIN, BlackjackRules.resolveShowdown(playerTotal = 18, dealerTotal = 20))
    }

    @Test
    fun `dealer bust is a player win`() {
        assertEquals(BlackjackResult.PLAYER_WIN, BlackjackRules.resolveShowdown(playerTotal = 18, dealerTotal = 22))
    }

    @Test
    fun `equal totals push`() {
        assertEquals(BlackjackResult.PUSH, BlackjackRules.resolveShowdown(playerTotal = 19, dealerTotal = 19))
    }

    // --- blackjack 3:2 payout, rounded up in the player's favor ---------------------

    @Test
    fun `blackjack pays exact 3 to 2 on even wagers`() {
        assertEquals(15, BlackjackRules.outcomeFor(BlackjackResult.PLAYER_BLACKJACK, wagerMinutes = 10))
    }

    @Test
    fun `blackjack payout rounds up to the whole minute on odd wagers`() {
        // 5 * 1.5 = 7.5 -> rounds up to 8, not down to 7.
        assertEquals(8, BlackjackRules.outcomeFor(BlackjackResult.PLAYER_BLACKJACK, wagerMinutes = 5))
    }

    @Test
    fun `regular win pays 1 to 1`() {
        assertEquals(10, BlackjackRules.outcomeFor(BlackjackResult.PLAYER_WIN, wagerMinutes = 10))
    }

    @Test
    fun `dealer win and player bust lose the full wager`() {
        assertEquals(-10, BlackjackRules.outcomeFor(BlackjackResult.DEALER_WIN, wagerMinutes = 10))
        assertEquals(-10, BlackjackRules.outcomeFor(BlackjackResult.PLAYER_BUST, wagerMinutes = 10))
    }

    @Test
    fun `push returns the wager with zero net outcome`() {
        assertEquals(0, BlackjackRules.outcomeFor(BlackjackResult.PUSH, wagerMinutes = 10))
    }

    // --- engine-level double down --------------------------------------------------

    @Test
    fun `double down requires bankroll to cover 2x wager`() {
        val engine = BlackjackEngine(Random(7))
        val state = playUntilPlayerTurnOrNatural(engine, wagerMinutes = 5)
        if (state.phase != BlackjackPhase.PLAYER_TURN) return // natural round, nothing to double
        try {
            engine.doubleDown(state, availableBankrollMinutes = 9)
            org.junit.Assert.fail("Expected IllegalArgumentException for insufficient bankroll")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `double down doubles the wager, draws exactly one card, and settles`() {
        // Try several seeds until we land a non-natural opening hand, so the double-down path is exercised.
        for (seed in 0..50) {
            val engine = BlackjackEngine(Random(seed))
            val state = engine.startRound(5)
            if (state.phase != BlackjackPhase.PLAYER_TURN) continue
            val doubled = engine.doubleDown(state, availableBankrollMinutes = 10)
            assertEquals(10, doubled.wagerMinutes)
            assertTrue(doubled.doubled)
            assertEquals(3, doubled.playerHand.size)
            assertEquals(BlackjackPhase.SETTLED, doubled.phase)
            return
        }
        org.junit.Assert.fail("Could not find a non-natural opening hand across seeds 0..50")
    }

    // --- engine-level round smoke test: 52-card single deck integrity -------------

    @Test
    fun `a round never draws more than the 52 cards in a single deck`() {
        val engine = BlackjackEngine(Random(123))
        var state = engine.startRound(5)
        var guard = 0
        while (state.phase == BlackjackPhase.PLAYER_TURN && guard < 20) {
            state = engine.hit(state)
            guard++
        }
        val totalDrawn = state.playerHand.size + state.dealerHand.size
        assertTrue(totalDrawn <= 52)
        assertEquals(BlackjackPhase.SETTLED, state.phase)
    }

    private fun playUntilPlayerTurnOrNatural(engine: BlackjackEngine, wagerMinutes: Int): BlackjackRoundState =
        engine.startRound(wagerMinutes)
}
