package com.sraddons.feature.keyprofiles

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

internal class ProfileScreen(
    private val parent: Screen?,
    private val profiles: KeyProfiles,
    private var choosing: Boolean,
) : Screen(profileText("title")) {
    private val left get() = width / 2 - 154
    private var globalMode = false
    private var draft = ""
    private var query = ""
    private var page = 0
    private val rows = mutableListOf<AbstractWidget>()
    private val keys = KeyProfileClient.bindings().sortedBy { Component.translatable(it.name).string }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private fun button(
        x: Int,
        y: Int,
        width: Int,
        text: Component,
        action: () -> Unit,
    ) = addRenderableWidget(Button.builder(text) { action() }.bounds(left + x, y, width, 20).build())

    private fun centered(
        text: Component,
        y: Int,
    ): StringWidget {
        val label = StringWidget(text, font)
        label.setMaxWidth(308)
        label.setPosition((width - label.width) / 2, y)
        return addRenderableWidget(label)
    }

    override fun init() {
        rows.clear()
        val heading = if (globalMode) profileText("globals") else profileText("active", profiles.active)
        centered(heading, 10)
        if (choosing) {
            button(0, height - 30, 151, profileText("manage")) {
                choosing = false
                rebuildWidgets()
            }
            button(157, height - 30, 151, CommonComponents.GUI_BACK) { onClose() }
            renderRows()
            return
        }
        val input = addRenderableWidget(EditBox(font, left, 27, if (globalMode) 308 else 144, 20, heading))
        input.setMaxLength(if (globalMode) 80 else KeyProfiles.MAX_NAME_LENGTH)
        if (globalMode) {
            input.setHint(profileText("search"))
            input.value = query
            input.setResponder {
                query = it
                page = 0
                renderRows()
            }
            centered(profileText("global_hint"), height - 48)
        } else {
            input.setHint(profileText("name"))
            input.value = draft
            val copy =
                button(148, 27, 83, profileText("copy")) {
                    if (KeyProfileClient.copy(draft)) changed()
                }
            copy.setTooltip(Tooltip.create(profileText("copy_hint")))
            val rename =
                button(235, 27, 73, profileText("rename")) {
                    if (KeyProfileClient.edit { it.rename(draft) }) changed()
                }

            fun validate(text: String) {
                draft = text
                copy.active = profiles.validName(text)
                val name = text.trim()
                rename.active = copy.active || (name != profiles.active && name.equals(profiles.active, ignoreCase = true))
            }
            input.setResponder(::validate)
            validate(draft)
            button(0, height - 55, 98, profileText("globals")) {
                globalMode = true
                page = 0
                rebuildWidgets()
            }.setTooltip(Tooltip.create(profileText("global_hint")))
            button(102, height - 55, 108, profileText("restore")) { confirm(false) }
            button(214, height - 55, 94, profileText("delete")) { confirm(true) }.active = profiles.names.size > 1
        }
        button(0, height - 30, 308, if (globalMode) CommonComponents.GUI_BACK else CommonComponents.GUI_DONE) {
            if (globalMode) {
                globalMode = false
                page = 0
                rebuildWidgets()
            } else {
                onClose()
            }
        }
        renderRows()
    }

    private fun changed() {
        draft = ""
        page = 0
        rebuildWidgets()
    }

    private fun renderRows() {
        rows.forEach(::removeWidget)
        rows.clear()
        val matches = if (globalMode) keys.filter { matches(it) } else emptyList()
        val profilesList = profiles.names
        val count = if (globalMode) matches.size else profilesList.size
        val start = if (choosing) 30 else 54
        val bottom = height - if (choosing) 56 else 81
        val capacity = ((bottom - start) / 23).coerceAtLeast(1)
        val last = (count - 1).coerceAtLeast(0) / capacity
        page = page.coerceIn(0, last)
        val first = page * capacity
        val globals = profiles.globals
        val live = if (globalMode) emptyMap() else keys.associate { it.name to it.saveString() }
        for (index in first until minOf(first + capacity, count)) {
            val top = start + (index - first) * 23
            if (globalMode) {
                val key = matches[index]
                val enabled = key.name in globals
                val name = Component.translatable(key.name)
                val label = profileText(if (enabled) "shared" else "separate", name, key.translatedKeyMessage)
                if (enabled) label.withColor(0x55FF55)
                val row =
                    button(0, top, 308, label) {
                        if (KeyProfileClient.global(key.name)) renderRows()
                    }
                row.setTooltip(Tooltip.create(Component.literal(key.name)))
                rows.add(row)
            } else {
                val name = profilesList[index]
                val active = name == profiles.active
                val label = if (active) profileText("selected", name).withColor(0x55FF55) else Component.literal(name)
                val row =
                    button(0, top, 308, label) {
                        if (!active && KeyProfileClient.switch(name)) onClose()
                    }
                if (!active) {
                    val changes = profiles.preview(name, live).filter { (key, value) -> live[key] != value }
                    val tooltip = profileText("changes", changes.size)
                    for ((key, value) in changes.entries.take(5)) {
                        tooltip
                            .append("\n")
                            .append(Component.translatable(key))
                            .append(" → ")
                            .append(InputConstants.getKey(value).displayName)
                    }
                    row.setTooltip(Tooltip.create(tooltip))
                }
                row.active = !active
                rows.add(row)
            }
        }
        if (last == 0) {
            if (count == 0) rows.add(centered(profileText("empty"), start + 5))
            return
        }
        rows.add(
            button(0, bottom, 54, Component.literal("◀")) {
                page--
                renderRows()
            }.apply { active = page > 0 },
        )
        rows.add(centered(Component.literal("${page + 1} / ${last + 1}"), bottom + 5))
        rows.add(
            button(254, bottom, 54, Component.literal("▶")) {
                page++
                renderRows()
            }.apply { active = page < last },
        )
    }

    private fun matches(key: KeyMapping): Boolean {
        val term = query.trim()
        return term.isEmpty() || key.name.contains(term, ignoreCase = true) ||
            Component.translatable(key.name).string.contains(term, ignoreCase = true) ||
            key.translatedKeyMessage.string.contains(term, ignoreCase = true)
    }

    private fun confirm(delete: Boolean) {
        val action = if (delete) "delete" else "restore"
        minecraft.gui.setScreen(
            ConfirmScreen(
                { confirmed ->
                    if (confirmed) {
                        if (delete) KeyProfileClient.delete() else KeyProfileClient.restore()
                        draft = ""
                    }
                    minecraft.gui.setScreen(this)
                    rebuildWidgets()
                },
                profileText(action),
                profileText("${action}_confirm", profiles.active),
            ),
        )
    }
}
