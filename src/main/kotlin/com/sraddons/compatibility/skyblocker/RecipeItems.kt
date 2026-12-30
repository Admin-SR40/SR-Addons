package com.sraddons.compatibility.skyblocker

import com.sraddons.config.SRConfig
import com.sraddons.mixin.skyblocker.RecipeButtonAccessor
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData

// COMPAT HEAD (SkyBlocker)
internal class RecipeItems {
    private val sacks = RecipeSacks()
    private var batch: RecipeBatch? = null
    private var lastData: CustomData? = null
    private var lastId = ""
    private var bookmarkStack: ItemStack? = null
    private var bookmarkId: String? = null
    private val priceLookup by lazy { SkyblockerSupport.priceLookupEnabled() }

    fun dismiss() = sacks.dismiss()

    fun resetBatch() {
        batch = null
    }

    fun hoveredStack(
        buttons: List<AbstractWidget>,
        x: Double,
        y: Double,
    ): ItemStack? = buttons.firstOrNull { it.visible && it.active && it.isMouseOver(x, y) }?.stack()

    fun open(
        click: MouseButtonEvent,
        results: List<AbstractWidget>,
        slots: List<AbstractWidget>?,
    ): Boolean {
        // In detail view #14 is the output (/viewrecipe) and #8 can be an NPC.
        // These same indices are ordinary search results in list view.
        val inputs = slots?.filter { it !== results.getOrNull(14) && it !== results.getOrNull(8) }
        val stack = hoveredStack(inputs ?: results, click.x, click.y) ?: return false
        val ingredients = inputs?.mapNotNull { button -> button.stack()?.let { it.itemId() to it.count } }
        val request = SackRequest.create(stack.itemId(), SkyblockerSupport.sackIds(), ingredients) ?: return false
        val output = if (slots != null && SRConfig.settings.general.recipePlanning) results.getOrNull(14)?.stack() else null
        val plan = output?.let { batch ?: RecipeBatch(it.count).also { next -> batch = next } }
        return sacks.open(stack, request, plan)
    }

    fun tooltip(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        results: List<AbstractWidget>,
        slots: List<AbstractWidget>?,
    ): Boolean {
        if (sacks.isOpen()) return true
        val settings = SRConfig.settings.general
        if (!settings.recipeHints) return false
        val hovered = (slots ?: results).lastOrNull { it.visible && it.isHoveredOrFocused } ?: return false
        val stack = hovered.stack() ?: return false
        val id = stack.itemId()
        if (id.isEmpty() || (slots != null && hovered === results.getOrNull(8))) return false

        // Ask vanilla and the installed tooltip mods for the complete original lines.
        // Append to a copy, retaining the stack's image and custom background.
        val client = Minecraft.getInstance()
        val lines = Screen.getTooltipFromItem(client, stack).toMutableList()
        lines.add(Component.empty())
        lines.add(Component.translatable("sraddons.recipe.source", Component.literal("SR-Addons").withColor(0x55FFFF)).withColor(0xAAAAAA))
        lines.add(hint("recipes", Component.translatable("sraddons.recipe.left"), 0xFFFF55))
        if (slots != null && hovered === results.getOrNull(14)) {
            lines.add(hint("view", Component.translatable("sraddons.recipe.right"), 0x55FF55))
        } else if (settings.recipeSacks && SackRequest.create(id, SkyblockerSupport.sackIds()) != null) {
            lines.add(hint("sacks", Component.translatable("sraddons.recipe.right"), 0x55FF55))
        }
        val key = KeyMapping.get("key.skyblocker.itemPriceLookup")
        if (key != null && !key.isUnbound && priceLookup) {
            lines.add(hint("price", key.translatedKeyMessage, 0x55FFFF))
        }
        if (settings.recipeFavorites) {
            if (bookmarkStack !== stack) {
                bookmarkStack = stack
                bookmarkId = SkyblockerSupport.neuId(stack)
            }
            bookmarkId?.let {
                val action = if (it in settings.favoriteItems) "unbookmark" else "bookmark"
                lines.add(hint(action, Component.translatable("sraddons.recipe.middle"), 0xFFAA00))
            }
        }
        graphics.setTooltipForNextFrame(client.font, lines, stack.tooltipImage, x, y, stack.get(DataComponents.TOOLTIP_STYLE), true)
        return true
    }

    private fun hint(
        action: String,
        key: Component,
        color: Int,
    ): Component = Component.translatable("sraddons.recipe.$action", key.copy().withColor(color)).withColor(0xAAAAAA)

    private fun AbstractWidget.stack(): ItemStack? = (this as? RecipeButtonAccessor)?.sraddonsDisplayStack()?.takeUnless { it.isEmpty }

    private fun ItemStack.itemId(): String {
        val data = get(DataComponents.CUSTOM_DATA) ?: return ""
        if (lastData !== data) {
            lastData = data
            lastId = data.copyTag().getStringOr("id", "")
        }
        return lastId
    }
}
// COMPAT END (SkyBlocker)
