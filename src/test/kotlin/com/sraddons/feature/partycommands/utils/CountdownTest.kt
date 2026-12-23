package com.sraddons.feature.partycommands.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CountdownTest {
    private val start = 3_987_654_321L
    private val second = 1_000_000_000L

    @Test
    fun `one second queue cannot fire early or twice`() {
        val countdown = CountdownManager.Countdown(1, "F7", cancelHintPending = true, startedNanos = start)
        assertFalse(countdown.advance(start + second - 1))
        assertEquals(1, countdown.remainingSeconds)
        assertTrue(countdown.advance(start + second))
        assertEquals(0, countdown.remainingSeconds)
        assertFalse(countdown.advance(start + 2 * second))
        assertFalse(countdown.takeCancelHint(start + 2 * second))
    }

    @Test
    fun `delayed ticks skip missed reminders without shifting the deadline`() {
        val countdown = CountdownManager.Countdown(10, "M7", cancelHintPending = false, startedNanos = start)
        assertTrue(countdown.advance(start + 7 * second + second / 2))
        assertEquals(3, countdown.remainingSeconds)
        assertFalse(countdown.advance(start + 8 * second - 1))
        assertFalse(countdown.takeCancelHint(start + 8 * second))
        assertTrue(countdown.advance(start + 12 * second))
        assertEquals(0, countdown.remainingSeconds)
    }

    @Test
    fun `a replacement queue uses its own cancel hint delay and sends only once`() {
        val replacement = CountdownManager.Countdown(3, "T5", cancelHintPending = true, startedNanos = start + second / 4)
        assertFalse(replacement.takeCancelHint(start + second / 2))
        assertTrue(replacement.takeCancelHint(start + 3 * second / 4))
        assertFalse(replacement.takeCancelHint(start + second))
    }
}
