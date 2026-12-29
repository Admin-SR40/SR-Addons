package com.sraddons.mixin.skyblocker

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.compatibility.skyblocker.RECIPE_BOOK
import com.sraddons.compatibility.skyblocker.RecipeBookHook
import com.sraddons.compatibility.skyblocker.RecipeHistory
import com.sraddons.compatibility.skyblocker.RecipeItems
import com.sraddons.config.SRConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.objectweb.asm.Opcodes
import org.spongepowered.asm.mixin.Final
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

// COMPAT HEAD (SkyBlocker)
@Pseudo
@Mixin(targets = [RECIPE_BOOK + "SkyblockRecipeResults"], remap = false)
abstract class RecipeResultsMixin : RecipeBookHook {
    @Shadow private var recipeView = false

    @Shadow private var currentPage = 0

    @Shadow private var pageCount = 0

    @Shadow private lateinit var recipeResults: List<*>

    @Shadow @Final
    private lateinit var resultButtons: List<AbstractWidget>

    @Shadow @Final
    private lateinit var recipeSlotButtons: List<AbstractWidget>

    @Shadow
    private fun updateResultButtons() {}

    @Unique private val sraddonsHistory = RecipeHistory()

    @Unique private val sraddonsItems = RecipeItems()

    @Unique private var sraddonsBack: Button? = null

    // Only a successful item navigation replaces recipeResults. Page flips,
    // unsuccessful searches and the output's /viewrecipe never reach this write.
    @Inject(
        method = ["mouseClicked"],
        at = [
            At(
                value = "FIELD",
                target = "Lde/hysky/skyblocker/skyblock/itemlist/recipebook/SkyblockRecipeResults;recipeResults:Ljava/util/List;",
                opcode = Opcodes.PUTFIELD,
            ),
        ],
    )
    private fun rememberRecipe(ci: CallbackInfoReturnable<Boolean>) {
        if (SRConfig.settings.general.recipeBack) {
            sraddonsHistory.remember(if (recipeView) recipeResults else null, currentPage, pageCount)
        }
    }

    @Inject(method = ["closeRecipeView"], at = [At("HEAD")])
    private fun resetHistory(ci: CallbackInfo) = sraddonsHistory.clear()

    @Inject(method = ["extractRenderState"], at = [At("TAIL")])
    private fun drawBackButton(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
        ci: CallbackInfo,
    ) {
        if (!recipeView || !sraddonsHistory.canGoBack() || !SRConfig.settings.general.recipeBack) return
        val back =
            sraddonsBack ?: Button
                .builder(Component.literal("←")) {}
                .size(21, 17)
                .tooltip(Tooltip.create(CommonComponents.GUI_BACK))
                .build()
                .also { sraddonsBack = it }
        back.setPosition(x + 11, y + 137)
        back.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    @Inject(method = ["mouseClicked"], at = [At("HEAD")], cancellable = true)
    private fun handleRecipeClick(
        click: MouseButtonEvent,
        doubled: Boolean,
        ci: CallbackInfoReturnable<Boolean>,
    ) {
        val settings = SRConfig.settings.general
        if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT && settings.recipeSacks) {
            if (sraddonsItems.open(click, resultButtons, if (recipeView) recipeSlotButtons else null)) ci.returnValue = true
            return
        }
        if (!settings.recipeBack || !recipeView || !sraddonsHistory.canGoBack()) return
        if (sraddonsBack?.mouseClicked(click, doubled) != true) return
        val page = sraddonsHistory.previous() ?: return
        recipeView = page.recipes != null
        recipeResults = page.recipes ?: emptyList<Any>()
        currentPage = page.index
        pageCount = page.count
        updateResultButtons()
        ci.returnValue = true
    }

    @Inject(method = ["initialize"], at = [At("HEAD")])
    private fun resetDialog(ci: CallbackInfo) = sraddonsItems.dismiss()

    @Inject(method = ["extractTooltip"], at = [At("HEAD")], cancellable = true)
    private fun recipeTooltip(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        ci: CallbackInfo,
    ) {
        if (sraddonsItems.tooltip(graphics, x, y, resultButtons, if (recipeView) recipeSlotButtons else null)) ci.cancel()
    }

    // SkyBlocker's keyboard lookup normally searches only the fixed grid.
    // Include the free-positioned Forge and shop inputs shown by the book.
    @Inject(method = ["getHoveredItemStack"], at = [At("HEAD")], cancellable = true, require = 0)
    private fun hoveredRecipeItem(
        x: Double,
        y: Double,
        ci: CallbackInfoReturnable<ItemStack?>,
    ) {
        if (!recipeView || !SRConfig.settings.general.recipeHints) return
        val stack = sraddonsItems.hoveredStack(recipeSlotButtons, x, y) ?: return
        ci.returnValue = stack
    }
}
// COMPAT END (SkyBlocker)
