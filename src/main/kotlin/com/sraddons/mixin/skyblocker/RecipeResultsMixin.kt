package com.sraddons.mixin.skyblocker

import com.llamalad7.mixinextras.injector.ModifyExpressionValue
import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.compatibility.skyblocker.RECIPE_BOOK
import com.sraddons.compatibility.skyblocker.RecipeBookHook
import com.sraddons.compatibility.skyblocker.RecipeButtons
import com.sraddons.compatibility.skyblocker.RecipeHistory
import com.sraddons.compatibility.skyblocker.RecipeItems
import com.sraddons.compatibility.skyblocker.RecipeListing
import com.sraddons.compatibility.skyblocker.SkyblockerSupport
import com.sraddons.compatibility.skyblocker.lastRecipeSession
import com.sraddons.config.SRConfig
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.input.MouseButtonEvent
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
    @Shadow private var lastSearchQuery: String? = null

    @Shadow private var recipeView = false

    @Shadow private var currentPage = 0

    @Shadow private var pageCount = 0

    @Shadow private lateinit var recipeResults: List<*>

    @Shadow @Final
    private lateinit var searchResults: List<ItemStack>

    @Shadow @Final
    private lateinit var resultButtons: List<AbstractWidget>

    @Shadow @Final
    private lateinit var recipeSlotButtons: List<AbstractWidget>

    @Shadow
    private fun updateResultButtons() {}

    @Unique private val sraddonsHistory = RecipeHistory()

    @Unique private val sraddonsItems = RecipeItems()

    @Unique private val sraddonsButtons = RecipeButtons()

    @Unique private var sraddonsListing: RecipeListing? = null

    @Unique private var sraddonsResults: List<ItemStack>? = null

    @Unique private var sraddonsSearch: RecipeHistory.Search? = null

    @Unique private var sraddonsDirty = true

    @Unique
    private fun sraddonsPage() = RecipeHistory.Page(if (recipeView) recipeResults else null, currentPage, pageCount, sraddonsListing)

    @Unique
    private fun sraddonsShow(page: RecipeHistory.Page) {
        sraddonsListing = page.listing
        val settings = SRConfig.settings.general
        sraddonsResults =
            when (val listing = page.listing) {
                RecipeListing.Favorites -> settings.favoriteItems.mapNotNull(SkyblockerSupport::item)
                is RecipeListing.Single -> listOf(listing.stack)
                null -> null
            }
        recipeView = page.recipes != null
        recipeResults = page.recipes ?: emptyList<Any>()
        pageCount = sraddonsResults?.let { (it.size - 1) / resultButtons.size + 1 } ?: page.count.coerceAtLeast(1)
        currentPage = page.index.coerceIn(0, pageCount - 1)
        updateResultButtons()
    }

    override fun sraddonsOpen(
        recipes: List<*>,
        stack: ItemStack,
    ) {
        sraddonsHistory.remember(sraddonsPage())
        if (recipes.isNotEmpty()) {
            sraddonsShow(RecipeHistory.Page(recipes, 0, recipes.size))
        } else {
            val item = SkyblockerSupport.neuId(stack)?.let(SkyblockerSupport::item) ?: stack.copyWithCount(1)
            sraddonsShow(RecipeHistory.Page(null, 0, 1, RecipeListing.Single(item)))
        }
    }

    // Keep SkyBlocker's search, filter and full result list intact behind temporary pages.
    @ModifyExpressionValue(
        method = ["updateResultButtons"],
        at = [
            At(
                value = "FIELD",
                target = "Lde/hysky/skyblocker/skyblock/itemlist/recipebook/SkyblockRecipeResults;searchResults:Ljava/util/List;",
            ),
        ],
    )
    private fun sraddonsDisplayResults(original: List<ItemStack>): List<ItemStack> = sraddonsResults ?: original

    @Inject(method = ["updateResultButtons"], at = [At("HEAD")])
    private fun resetBatch(ci: CallbackInfo) {
        sraddonsItems.resetBatch()
        sraddonsDirty = true
    }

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
        sraddonsHistory.remember(sraddonsPage())
        sraddonsListing = null
        sraddonsResults = null
    }

    @Inject(method = ["closeRecipeView"], at = [At("HEAD")])
    private fun resetHistory(ci: CallbackInfo) {
        sraddonsListing = null
        sraddonsResults = null
        sraddonsHistory.clear()
    }

    @Inject(method = ["extractRenderState"], at = [At("TAIL")])
    private fun drawRecipeButtons(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
        ci: CallbackInfo,
    ) {
        if (sraddonsDirty) {
            sraddonsDirty = false
            sraddonsButtons.refresh(sraddonsHistory.canGoBack(), sraddonsListing == RecipeListing.Favorites, sraddonsOutput())
            sraddonsSearch?.let { search ->
                val world = if (SRConfig.settings.general.recipeResume) Minecraft.getInstance().level else null
                lastRecipeSession.save(world, search, sraddonsHistory, sraddonsPage())
            }
        }
        sraddonsButtons.render(graphics, x, y, mouseX, mouseY, delta)
    }

    @Unique
    private fun sraddonsOutput(): ItemStack? {
        if (!recipeView) return null
        return (resultButtons.getOrNull(14) as? RecipeButtonAccessor)?.sraddonsDisplayStack()
    }

    @Unique
    private fun sraddonsToggleFavorite(id: String) {
        SRConfig.update {
            val ids = it.general.favoriteItems
            it.general.favoriteItems = if (id in ids) ids - id else ids + id
        }
        SRConfig.save()
        if (sraddonsListing == RecipeListing.Favorites) sraddonsShow(sraddonsPage())
        sraddonsDirty = true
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
        if (settings.recipeFavorites && click.button() == InputConstants.MOUSE_BUTTON_MIDDLE) {
            val buttons = if (recipeView) recipeSlotButtons.filterNot { it === resultButtons.getOrNull(8) } else resultButtons
            val stack = sraddonsItems.hoveredStack(buttons, click.x, click.y) ?: return
            sraddonsToggleFavorite(SkyblockerSupport.neuId(stack) ?: return)
        } else if (settings.recipeFavorites && sraddonsButtons.wantsStar(click, doubled)) {
            if (recipeView) {
                sraddonsToggleFavorite(sraddonsOutput()?.let(SkyblockerSupport::neuId) ?: return)
            } else if (sraddonsListing == RecipeListing.Favorites) {
                sraddonsShow(sraddonsHistory.previous() ?: return)
            } else if (settings.favoriteItems.isNotEmpty()) {
                sraddonsHistory.remember(sraddonsPage())
                sraddonsShow(RecipeHistory.Page(null, 0, 1, RecipeListing.Favorites))
            }
        } else if (settings.recipeBack && sraddonsButtons.wantsBack(click, doubled)) {
            sraddonsShow(sraddonsHistory.previous() ?: return)
        } else {
            return
        }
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

    // Read the completed search from the book. Keeping this callback argument-free
    // avoids depending on SkyBlocker's FilterOption type in the injection descriptor.
    @Inject(method = ["updateSearchResults"], at = [At("TAIL")])
    private fun restoreRecipe(ci: CallbackInfo) {
        val query = lastSearchQuery ?: return
        val first = sraddonsSearch == null
        val search = RecipeHistory.Search.capture(query, searchResults)
        sraddonsSearch = search
        val settings = SRConfig.settings.general
        if (!first || !settings.recipeResume) return
        val page = lastRecipeSession.restore(Minecraft.getInstance().level, search, sraddonsHistory, settings.recipeFavorites) ?: return
        sraddonsShow(page)
    }
}
// COMPAT END (SkyBlocker)
