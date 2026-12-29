package com.sraddons.compatibility.skyblocker

import com.sraddons.config.SRConfig
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.event.Event
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.item.ItemStack

// COMPAT HEAD (SkyBlocker)

/** One overlay per SkyBlocker book. Replacing the host screen would close a server crafting menu. */
internal class RecipeSacks {
    private var dialog: SackDialog? = null
    private var boundClicks: Event<ScreenMouseEvents.AllowMouseClick>? = null

    fun isOpen(): Boolean = dialog != null

    fun dismiss() {
        dialog = null
    }

    fun open(
        stack: ItemStack,
        request: SackRequest,
    ): Boolean {
        val client = Minecraft.getInstance()
        val screen = client.gui.screen() as? AbstractContainerScreen<*> ?: return false
        if (client.player?.containerMenu !== screen.menu || !screen.menu.carried.isEmpty) return false

        bind(screen)
        dialog =
            SackDialog(screen.width, screen.height, stack, request) { command ->
                dialog = null
                if (command != null && SRConfig.settings.general.recipeSacks && client.gui.screen() === screen &&
                    client.player?.containerMenu === screen.menu && screen.menu.carried.isEmpty
                ) {
                    client.connection?.sendCommand(command)
                }
            }
        return true
    }

    private fun bind(screen: AbstractContainerScreen<*>) {
        // Fabric recreates its event instances when the host is initialized or resized.
        val clicks = ScreenMouseEvents.allowMouseClick(screen)
        if (clicks === boundClicks) return
        boundClicks = clicks
        var swallowRelease: Int? = null
        clicks.register { _, event ->
            val current = dialog ?: return@register true
            swallowRelease = event.button()
            current.click(event)
            false
        }
        ScreenMouseEvents.allowMouseRelease(screen).register { _, event ->
            val consumed = swallowRelease == event.button()
            if (consumed) swallowRelease = null
            !consumed && dialog == null
        }
        ScreenMouseEvents.allowMouseDrag(screen).register { _, event, dx, dy ->
            val current = dialog ?: return@register true
            current.drag(event, dx, dy)
            false
        }
        ScreenMouseEvents.allowMouseScroll(screen).register { _, _, _, _, _ -> dialog == null }
        ScreenKeyboardEvents.allowKeyPress(screen).register { _, event ->
            val current = dialog ?: return@register true
            current.key(event)
            false
        }
        ScreenKeyboardEvents.allowCharType(screen).register { _, event ->
            val current = dialog ?: return@register true
            current.type(event)
            false
        }
        ScreenEvents.afterExtract(screen).register { _, graphics, x, y, delta -> dialog?.render(graphics, x, y, delta) }
        ScreenEvents.remove(screen).register { dialog = null }
    }
}
// COMPAT END (SkyBlocker)
