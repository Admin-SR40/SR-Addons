package com.sraddons.compatibility.skyblocker

import net.fabricmc.loader.api.FabricLoader
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin

// COMPAT HEAD (SkyBlocker)

/** Avoid resolving optional targets at all when SkyBlocker is absent. */
class SkyblockerMixinPlugin : IMixinConfigPlugin {
    override fun shouldApplyMixin(
        targetClassName: String,
        mixinClassName: String,
    ): Boolean = FabricLoader.getInstance().isModLoaded("skyblocker")
}
// COMPAT END (SkyBlocker)
