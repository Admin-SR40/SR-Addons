package com.sraddons.mixin.skyblocker

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.gen.Accessor

// COMPAT HEAD (SkyBlocker)
@Mixin(RecipeBookComponent::class)
interface RecipeBookInputAccessor {
    @Accessor("searchBox")
    fun sraddonsSearchBox(): EditBox?
}
// COMPAT END (SkyBlocker)
