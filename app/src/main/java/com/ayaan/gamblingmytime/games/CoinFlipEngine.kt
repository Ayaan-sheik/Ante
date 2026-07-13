package com.ayaan.gamblingmytime.games

import kotlin.random.Random

enum class CoinSide { HEADS, TAILS }

/**
 * Immutable snapshot of a coin-flip "ladder" — win and the pot doubles, letting the player either
 * ride again (double-or-nothing) or cash out; a single loss zeroes the whole pot. [active] is true
 * only while the pot is still live (post-win, pre-cashout/loss).
 */
data class CoinFlipState(
    val initialWagerMinutes: Int,
    val potMinutes: Int,
    val flips: Int,
    val lastPick: CoinSide?,
    val lastResult: CoinSide?,
    val active: Boolean,
    val busted: Boolean = false,
    val cashedOut: Boolean = false,
    /** Net minutes vs. the original wager once the round is over (active == false). */
    val outcomeMinutes: Int? = null
)

/** True 50/50 coin flips via the injected [random], one call to [Random.nextBoolean] per flip. */
class CoinFlipEngine(private val random: Random = SecureRandomSource) {

    fun startFlip(wagerMinutes: Int, pick: CoinSide): CoinFlipState {
        require(wagerMinutes > 0) { "wagerMinutes must be positive" }
        val result = flip()
        return if (result == pick) {
            CoinFlipState(
                initialWagerMinutes = wagerMinutes,
                potMinutes = wagerMinutes * 2,
                flips = 1,
                lastPick = pick,
                lastResult = result,
                active = true
            )
        } else {
            CoinFlipState(
                initialWagerMinutes = wagerMinutes,
                potMinutes = 0,
                flips = 1,
                lastPick = pick,
                lastResult = result,
                active = false,
                busted = true,
                outcomeMinutes = -wagerMinutes
            )
        }
    }

    /** "Let it ride": doubles the pot again on a win, zeroes it on a loss. */
    fun ride(state: CoinFlipState, pick: CoinSide): CoinFlipState {
        require(state.active) { "Can only ride while the pot is still active" }
        val result = flip()
        return if (result == pick) {
            state.copy(potMinutes = state.potMinutes * 2, flips = state.flips + 1, lastPick = pick, lastResult = result)
        } else {
            state.copy(
                potMinutes = 0,
                flips = state.flips + 1,
                lastPick = pick,
                lastResult = result,
                active = false,
                busted = true,
                outcomeMinutes = -state.initialWagerMinutes
            )
        }
    }

    fun cashOut(state: CoinFlipState): CoinFlipState {
        require(state.active) { "Can only cash out while the pot is still active" }
        val net = state.potMinutes - state.initialWagerMinutes
        return state.copy(active = false, cashedOut = true, outcomeMinutes = net)
    }

    private fun flip(): CoinSide = if (random.nextBoolean()) CoinSide.HEADS else CoinSide.TAILS
}
