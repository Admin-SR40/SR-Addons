package com.sraddons.mixin

import com.sraddons.feature.cooldown.CooldownTracker
import net.minecraft.client.Minecraft
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(Minecraft::class)
abstract class CooldownClickMixin {
    @Inject(method = ["startAttack"], at = [At("HEAD")])
    private fun onAttack(ci: CallbackInfoReturnable<Boolean>) {
        CooldownTracker.onClick(left = true)
    }

    @Inject(method = ["startUseItem"], at = [At("HEAD")])
    private fun onUse(ci: CallbackInfo) {
        CooldownTracker.onClick(left = false)
    }
}
