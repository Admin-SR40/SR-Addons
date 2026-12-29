package com.sraddons.feature.quickswap

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/** An inventory preview only. Editing a group never clicks a container slot. */
internal class SwapEditor(
    private val parent: InventoryScreen,
) : Screen(swapText("title")) {
    private companion object {
        const val MEMBERS_PER_PAGE = 4
    }

    private val data = QuickSwap.data
    private val groups get() = data.current.groups
    private val left get() = (width - 308) / 2
    private val top get() = (height - 228) / 2
    private var draft = ""
    private var group = 0
    private var page = 0

    override fun onClose() {
        minecraft.gui.setScreen(parent.takeIf { minecraft.player?.inventoryMenu === it.menu })
    }

    private fun button(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
        h: Int = 20,
        action: () -> Unit,
    ) = addRenderableWidget(Button.builder(text) { action() }.bounds(left + x, top + y, w, h).build())

    private fun label(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
    ) = addRenderableWidget(StringWidget(left + x, top + y, w, 12, text, font))

    private fun changed() {
        QuickSwap.save()
        rebuildWidgets()
    }

    private fun switchProfile(step: Int) {
        data.cycle(step)
        group = 0
        page = 0
        draft = ""
        changed()
    }

    override fun init() {
        label(0, 0, 308, title)
        val prev = Component.literal("◀")
        val next = Component.literal("▶")
        val multiple = data.profiles.size > 1
        button(0, 16, 20, prev) { switchProfile(-1) }.active = multiple
        label(22, 20, 160, swapText("profile", data.current.name))
        button(184, 16, 20, next) { switchProfile(1) }.active = multiple
        button(208, 16, 100, swapText("delete")) { confirm(profile = true) }.active = multiple

        val input = addRenderableWidget(EditBox(font, left + 1, top + 41, 141, 18, swapText("name")))
        input.setHint(swapText("name"))
        input.setMaxLength(SwapProfiles.MAX_NAME_LENGTH)
        input.value = draft
        val create =
            button(146, 40, 48, swapText("create")) {
                if (data.create(draft)) switchProfile(0)
            }
        val copy =
            button(198, 40, 48, swapText("copy")) {
                if (data.create(draft, copyCurrent = true)) switchProfile(0)
            }
        copy.setTooltip(Tooltip.create(swapText("copy_hint")))
        val rename =
            button(250, 40, 58, swapText("rename")) {
                if (data.rename(draft)) {
                    draft = ""
                    changed()
                }
            }

        fun validate(text: String) {
            draft = text
            val name = text.trim()
            val existing = data.profiles.firstOrNull { it.name.equals(name, ignoreCase = true) }
            create.active = name.isNotEmpty() && existing == null
            copy.active = create.active
            rename.active = create.active || (existing === data.current && name != data.current.name)
        }
        input.setResponder(::validate)
        validate(draft)

        button(0, 66, 20, prev) { selectGroup(group - 1) }.active = groups.size > 1
        val groupName = data.current.groupNames[group]
        val groupLabel = groupName?.let { Component.literal("#${group + 1} $it") } ?: swapText("group", group + 1, groups.size)
        button(22, 66, 98, groupLabel, action = ::findGroup).setTooltip(Tooltip.create(swapText("find_hint")))
        button(122, 66, 20, next) { selectGroup(group + 1) }.active = groups.size > 1
        button(146, 66, 78, swapText("add_group")) {
            groups.add(linkedSetOf())
            QuickSwap.save()
            selectGroup(groups.lastIndex)
        }
        button(228, 66, 80, swapText("del_group")) { confirm(profile = false) }.active = groups.size > 1

        label(0, 93, 162, swapText("inventory"))
        inventoryPreview()
        val items = groups[group]
        val pages = ((items.size + MEMBERS_PER_PAGE - 1) / MEMBERS_PER_PAGE).coerceAtLeast(1)
        page = page.coerceAtMost(pages - 1)
        label(172, 93, 92, swapText("members", items.size))
        button(268, 91, 19, prev, 16) {
            page--
            rebuildWidgets()
        }.active = page > 0
        button(289, 91, 19, next, 16) {
            page++
            rebuildWidgets()
        }.active = page < pages - 1
        if (items.isEmpty()) label(172, 144, 136, swapText("empty"))
        items.drop(page * MEMBERS_PER_PAGE).take(MEMBERS_PER_PAGE).forEachIndexed { row, id ->
            val name = swapItemName(id)
            button(172, 110 + row * 20, 136, Component.literal(name), 18) { toggle(id) }
                .setTooltip(Tooltip.create(Component.literal(id).append("\n").append(swapText("remove"))))
        }
        label(0, 192, 308, swapText("hint"))
        button(0, 208, 152, swapText("find"), action = ::findGroup).setTooltip(Tooltip.create(swapText("find_hint")))
        button(156, 208, 152, CommonComponents.GUI_DONE) { onClose() }
    }

    private fun findGroup() {
        minecraft.gui.setScreen(
            SwapGroupScreen(this, data.current, group) { hit ->
                group = hit.index
                page = hit.itemIndex / MEMBERS_PER_PAGE
            },
        )
    }

    private fun selectGroup(index: Int) {
        group = index.mod(groups.size)
        page = 0
        rebuildWidgets()
    }

    private fun toggle(id: String) {
        if (data.current.toggle(group, id)) changed()
    }

    private fun inventoryPreview() {
        val inventory = minecraft.player?.inventory ?: return
        for (index in 0 until 36) {
            val stack = inventory.getItem(index).copy()
            val id = stack.quickSwapId()
            val owner = groups.indexOfFirst { id in it }
            val x = left + index % 9 * 18
            val y = top + 110 + if (index < 9) 60 else (index / 9 - 1) * 18
            val cell =
                addRenderableWidget(
                    ItemCell(x, y, stack, owner == group) {
                        if (id != null) toggle(id)
                    },
                )
            cell.active = id != null && (owner < 0 || owner == group)
            if (id != null) {
                val hint =
                    when (owner) {
                        group -> swapText("remove")
                        -1 -> swapText("add")
                        else -> swapText("other", owner + 1)
                    }
                cell.setTooltip(
                    Tooltip.create(
                        stack.hoverName
                            .copy()
                            .append("\n")
                            .append(hint),
                    ),
                )
            }
        }
    }

    private fun confirm(profile: Boolean) {
        val prompt = if (profile) swapText("confirm_profile", data.current.name) else swapText("confirm_group", group + 1)
        minecraft.gui.setScreen(
            ConfirmScreen(
                { accepted ->
                    if (accepted) {
                        if (profile) {
                            data.delete()
                            draft = ""
                            group = 0
                        } else {
                            data.current.removeGroup(group)
                            group = group.coerceAtMost(groups.lastIndex)
                        }
                        page = 0
                        QuickSwap.save()
                    }
                    minecraft.gui.setScreen(this)
                    rebuildWidgets()
                },
                title,
                prompt,
            ),
        )
    }

    private class ItemCell(
        x: Int,
        y: Int,
        private val stack: ItemStack,
        private val selected: Boolean,
        action: OnPress,
    ) : Button(x, y, 18, 18, stack.hoverName, action, DEFAULT_NARRATION) {
        override fun extractContents(
            graphics: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            delta: Float,
        ) {
            graphics.fill(x, y, x + 18, y + 18, if (selected) 0xFF145F46.toInt() else 0xCC23232A.toInt())
            val border =
                when {
                    isHoveredOrFocused && active -> 0xFFFFFFFF
                    selected -> 0xFF63F3A4
                    else -> 0xFF585863
                }
            graphics.outline(x, y, 18, 18, border.toInt())
            if (!stack.isEmpty) graphics.item(stack, x + 1, y + 1)
        }
    }
}
