package com.sraddons.mixin.skyblocker

import com.sraddons.compatibility.skyblocker.RecipeSacks
import com.sraddons.compatibility.skyblocker.SackDialogHost
import net.minecraft.client.gui.screens.Screen
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.ModifyVariable

// COMPAT HEAD (SkyBlocker)
private const val SCREEN_RENDER = "extractRenderStateWithTooltipAndSubtitles"
private const val OFFSCREEN = -999

@Mixin(Screen::class)
internal abstract class SackDialogScreenMixin : SackDialogHost {
    @Unique
    override var sraddonsSacks: RecipeSacks? = null

    // Mask the cursor for the host's slots, widgets and SkyBlocker equipment.
    // Fabric calls afterExtract outside this method, so the dialog gets the real cursor.
    @ModifyVariable(method = [SCREEN_RENDER], at = [At("HEAD")], argsOnly = true, ordinal = 0)
    private fun maskSackMouseX(x: Int): Int = if (sraddonsSacks?.isOpen() == true) OFFSCREEN else x

    @ModifyVariable(method = [SCREEN_RENDER], at = [At("HEAD")], argsOnly = true, ordinal = 1)
    private fun maskSackMouseY(y: Int): Int = if (sraddonsSacks?.isOpen() == true) OFFSCREEN else y
}
// COMPAT END (SkyBlocker)
