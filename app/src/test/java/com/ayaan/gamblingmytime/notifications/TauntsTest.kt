package com.ayaan.gamblingmytime.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TauntsTest {

    @Test
    fun `low time message includes app name and minutes`() {
        val message = Taunts.pickLowTimeMessage("Doomscroll", minutesLeft = 3, random = Random(1))
        assertTrue(message.contains("Doomscroll"))
        assertTrue(message.contains("3"))
    }

    @Test
    fun `low time message pluralizes minutes correctly`() {
        val singular = Taunts.pickLowTimeMessage("App", minutesLeft = 1, random = Random(1))
        val plural = Taunts.pickLowTimeMessage("App", minutesLeft = 2, random = Random(1))
        assertFalse(singular.contains("1 minutes"))
        assertTrue(plural.contains("2 minutes"))
    }

    @Test
    fun `bust message includes app name`() {
        val message = Taunts.pickBustMessage("Doomscroll", random = Random(2))
        assertTrue(message.contains("Doomscroll"))
    }

    @Test
    fun `morning message includes app name and minutes`() {
        val message = Taunts.pickMorningMessage("Doomscroll", minutes = 30, random = Random(3))
        assertTrue(message.contains("Doomscroll"))
        assertTrue(message.contains("30"))
    }

    @Test
    fun `message selection is deterministic for a fixed seed`() {
        val first = Taunts.pickLowTimeMessage("App", 5, random = Random(42))
        val second = Taunts.pickLowTimeMessage("App", 5, random = Random(42))
        assertTrue(first == second)
    }
}
