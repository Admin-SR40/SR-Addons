package com.sraddons.mixin.skyblocker

import com.sraddons.compatibility.skyblocker.RECIPE_BOOK
import net.minecraft.world.item.ItemStack
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.gen.Accessor

// COMPAT HEAD (SkyBlocker)
@Pseudo
@Mixin(targets = [RECIPE_BOOK + "SkyblockRecipeResultButton"], remap = false)
interface RecipeButtonAccessor {
    @Accessor("itemStack")
    fun sraddonsDisplayStack(): ItemStack
}
// COMPAT END (SkyBlocker)
