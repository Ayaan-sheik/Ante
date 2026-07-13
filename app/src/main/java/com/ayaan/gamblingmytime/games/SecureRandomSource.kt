package com.ayaan.gamblingmytime.games

import java.security.SecureRandom
import kotlin.random.Random

/** Production randomness backed by the platform CSPRNG; tests can still inject seeded Random. */
object SecureRandomSource : Random() {
    private val delegate = SecureRandom()

    override fun nextBits(bitCount: Int): Int {
        if (bitCount == 0) return 0
        return delegate.nextInt().ushr(32 - bitCount)
    }
}
