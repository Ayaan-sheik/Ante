package com.ayaan.gamblingmytime.games

import kotlin.random.Random

/** A standard 52-card suit. [isRed] drives card-face coloring in the UI. */
enum class Suit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false)
}

/** Blackjack card value. Aces are valued high (11) here; [Cards.bestHandValue] softens them as needed. */
enum class Rank(val symbol: String, val value: Int) {
    TWO("2", 2), THREE("3", 3), FOUR("4", 4), FIVE("5", 5), SIX("6", 6),
    SEVEN("7", 7), EIGHT("8", 8), NINE("9", 9), TEN("10", 10),
    JACK("J", 10), QUEEN("Q", 10), KING("K", 10), ACE("A", 11)
}

data class Card(val rank: Rank, val suit: Suit) {
    override fun toString(): String = "${rank.symbol}${suit.symbol}"
}

/** Pure helpers for building/scoring a single 52-card deck. No splits/multi-deck support (v1). */
object Cards {

    fun freshShuffledDeck(random: Random): ArrayDeque<Card> {
        val cards = Suit.entries.flatMap { suit -> Rank.entries.map { rank -> Card(rank, suit) } }
        return ArrayDeque(cards.shuffled(random))
    }

    /** Best total <= 21 if achievable by softening aces from 11 down to 1, otherwise the raw (busting) total. */
    fun bestHandValue(cards: List<Card>): Int {
        var total = cards.sumOf { it.rank.value }
        var softAces = cards.count { it.rank == Rank.ACE }
        while (total > 21 && softAces > 0) {
            total -= 10
            softAces--
        }
        return total
    }

    /** True if the best-value computation still has an ace counted as 11 (i.e. hand isn't "hard"). */
    fun isSoft(cards: List<Card>): Boolean {
        var total = cards.sumOf { it.rank.value }
        var softAces = cards.count { it.rank == Rank.ACE }
        while (total > 21 && softAces > 0) {
            total -= 10
            softAces--
        }
        return softAces > 0
    }

    fun isBust(cards: List<Card>): Boolean = bestHandValue(cards) > 21

    fun isBlackjack(cards: List<Card>): Boolean = cards.size == 2 && bestHandValue(cards) == 21
}
