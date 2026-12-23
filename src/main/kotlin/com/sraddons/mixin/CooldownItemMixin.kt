package com.sraddons.mixin

import com.sraddons.feature.cooldown.CooldownTracker
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(AbstractContainerScreen::class)
abstract class CooldownItemMixin {
    @Inject(method = ["extractSlot"], at = [At("TAIL")])
    private fun afterSlot(
        graphics: GuiGraphicsExtractor,
        slot: Slot,
        mouseX: Int,
        mouseY: Int,
        ci: CallbackInfo,
    ) {
        CooldownTracker.drawSlot(graphics, slot)
    }
}
