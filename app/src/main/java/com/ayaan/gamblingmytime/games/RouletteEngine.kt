package com.ayaan.gamblingmytime.games

import kotlin.random.Random

enum class PocketColor { RED, BLACK, GREEN }

/** One bet per spin (v1) — no split/street/corner bets. Net-outcome payouts, not "return incl. stake". */
sealed class RouletteBet {
    data class ColorBet(val color: PocketColor) : RouletteBet() // 1:1, color must be RED or BLACK
    data class Parity(val even: Boolean) : RouletteBet() // 1:1
    data class Dozen(val dozen: Int) : RouletteBet() { // 2:1; dozen in 1..3 => 1-12 / 13-24 / 25-36
        init { require(dozen in 1..3) { "dozen must be 1, 2, or 3" } }
    }
    data class Straight(val number: Int) : RouletteBet() { // 35:1
        init { require(number in 0..36) { "number must be 0..36" } }
    }
}

data class RouletteRoundResult(val number: Int, val color: PocketColor, val outcomeMinutes: Int)

/** European single-zero wheel: 37 pockets (0..36). */
object Roulette {
    private val RED_NUMBERS = setOf(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)

    fun colorOf(number: Int): PocketColor = when {
        number == 0 -> PocketColor.GREEN
        number in RED_NUMBERS -> PocketColor.RED
        else -> PocketColor.BLACK
    }

    /** Net minutes for [wagerMinutes] on [bet] given the spun [number]: positive win, negative loss. */
    fun payout(bet: RouletteBet, wagerMinutes: Int, number: Int): Int {
        require(wagerMinutes > 0) { "wagerMinutes must be positive" }
        return when (bet) {
            is RouletteBet.ColorBet -> if (number != 0 && colorOf(number) == bet.color) wagerMinutes else -wagerMinutes
            is RouletteBet.Parity -> if (number != 0 && (number % 2 == 0) == bet.even) wagerMinutes else -wagerMinutes
            is RouletteBet.Dozen -> {
                if (number == 0) -wagerMinutes
                else if (((number - 1) / 12) + 1 == bet.dozen) wagerMinutes * 2 else -wagerMinutes
            }
            is RouletteBet.Straight -> if (number == bet.number) wagerMinutes * 35 else -wagerMinutes
        }
    }
}

/** Wraps a spin (via the injected [random]) and its payout math into one round result. */
class RouletteEngine(private val random: Random = SecureRandomSource) {

    fun spin(): Int = random.nextInt(37)

    fun spinAndSettle(bet: RouletteBet, wagerMinutes: Int): RouletteRoundResult {
        val number = spin()
        return RouletteRoundResult(number, Roulette.colorOf(number), Roulette.payout(bet, wagerMinutes, number))
    }
}
