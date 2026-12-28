package com.sraddons.mixin

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.feature.quickswap.QuickSwapBar
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(AbstractContainerScreen::class)
abstract class QuickSwapMixin {
    @Shadow @JvmField
    protected var hoveredSlot: Slot? = null

    @Shadow @JvmField
    protected var isQuickCrafting = false

    @Shadow
    private fun getHoveredSlot(
        mouseX: Double,
        mouseY: Double,
    ): Slot? = null

    @Shadow
    protected abstract fun slotClicked(
        slot: Slot,
        index: Int,
        button: Int,
        input: ContainerInput,
    )

    @Unique
    private var sraddonsSwapBar: QuickSwapBar? = null

    @Inject(method = ["init"], at = [At("TAIL")])
    private fun attachQuickSwap(ci: CallbackInfo) {
        val screen: Any = this
        if (screen is InventoryScreen) sraddonsSwapBar = QuickSwapBar(screen)
    }

    // Vanilla has resolved the hover and translated to menu coordinates, before drawing the items.
    @Inject(method = ["extractSlotHighlightBack"], at = [At("TAIL")])
    private fun previewQuickSwap(
        graphics: GuiGraphicsExtractor,
        ci: CallbackInfo,
    ) {
        if (!isQuickCrafting) sraddonsSwapBar?.preview(graphics, hoveredSlot ?: return)
    }

    @Inject(method = ["getTooltipFromContainerItem"], at = [At("RETURN")], cancellable = true)
    private fun showQuickSwapConflict(
        stack: ItemStack,
        ci: CallbackInfoReturnable<List<Component>>,
    ) {
        val bar = sraddonsSwapBar ?: return
        val slot = hoveredSlot ?: return
        if (isQuickCrafting || slot.item !== stack) return
        val hint = bar.conflictHint(slot) ?: return
        ci.returnValue = ci.returnValue + hint
    }

    // Recipe search runs first in AbstractRecipeBookScreen. Handle an eligible swap
    // before a previously clicked recipe button can consume Space and reopen the book.
    @Inject(method = ["keyPressed"], at = [At("HEAD")], cancellable = true)
    private fun onQuickSwap(
        event: KeyEvent,
        ci: CallbackInfoReturnable<Boolean>,
    ) {
        if (event.key != InputConstants.KEY_SPACE || isQuickCrafting) return
        val bar = sraddonsSwapBar ?: return
        val slot = hoveredSlot ?: return
        // A recent mouse movement or a narrow recipe book can invalidate the last rendered hover.
        val mc = Minecraft.getInstance()
        if (slot !== getHoveredSlot(mc.mouseHandler.getScaledXPos(mc.window), mc.mouseHandler.getScaledYPos(mc.window))) return
        val hotbar = bar.target(event, slot) ?: return
        // Same call as vanilla's 1–9 branch. Other mods can still cancel the slot click.
        slotClicked(slot, slot.index, hotbar, ContainerInput.SWAP)
        ci.returnValue = true
    }
}
