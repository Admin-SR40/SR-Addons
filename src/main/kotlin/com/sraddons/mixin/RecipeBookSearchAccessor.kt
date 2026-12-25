package com.sraddons.mixin

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.gen.Accessor

@Mixin(RecipeBookComponent::class)
interface RecipeBookSearchAccessor {
    @Accessor("searchBox")
    fun getSraddonsSearchBox(): EditBox?
}
