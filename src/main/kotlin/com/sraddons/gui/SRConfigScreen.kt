package com.sraddons.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.isxander.yacl3.api.YetAnotherConfigLib
import dev.isxander.yacl3.gui.OptionListWidget
import dev.isxander.yacl3.gui.YACLScreen
import dev.isxander.yacl3.gui.controllers.ListEntryWidget
import dev.isxander.yacl3.gui.controllers.string.StringControllerElement
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent

internal class SRConfigScreen(
    config: YetAnotherConfigLib,
    parent: Screen?,
) : YACLScreen(config, parent) {
    override fun mouseClicked(
        event: MouseButtonEvent,
        doubleClick: Boolean,
    ): Boolean {
        val handled = super.mouseClicked(event, doubleClick)
        if (!handled || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return handled

        // A second click on the same row clears its previous child after that child
        // handles the click. Restore the nested text target after vanilla focus routing.
        val list = focused as? OptionListWidget ?: return handled
        val row = list.focused as? OptionListWidget.OptionEntry ?: return handled
        if (!row.isViewable || !row.option.available() || row.focused !== row.widget) return handled
        val wrapper = row.widget as? ListEntryWidget ?: return handled
        val field = wrapper.getChildAt(event.x(), event.y()).orElse(null) as? StringControllerElement ?: return handled
        wrapper.setFocused(field)
        field.setFocused(true)
        return true
    }
}
