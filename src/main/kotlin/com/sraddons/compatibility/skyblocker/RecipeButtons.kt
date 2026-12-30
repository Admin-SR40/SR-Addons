package com.sraddons.compatibility.skyblocker

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.config.SRConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

// COMPAT HEAD (SkyBlocker)
internal class RecipeButtons {
    private val back = button("←").also { it.setTooltip(Tooltip.create(CommonComponents.GUI_BACK)) }
    private val star = button("☆")
    private var book = ScreenRectangle.empty()

    private fun button(label: String) = Button.builder(Component.literal(label)) {}.size(21, 17).build()

    fun refresh(
        canGoBack: Boolean,
        favorites: Boolean,
        output: ItemStack?,
    ) {
        val settings = SRConfig.settings.general
        back.visible = canGoBack && settings.recipeBack
        val outputId = if (settings.recipeFavorites && output != null) SkyblockerSupport.neuId(output) else null
        star.visible = settings.recipeFavorites && SkyblockerSupport.canBrowse() && (output == null || outputId != null)
        if (!star.visible) return
        val saved = outputId in settings.favoriteItems
        star.message = Component.literal(if (favorites || saved) "★" else "☆").withColor(0xFFCC55)
        val hint =
            when {
                favorites -> CommonComponents.GUI_BACK
                saved -> Component.translatable("sraddons.recipe.favorite_remove")
                outputId != null -> Component.translatable("sraddons.recipe.favorite_add")
                settings.favoriteItems.isEmpty() -> Component.translatable("sraddons.recipe.favorites_empty")
                else -> Component.translatable("sraddons.recipe.favorites")
            }
        star.setTooltip(Tooltip.create(hint))
    }

    fun render(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
    ) {
        if (book.left() != x || book.top() != y || book.width == 0) {
            book = ScreenRectangle(x, y, 147, 166)
            back.setPosition(x + 11, y + 137)
            star.setPosition(x + 113, y + 137)
        }
        back.extractRenderState(graphics, mouseX, mouseY, delta)
        star.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    fun wantsBack(
        event: MouseButtonEvent,
        doubled: Boolean,
    ): Boolean {
        if (!back.visible) return false
        if (event.button() == InputConstants.MOUSE_BUTTON_4) return book.containsPoint(event.x.toInt(), event.y.toInt())
        return back.mouseClicked(event, doubled)
    }

    fun wantsStar(
        event: MouseButtonEvent,
        doubled: Boolean,
    ): Boolean = star.visible && star.mouseClicked(event, doubled)
}
// COMPAT END (SkyBlocker)
