package com.sraddons.compatibility.skyblocker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// COMPAT HEAD (SkyBlocker)
class RecipeNavigationTest {
    private val level = Any()
    private val items = List(53) { Any() }
    private val search = RecipeHistory.Search.capture("flare", items)
    private val results = RecipeHistory.Page(null, 2, 3)
    private val favorites = RecipeHistory.Page(null, 1, 2, RecipeListing.Favorites)
    private val detail = RecipeHistory.Page(listOf("Alert Flare", "SOS Flare"), 1, 2)

    @Test
    fun `reopening restores the exact detail and back path through favorites`() {
        val session = RecipeHistory.Session()
        val original = RecipeHistory()
        original.remember(results)
        original.remember(favorites)
        session.save(level, search, original, detail)
        original.clear()

        val reopened = RecipeHistory()
        assertNull(session.restore(level, search, reopened, favorites = false))
        assertNull(reopened.previous())
        assertEquals(detail, session.restore(level, search, reopened, favorites = true))
        assertEquals(favorites, reopened.previous())
        assertEquals(results, reopened.previous())
        assertNull(reopened.previous())
    }

    @Test
    fun `a different world query filter or repository invalidates a saved page`() {
        val history = RecipeHistory()
        val session = RecipeHistory.Session()
        session.save(level, search, history, results)
        assertNull(session.restore(Any(), search, history, true))

        fun reopen(
            results: List<*>,
            query: String = "flare",
        ) = session.restore(level, RecipeHistory.Search.capture(query, results), history, true)

        assertNull(reopen(items, "tuba"))
        assertNull(reopen(items.take(20)))
        assertNull(reopen(List(53) { Any() }))
        // A different filter can leave both the count and the first item unchanged.
        assertNull(reopen(items.toMutableList().also { it[20] = Any() }))
        assertNull(reopen(items.toMutableList().also { it.reverse() }))
        assertEquals(results, reopen(items.toList()))

        session.save(null, search, history, detail)
        assertNull(session.restore(level, search, history, true))
        assertNull(session.restore(null, search, history, true))
    }

    @Test
    fun `a new search clears temporary lists and drill downs`() {
        val history = RecipeHistory()
        history.remember(results)
        history.remember(favorites)
        history.remember(detail)
        history.remember(RecipeHistory.Page(null, 0, 1))
        assertEquals(RecipeHistory.Page(null, 0, 1), history.previous())
        assertNull(history.previous())
    }
}
// COMPAT END (SkyBlocker)
