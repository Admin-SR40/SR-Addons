package com.sraddons.compatibility.skyblocker

import net.minecraft.world.item.ItemStack
import java.lang.ref.WeakReference

// COMPAT HEAD (SkyBlocker)
// Only temporary lists need an override. SkyBlocker owns the full search results.
internal sealed interface RecipeListing {
    data object Favorites : RecipeListing

    class Single(
        val stack: ItemStack,
    ) : RecipeListing
}

internal class RecipeHistory {
    data class Page(
        val recipes: List<*>?,
        val index: Int,
        val count: Int,
        val listing: RecipeListing? = null,
    )

    // Match the actual filtered order without retaining the whole item repository.
    // SkyBlocker reuses the same stacks until it reloads the repository.
    data class Search(
        val query: String,
        val size: Int,
        val order: Int,
    ) {
        companion object {
            fun capture(
                query: String,
                results: List<*>,
            ) = Search(query, results.size, results.hashCode())
        }
    }

    /** One detached navigation path. No screen, widgets or container are retained. */
    class Session {
        private var world = WeakReference<Any>(null)
        private var search: Search? = null
        private var path = emptyList<Page>()

        fun save(
            level: Any?,
            root: Search,
            history: RecipeHistory,
            current: Page,
        ) {
            world = WeakReference(level)
            search = root
            path = if (level == null) emptyList() else history.pages + current
        }

        fun restore(
            level: Any?,
            root: Search,
            history: RecipeHistory,
            favorites: Boolean,
        ): Page? {
            if (level == null || world.get() !== level || root != search) return null
            if (!favorites && path.any { it.listing == RecipeListing.Favorites }) return null
            val current = path.lastOrNull() ?: return null
            history.pages.clear()
            history.pages.addAll(path.dropLast(1))
            return current
        }
    }

    private val pages = ArrayDeque<Page>()

    fun remember(
        recipes: List<*>?,
        index: Int,
        count: Int,
    ) = remember(Page(recipes, index, count))

    fun remember(page: Page) {
        if (page.recipes == null && page.listing == null) clear()
        // Some ingredients have hundreds of usages. Always retain the search page.
        if (pages.size == 32) pages.removeAt(1)
        pages.addLast(page)
    }

    fun previous(): Page? = pages.removeLastOrNull()

    fun canGoBack(): Boolean = pages.isNotEmpty()

    fun clear() = pages.clear()
}

internal val lastRecipeSession = RecipeHistory.Session()
// COMPAT END (SkyBlocker)
