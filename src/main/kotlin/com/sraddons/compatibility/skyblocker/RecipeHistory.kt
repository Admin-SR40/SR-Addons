package com.sraddons.compatibility.skyblocker

// COMPAT HEAD (SkyBlocker)
// SkyBlocker replaces the entire recipe list on a drill-down. Its search/filter
// and search results stay in place, so the original list page needs no recipe data.
internal class RecipeHistory {
    data class Page(
        val recipes: List<*>?,
        val index: Int,
        val count: Int,
    )

    private val pages = ArrayDeque<Page>()

    fun remember(
        recipes: List<*>?,
        index: Int,
        count: Int,
    ) {
        if (recipes == null) clear()
        // Some ingredients have hundreds of usages. Always retain the search page.
        if (pages.size == 32) pages.removeAt(1)
        pages.addLast(Page(recipes, index, count))
    }

    fun previous(): Page? = pages.removeLastOrNull()

    fun canGoBack(): Boolean = pages.isNotEmpty()

    fun clear() = pages.clear()
}
// COMPAT END (SkyBlocker)
