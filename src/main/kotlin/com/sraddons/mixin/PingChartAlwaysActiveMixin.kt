package com.sraddons.mixin

import com.llamalad7.mixinextras.injector.ModifyExpressionValue
import com.sraddons.config.SRConfig
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientPacketListener
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At

@Mixin(ClientPacketListener::class)
abstract class PingChartAlwaysActiveMixin {
    // Use the vanilla monitor once per second when the network chart isn't already sampling.
    @ModifyExpressionValue(
        method = ["tick"],
        at = [At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;showNetworkCharts()Z")],
    )
    private fun samplePing(original: Boolean): Boolean {
        if (original) return true
        val mc = Minecraft.getInstance()
        if (mc.player?.tickCount?.rem(20) != 0 || mc.hasSingleplayerServer()) return false
        return SRConfig.settings.pingAlert.enabled ||
            (SRConfig.settings.partyCommands.enabled && SRConfig.isCommandEnabled("ping"))
    }
}
