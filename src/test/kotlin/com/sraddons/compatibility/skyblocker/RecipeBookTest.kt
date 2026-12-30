package com.sraddons.compatibility.skyblocker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// COMPAT HEAD (SkyBlocker)
class RecipeBookTest {
    @Test
    fun `back restores nested recipe pages and the original search page`() {
        val history = RecipeHistory()
        val flares = listOf("Alert Flare", "SOS Flare")
        val powder = listOf("Molten Powder", "Alert Flare", "Other usage")
        assertFalse(history.canGoBack())
        assertNull(history.previous())

        history.remember(null, 4, 7)
        history.remember(flares, 1, 2)
        history.remember(powder, 0, 3)
        assertTrue(history.canGoBack())
        assertEquals(RecipeHistory.Page(powder, 0, 3), history.previous())
        assertEquals(RecipeHistory.Page(flares, 1, 2), history.previous())
        assertEquals(RecipeHistory.Page(null, 4, 7), history.previous())
        assertFalse(history.canGoBack())
        assertNull(history.previous())
    }

    @Test
    fun `a new search and clearing the book discard old navigation`() {
        val history = RecipeHistory()
        history.remember(null, 2, 5)
        history.remember(listOf("Alert Flare"), 0, 1)
        history.remember(null, 1, 3)
        assertEquals(RecipeHistory.Page(null, 1, 3), history.previous())
        assertNull(history.previous())

        history.remember(null, 0, 1)
        history.clear()
        assertFalse(history.canGoBack())
        assertNull(history.previous())
    }

    @Test
    fun `deep navigation retains the search page and the 31 most recent recipe pages`() {
        val history = RecipeHistory()
        history.remember(null, 3, 10)
        repeat(40) { history.remember(listOf(it), 0, 1) }
        for (index in 39 downTo 9) {
            assertEquals(RecipeHistory.Page(listOf(index), 0, 1), history.previous())
        }
        assertEquals(RecipeHistory.Page(null, 3, 10), history.previous())
        assertNull(history.previous())
    }

    @Test
    fun `dungeon fragments default to one in search and all eight in an adaptive belt`() {
        val sacks = setOf("LIVID_FRAGMENT", "SCARF_FRAGMENT")
        val result = assertNotNull(SackRequest.create("LIVID_FRAGMENT", sacks))
        assertEquals(1, result.amount)
        assertEquals("gfs LIVID_FRAGMENT 12", result.command("12"))
        val grid = List(9) { if (it == 4) "ADAPTIVE_BELT" to 1 else "SCARF_FRAGMENT" to 1 }
        val recipe = assertNotNull(SackRequest.create("SCARF_FRAGMENT", sacks, grid))
        assertEquals(8, recipe.amount)
        assertEquals("gfs SCARF_FRAGMENT 8", recipe.command(recipe.amount.toString()))
    }

    @Test
    fun `alert flare suggests only the selected sack ingredient`() {
        val sacks = setOf("ENCHANTED_SULPHUR", "MOLTEN_POWDER")
        val ingredients =
            listOf(
                "ENCHANTED_SULPHUR" to 32,
                "INFERNO_VERTEX" to 8,
                "MOLTEN_POWDER" to 64,
                "INFERNO_VERTEX" to 8,
                "WARNING_FLARE" to 1,
            )
        val gunpowder = assertNotNull(SackRequest.create("ENCHANTED_SULPHUR", sacks, ingredients))
        assertEquals(32, gunpowder.amount)
        assertEquals("gfs ENCHANTED_SULPHUR 32", gunpowder.command(gunpowder.amount.toString()))
        assertEquals(64, SackRequest.create("MOLTEN_POWDER", sacks, ingredients)?.amount)
        assertNull(SackRequest.create("INFERNO_VERTEX", sacks, ingredients))
        assertNull(SackRequest.create("WARNING_FLARE", sacks, ingredients))
    }

    @Test
    fun `repeated slots share one total while metadata variants stay separate`() {
        val sacks = setOf("INK_SACK", "INK_SACK-4", "INK_SACK-3")
        val ingredients = listOf("INK_SACK-4" to 8, "INK_SACK:4" to 7, "INK_SACK-3" to 2, "INK_SACK" to 6)
        for (id in listOf("INK_SACK-4", "INK_SACK:4")) {
            val lapis = assertNotNull(SackRequest.create(id, sacks, ingredients))
            assertEquals(15, lapis.amount)
            assertEquals("gfs INK_SACK:4 15", lapis.command("15"))
        }
    }

    @Test
    fun `search defaults to one and submission uses the edited quantity`() {
        val request = assertNotNull(SackRequest.create("SULPHUR", setOf("SULPHUR")))
        assertEquals(1, request.amount)
        assertEquals("gfs SULPHUR 1", request.command("1"))
        assertEquals("gfs SULPHUR 32", request.command("0032"))
        assertEquals("gfs SULPHUR 1001", request.command("1001"))
        assertEquals("gfs SULPHUR 2147483647", request.command(Int.MAX_VALUE.toString()))
        assertEquals("gfs SULPHUR 1000", request.command("1k"))
        for (text in listOf("", "0", "-1", "+1", " 1", "1 ", "1.5", "1\n2", "2147483648")) {
            assertNull(request.command(text), text)
        }
    }

    @Test
    fun `unknown and malformed ids cannot generate sack commands`() {
        assertNull(SackRequest.create("SULPHUR", emptySet<String>()))
        assertNull(SackRequest.create("SULPHUR", setOf("ENCHANTED_SULPHUR")))
        for (id in listOf("", "Gunpowder", "SULPHUR 1", "SULPHUR\nwarp", "/warp", "LOG-", "LOG-X", "LOG-1-2")) {
            assertNull(SackRequest.create(id, setOf(id)), id)
        }
    }

    @Test
    fun `a recipe requires a matching positive total that fits in an integer`() {
        val id = "SULPHUR"
        val sacks = setOf(id)
        assertNull(SackRequest.create(id, sacks, emptyList()))
        assertNull(SackRequest.create(id, sacks, listOf("ENCHANTED_SULPHUR" to 32)))
        assertNull(SackRequest.create(id, sacks, listOf(id to 0)))
        assertNull(SackRequest.create(id, sacks, listOf(id to -1)))
        assertNull(SackRequest.create(id, sacks, listOf(id to Int.MAX_VALUE, id to 1)))
        assertEquals(Int.MAX_VALUE, SackRequest.create(id, sacks, listOf(id to Int.MAX_VALUE))?.amount)
    }

    @Test
    fun `amount buttons recover invalid input and clamp without integer overflow`() {
        for (step in listOf(1, 10, 100, 1000)) {
            assertEquals(1 + step, SackRequest.step("1", step))
            assertEquals(1, SackRequest.step("1", -step))
            assertEquals(1001 - step, SackRequest.step("1001", -step))
            assertEquals(Int.MAX_VALUE, SackRequest.step(Int.MAX_VALUE.toString(), step))
        }
        assertEquals(10, SackRequest.step("", 10))
        assertEquals(100, SackRequest.step("invalid", 100))
        assertEquals(10, SackRequest.step("+42", 10))
        assertEquals(1, SackRequest.step("", -10))
    }
}
// COMPAT END (SkyBlocker)
