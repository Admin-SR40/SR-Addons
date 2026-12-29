package com.sraddons.compatibility.modmenu

import com.sraddons.gui.SRConfigGui
import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment

// COMPAT HEAD (Mod Menu)
@Environment(EnvType.CLIENT)
class ModMenuIntegration : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> = ConfigScreenFactory { parent -> SRConfigGui.createScreen(parent) }
}
// COMPAT END (Mod Menu)
