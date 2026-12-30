package com.sraddons.compatibility.skyblocker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// COMPAT HEAD (SkyBlocker)
class RecipeBatchTest {
    @Test
    fun `total all matching slots before subtracting inventory once`() {
        val id = "SCARF_FRAGMENT"
        val ingredients = List(8) { id to 1 } + ("ADAPTIVE_BELT" to 1)
        val request = assertNotNull(SackRequest.create(id, setOf(id), ingredients))
        val batch = RecipeBatch(1)
        val plan = assertNotNull(batch.plan(3, request.amount, 5))
        assertEquals(24, plan.required)
        assertEquals(19, plan.missing)
        assertEquals("gfs SCARF_FRAGMENT 19", request.command(plan.missing.toString()))
        assertEquals(3, batch.crafts)
        assertEquals(3, batch.plan(batch.crafts, 1, 0)?.required)
    }

    @Test
    fun `output count does not multiply inputs and sufficient materials never request zero`() {
        val batch = RecipeBatch(4)
        val plan = assertNotNull(batch.plan(2, 3, 7))
        assertEquals(8, plan.output)
        assertEquals(6, plan.required)
        assertEquals(0, plan.missing)
        val request = assertNotNull(SackRequest.create("INK_SACK-4", setOf("INK_SACK-4")))
        assertNull(request.command(plan.missing.toString()))
        assertTrue(request.matches("INK_SACK:4"))
        assertTrue(request.matches("INK_SACK-4"))
        assertFalse(request.matches("INK_SACK-3"))
        assertFalse(request.matches("INK_SACK"))
    }

    @Test
    fun `invalid edits cannot overflow or overwrite the last valid craft count`() {
        val batch = RecipeBatch(2)
        assertNotNull(batch.plan(4, 3, 0))
        assertNull(batch.plan(0, 1, 0))
        assertNull(batch.plan(Int.MAX_VALUE, 1, 0))
        assertNull(batch.plan(2, Int.MAX_VALUE, 0))
        assertNull(batch.plan(3, 0, 0))
        assertEquals(4, batch.crafts)
    }
}
// COMPAT END (SkyBlocker)
