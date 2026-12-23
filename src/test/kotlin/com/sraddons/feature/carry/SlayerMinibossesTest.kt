package com.sraddons.feature.carry

import kotlin.test.Test
import kotlin.test.assertEquals

class SlayerMinibossesTest {
    private val t5Wolves = listOf("Follower Soul", "Primal Soul")
    private val legacy = SlayerMinibosses.defaults - t5Wolves

    @Test
    fun `adds wolf minis to unmodified legacy defaults regardless of set order`() {
        assertEquals(19, legacy.size)
        assertEquals(21, SlayerMinibosses.defaults.size)
        assertEquals(SlayerMinibosses.defaults, SlayerMinibosses.forLoad(legacy.reversed()))
    }

    @Test
    fun `keeps custom lists and deliberate removals`() {
        for (names in listOf(emptyList(), legacy + "Custom Mob", legacy - "Sven Alpha")) {
            assertEquals(names, SlayerMinibosses.forLoad(names))
        }
        assertEquals(legacy, SlayerMinibosses.forLoad(legacy, SlayerMinibosses.VERSION))
    }
}
