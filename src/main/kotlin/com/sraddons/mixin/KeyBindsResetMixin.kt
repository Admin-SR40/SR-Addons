package com.sraddons.mixin

import com.llamalad7.mixinextras.injector.ModifyExpressionValue
import com.sraddons.feature.keyprofiles.KeyProfileClient
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At

@Mixin(KeyBindsScreen::class)
abstract class KeyBindsResetMixin {
    // Scope only the vanilla Reset All button. Individual bindings can still be edited or reset.
    @ModifyExpressionValue(
        method = ["lambda\$addFooter\$0"],
        at = [At(value = "FIELD", target = "Lnet/minecraft/client/Options;keyMappings:[Lnet/minecraft/client/KeyMapping;")],
    )
    private fun resetProfileOnly(keys: Array<KeyMapping>): Array<KeyMapping> = KeyProfileClient.resetCandidates(keys)
}
