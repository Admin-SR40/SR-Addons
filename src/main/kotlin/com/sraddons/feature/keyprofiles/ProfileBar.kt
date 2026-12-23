package com.sraddons.feature.keyprofiles

import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.options.controls.KeyBindsList
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.network.chat.Component

/** The vanilla list is resized after each init/resize. Keep its scrolling and key capture intact. */
internal object ProfileBar {
    private class BarButton(
        left: Int,
        top: Int,
        width: Int,
        label: Component,
        action: Button.OnPress,
    ) : Button.Plain(left, top, width, 20, label, action, DEFAULT_NARRATION)

    fun attach(
        screen: KeyBindsScreen,
        profiles: KeyProfiles,
    ) {
        val widgets = Screens.getWidgets(screen)
        val list = screen.children().filterIsInstance<KeyBindsList>().firstOrNull() ?: return
        widgets.filterIsInstance<BarButton>().forEach { widgets.remove(it) }
        val y = list.y
        list.updateSizeAndPosition(list.width, list.height - 24, list.x, y + 24)
        val x = screen.width / 2 - 154
        val current =
            BarButton(x + 30, y, 170, profileText("active", profiles.active)) {
                KeyProfileClient.open(screen, choosing = profiles.names.size > 1)
            }
        current.setTooltip(Tooltip.create(profileText("choose")))

        fun arrow(
            left: Int,
            step: Int,
            label: String,
            key: String,
        ) {
            val button =
                BarButton(left, y, 26, Component.literal(label)) {
                    if (KeyProfileClient.cycle(step)) {
                        current.message = profileText("active", profiles.active)
                        list.refreshEntries()
                    }
                }
            button.active = profiles.names.size > 1
            button.setTooltip(Tooltip.create(Component.translatable("key.sraddons.profiles.$key")))
            widgets.add(button)
        }
        arrow(x, -1, "◀", "previous")
        widgets.add(current)
        arrow(x + 204, 1, "▶", "next")
        widgets.add(BarButton(x + 234, y, 74, profileText("manage")) { KeyProfileClient.open(screen) })
        list.refreshEntries()
    }
}
