package com.ayaan.gamblingmytime.games

import kotlin.math.ceil
import kotlin.random.Random

enum class BlackjackPhase { PLAYER_TURN, DEALER_TURN, SETTLED }

enum class BlackjackResult { PLAYER_BLACKJACK, PLAYER_WIN, DEALER_WIN, PUSH, PLAYER_BUST }

/**
 * Immutable snapshot of a single round. [dealerHoleCardHidden] tells the UI whether to render the
 * dealer's second card face-down (true) or reveal it (false, once the round reaches DEALER_TURN
 * or SETTLED). [wagerMinutes] reflects the *current* stake — it doubles in place on [BlackjackEngine.doubleDown].
 */
data class BlackjackRoundState(
    val playerHand: List<Card>,
    val dealerHand: List<Card>,
    val phase: BlackjackPhase,
    val wagerMinutes: Int,
    val doubled: Boolean = false,
    val result: BlackjackResult? = null,
    /** Net minutes vs. the original wager once [phase] is SETTLED: positive win, negative loss, 0 push. */
    val outcomeMinutes: Int? = null
) {
    val dealerHoleCardHidden: Boolean get() = phase == BlackjackPhase.PLAYER_TURN
    val playerTotal: Int get() = Cards.bestHandValue(playerHand)
    val dealerTotal: Int get() = Cards.bestHandValue(dealerHand)
}

/**
 * Pure round-resolution rules, deliberately free of deck/RNG concerns so they're directly
 * unit-testable against hand-crafted hands (no need to reverse-engineer a shuffle seed).
 */
object BlackjackRules {

    /** If either hand is a natural blackjack the round settles immediately; null if play continues. */
    fun resolveNaturals(playerHand: List<Card>, dealerHand: List<Card>): BlackjackResult? {
        val playerBlackjack = Cards.isBlackjack(playerHand)
        val dealerBlackjack = Cards.isBlackjack(dealerHand)
        return when {
            playerBlackjack && dealerBlackjack -> BlackjackResult.PUSH
            playerBlackjack -> BlackjackResult.PLAYER_BLACKJACK
            dealerBlackjack -> BlackjackResult.DEALER_WIN
            else -> null
        }
    }

    /** Dealer hits while under hard/soft 17, stands on all 17s. [draw] supplies the next card. */
    fun playDealer(dealerHand: List<Card>, draw: () -> Card): List<Card> {
        var hand = dealerHand
        while (Cards.bestHandValue(hand) < 17) {
            hand = hand + draw()
        }
        return hand
    }

    /** Compares final totals once both hands are settled (dealer already stood or busted). */
    fun resolveShowdown(playerTotal: Int, dealerTotal: Int): BlackjackResult = when {
        dealerTotal > 21 -> BlackjackResult.PLAYER_WIN
        playerTotal > dealerTotal -> BlackjackResult.PLAYER_WIN
        playerTotal < dealerTotal -> BlackjackResult.DEALER_WIN
        else -> BlackjackResult.PUSH
    }

    /** 3:2 blackjack payout, rounded up (ceil) to whole minutes in the player's favor. */
    fun outcomeFor(result: BlackjackResult, wagerMinutes: Int): Int = when (result) {
        BlackjackResult.PLAYER_BLACKJACK -> ceil(wagerMinutes * 1.5).toInt()
        BlackjackResult.PLAYER_WIN -> wagerMinutes
        BlackjackResult.DEALER_WIN, BlackjackResult.PLAYER_BUST -> -wagerMinutes
        BlackjackResult.PUSH -> 0
    }
}

/**
 * Single-deck, no-split blackjack. One [BlackjackEngine] instance plays one round at a time —
 * call [startRound] to begin, then [hit]/[stand]/[doubleDown] until SETTLED. All the actual rules
 * (naturals, dealer-stands-on-17, payouts) live in [BlackjackRules] so they can be tested without
 * a real shuffled deck.
 */
class BlackjackEngine(private val random: Random = SecureRandomSource) {

    private var deck: ArrayDeque<Card> = ArrayDeque()

    fun startRound(wagerMinutes: Int): BlackjackRoundState {
        require(wagerMinutes > 0) { "wagerMinutes must be positive" }
        deck = Cards.freshShuffledDeck(random)
        val player = listOf(draw(), draw())
        val dealer = listOf(draw(), draw())

        val naturalResult = BlackjackRules.resolveNaturals(player, dealer)
        if (naturalResult != null) {
            val outcome = BlackjackRules.outcomeFor(naturalResult, wagerMinutes)
            return BlackjackRoundState(player, dealer, BlackjackPhase.SETTLED, wagerMinutes, result = naturalResult, outcomeMinutes = outcome)
        }
        return BlackjackRoundState(player, dealer, BlackjackPhase.PLAYER_TURN, wagerMinutes)
    }

    fun hit(state: BlackjackRoundState): BlackjackRoundState {
        require(state.phase == BlackjackPhase.PLAYER_TURN) { "Can only hit during the player's turn" }
        val newHand = state.playerHand + draw()
        if (Cards.isBust(newHand)) {
            val outcome = BlackjackRules.outcomeFor(BlackjackResult.PLAYER_BUST, state.wagerMinutes)
            return state.copy(
                playerHand = newHand,
                phase = BlackjackPhase.SETTLED,
                result = BlackjackResult.PLAYER_BUST,
                outcomeMinutes = outcome
            )
        }
        return state.copy(playerHand = newHand)
    }

    fun stand(state: BlackjackRoundState): BlackjackRoundState {
        require(state.phase == BlackjackPhase.PLAYER_TURN) { "Can only stand during the player's turn" }
        return playDealerAndSettle(state)
    }

    /** Requires the bankroll to cover 2x the current wager; draws exactly one card then stands. */
    fun doubleDown(state: BlackjackRoundState, availableBankrollMinutes: Int): BlackjackRoundState {
        require(state.phase == BlackjackPhase.PLAYER_TURN) { "Can only double down during the player's turn" }
        require(state.playerHand.size == 2) { "Can only double down on the initial two cards" }
        require(availableBankrollMinutes >= state.wagerMinutes * 2) { "Bankroll can't cover doubling the wager" }
        val newHand = state.playerHand + draw()
        val doubledWager = state.wagerMinutes * 2
        if (Cards.isBust(newHand)) {
            val outcome = BlackjackRules.outcomeFor(BlackjackResult.PLAYER_BUST, doubledWager)
            return state.copy(
                playerHand = newHand,
                wagerMinutes = doubledWager,
                doubled = true,
                phase = BlackjackPhase.SETTLED,
                result = BlackjackResult.PLAYER_BUST,
                outcomeMinutes = outcome
            )
        }
        return playDealerAndSettle(state.copy(playerHand = newHand, wagerMinutes = doubledWager, doubled = true))
    }

    private fun playDealerAndSettle(state: BlackjackRoundState): BlackjackRoundState {
        val dealerHand = BlackjackRules.playDealer(state.dealerHand) { draw() }
        val playerTotal = Cards.bestHandValue(state.playerHand)
        val dealerTotal = Cards.bestHandValue(dealerHand)
        val result = BlackjackRules.resolveShowdown(playerTotal, dealerTotal)
        val outcome = BlackjackRules.outcomeFor(result, state.wagerMinutes)
        return state.copy(
            dealerHand = dealerHand,
            phase = BlackjackPhase.SETTLED,
            result = result,
            outcomeMinutes = outcome
        )
    }

    private fun draw(): Card {
        if (deck.isEmpty()) deck = Cards.freshShuffledDeck(random)
        return deck.removeFirst()
    }
}
