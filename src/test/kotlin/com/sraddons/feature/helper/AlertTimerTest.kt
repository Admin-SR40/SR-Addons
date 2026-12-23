package com.sraddons.feature.helper

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertTimerTest {
    @Test
    fun `a world change discards both the previous delay and latched alert`() {
        val timer = AlertTimer()
        assertFalse(timer.update(0, true, 3))
        timer.reset()
        assertFalse(timer.update(20_000, true, 3))
        assertTrue(timer.update(23_000, true, 3))
        timer.reset()
        assertTrue(timer.update(50_000, true, 0))
    }

    @Test
    fun `glitches do not count as sustained lag or sustained recovery`() {
        val timer = AlertTimer()
        assertFalse(timer.update(0, true, 3))
        assertFalse(timer.update(2_000, false, 3))
        assertFalse(timer.update(3_000, true, 3))
        assertTrue(timer.update(6_000, true, 3))
        assertFalse(timer.update(6_001, false, 3))
        assertFalse(timer.update(66_000, true, 3))
        assertFalse(timer.update(67_000, false, 3))
        assertFalse(timer.update(127_000, false, 3))
        assertFalse(timer.update(128_000, true, 3))
        assertTrue(timer.update(131_000, true, 3))
    }
}
