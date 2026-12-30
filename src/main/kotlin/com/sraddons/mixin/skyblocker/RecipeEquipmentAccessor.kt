package com.sraddons.mixin.skyblocker

import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.gen.Accessor

// COMPAT HEAD (SkyBlocker)
@Pseudo
@Mixin(targets = ["de.hysky.skyblocker.skyblock.item.SkyblockInventoryScreen"], remap = false)
interface RecipeEquipmentAccessor {
    @Accessor("equipmentSlots")
    fun sraddonsEquipmentSlots(): Array<Slot>

    @Accessor("hoveredItem")
    fun sraddonsHoveredEquipment(): ItemStack?
}
// COMPAT END (SkyBlocker)
