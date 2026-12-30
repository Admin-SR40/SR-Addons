package com.sraddons.mixin.skyblocker

import com.sraddons.compatibility.skyblocker.RecipeSearchBook
import com.sraddons.compatibility.skyblocker.RecipeSearchScreen
import com.sraddons.compatibility.skyblocker.SkyblockerSupport
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.InventoryMenu
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow

// COMPAT HEAD (SkyBlocker)
@Mixin(InventoryScreen::class)
internal abstract class RecipeSearchScreenMixin(
    menu: InventoryMenu,
    book: RecipeBookComponent<*>,
    inventory: Inventory,
    title: Component,
) : AbstractRecipeBookScreen<InventoryMenu>(menu, book, inventory, title),
    RecipeSearchScreen {
    @Shadow private var buttonClicked = false

    override fun sraddonsSearch(
        book: RecipeBookComponent<*>,
        input: InputWithModifiers,
    ): Boolean {
        val player = minecraft.player ?: return false
        if (isQuickCrafting || !menu.carried.isEmpty || player.containerMenu !== menu || player.isSpectator) return false
        if (minecraft.gui.screen() !== this || minecraft.gui.overlay() != null) return false
        val click = input as? MouseButtonEvent
        val x = click?.x ?: minecraft.mouseHandler.getScaledXPos(minecraft.window)
        val y = click?.y ?: minecraft.mouseHandler.getScaledYPos(minecraft.window)
        // SkyBlocker draws four additional equipment slots outside the vanilla menu.
        val slot =
            hoveredSlot ?: (this as? RecipeEquipmentAccessor)?.let { equipment ->
                val item = equipment.sraddonsHoveredEquipment() ?: return false
                equipment.sraddonsEquipmentSlots().firstOrNull { it.item === item }
            } ?: return false
        if (!slot.isActive || !slot.hasItem() || !isHovering(slot.x, slot.y, 16, 16, x, y)) return false

        val stack = slot.item
        val recipes = SkyblockerSupport.recipes(stack) ?: return false
        if (!book.isVisible) {
            // The vanilla action also repositions the inventory and notifies SkyBlocker.
            val pos = recipeBookButtonPosition
            val button =
                children().filterIsInstance<ImageButton>().singleOrNull {
                    it.visible && it.active && it.x == pos.x() && it.y == pos.y()
                } ?: return false
            button.onPress(input)
            // Our shortcut consumes its own release. Don't swallow the next vanilla one.
            buttonClicked = false
            hoveredSlot = null
            if (!book.isVisible) return false
            (book as? RecipeBookInputAccessor)?.sraddonsSearchBox()?.isFocused = false
        }
        val results = (book as RecipeSearchBook).sraddonsCraftingResults() ?: return false
        results.sraddonsOpen(recipes, stack)
        return true
    }
}
// COMPAT END (SkyBlocker)
