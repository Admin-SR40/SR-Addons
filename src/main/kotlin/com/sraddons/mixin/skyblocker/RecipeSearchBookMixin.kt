package com.sraddons.mixin.skyblocker

import com.sraddons.compatibility.skyblocker.RECIPE_BOOK
import com.sraddons.compatibility.skyblocker.RecipeBookHook
import com.sraddons.compatibility.skyblocker.RecipeQuickSearch
import com.sraddons.compatibility.skyblocker.RecipeSearchBook
import it.unimi.dsi.fastutil.Pair
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.Shadow

// COMPAT HEAD (SkyBlocker)
@Pseudo
@Mixin(targets = [RECIPE_BOOK + "SkyblockRecipeBookComponent"], remap = false)
internal abstract class RecipeSearchBookMixin : RecipeSearchBook {
    @Shadow private var currentTab: Pair<*, *>? = null

    @Shadow
    protected abstract fun initVisuals()

    override fun sraddonsCraftingResults(): RecipeBookHook? {
        RecipeQuickSearch.resultsOf(currentTab?.left())?.let { return it }
        // The calendar may be selected. Let SkyBlocker select and lay out its
        // default crafting tab without replacing the book or its search box.
        currentTab = null
        initVisuals()
        return RecipeQuickSearch.resultsOf(currentTab?.left())
    }
}
// COMPAT END (SkyBlocker)
