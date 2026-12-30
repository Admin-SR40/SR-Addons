package com.sraddons.mixin

import com.llamalad7.mixinextras.injector.ModifyExpressionValue
import com.sraddons.feature.quickswap.SwapTooltip
import com.sraddons.feature.quickswap.SwapTooltipHost
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At

private const val ITEM_TOOLTIP =
    "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;" +
        "IILnet/minecraft/resources/Identifier;Z)V"
private const val POSITIONER_PACKAGE = "Lnet/minecraft/client/gui/screens/inventory/tooltip/"

@Mixin(GuiGraphicsExtractor::class)
internal abstract class SwapTooltipMixin : SwapTooltipHost {
    // The extractor belongs to this frame, including its deferred tooltip.
    @Unique private var sraddonsSwapSlots: MutableList<ScreenRectangle>? = null

    override fun sraddonsAvoidSlot(bounds: ScreenRectangle) {
        val slots = sraddonsSwapSlots ?: ArrayList<ScreenRectangle>(2).also { sraddonsSwapSlots = it }
        slots.add(bounds)
    }

    @ModifyExpressionValue(
        method = [ITEM_TOOLTIP],
        at = [
            At(
                value = "FIELD",
                target = POSITIONER_PACKAGE + "DefaultTooltipPositioner;INSTANCE:" + POSITIONER_PACKAGE + "ClientTooltipPositioner;",
            ),
        ],
    )
    private fun positionSwapTooltip(original: ClientTooltipPositioner): ClientTooltipPositioner =
        sraddonsSwapSlots?.let { SwapTooltip(original, it) } ?: original
}
