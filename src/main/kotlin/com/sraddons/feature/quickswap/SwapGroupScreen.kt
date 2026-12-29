package com.sraddons.feature.quickswap

import com.sraddons.gui.rules.RuleScreen
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** Browsing never changes active profiles, group membership or any inventory slot. */
internal class SwapGroupScreen(
    private val parent: SwapEditor,
    private val profile: SwapProfile,
    private val selected: Int,
    private val select: (SwapGroupHit) -> Unit,
) : RuleScreen(swapText("find"), 384) {
    private var query = ""
    private var draft = profile.groupNames[selected].orEmpty()
    private var page = 0

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun setInitialFocus() {
        setInitialFocus(children().firstOrNull { it is EditBox } ?: return)
    }

    override fun init() {
        val inventory = minecraft.player?.inventory
        val names = mutableMapOf<String, String>()
        if (inventory != null) {
            for (i in 0 until 36) {
                val item = inventory.getItem(i)
                val id = item.quickSwapId() ?: continue
                names[id] = item.hoverName.string
            }
        }
        val header = StringWidget(title.copy().append("  ${profile.name}"), font).setMaxWidth(span)
        header.setPosition((width - header.width) / 2, 9)
        addRenderableWidget(header)
        val search = addRenderableWidget(EditBox(font, left + 1, 26, span - 2, 18, swapText("search")))
        search.setHint(swapText("search"))
        search.setMaxLength(128)
        search.value = query

        val capacity = ((height - 130) / 22).coerceAtLeast(1)
        var results = emptyList<SwapGroupHit>()
        val rows =
            List(capacity) { i ->
                button(0, 50 + i * 22, span, Component.empty()) {
                    select(results[page * capacity + i])
                    onClose()
                }
            }
        val footer = height - 76
        val counter = addRenderableWidget(StringWidget(Component.empty(), font).setMaxWidth(span - 80))

        val arrows = mutableListOf<Button>()

        fun updateRows() {
            results = profile.searchGroups(query, names)
            val pages = (results.size + capacity - 1) / capacity
            page = page.coerceIn(0, (pages - 1).coerceAtLeast(0))
            arrows.first().active = page > 0
            arrows.last().active = page < pages - 1
            counter.message = if (pages == 0) swapText("no_groups") else Component.literal("${page + 1} / $pages")
            counter.setPosition((width - counter.width) / 2, footer + 5)
            rows.forEachIndexed { i, row ->
                val hit = results.getOrNull(page * capacity + i)
                row.visible = hit != null
                if (hit != null) {
                    val ids = profile.groups[hit.index]
                    val id = ids.elementAtOrNull(hit.itemIndex)
                    val label = profile.groupNames[hit.index].orEmpty()
                    val prefix = if (hit.index == selected) "▶ " else ""
                    val text = Component.literal("$prefix#${hit.index + 1} $label  ")
                    if (id != null) text.append(names[id] ?: swapItemName(id)).append("  ")
                    text.append(swapText("members", ids.size))
                    row.message = if (hit.index == selected) text.withColor(0x77FF88) else text
                    row.setTooltip(Tooltip.create(Component.literal(ids.joinToString("\n")).append("\n").append(swapText("jump"))))
                }
            }
        }

        arrows.add(
            button(0, footer, 36, Component.literal("◀")) {
                page--
                updateRows()
            },
        )
        arrows.add(
            button(span - 36, footer, 36, Component.literal("▶")) {
                page++
                updateRows()
            },
        )
        val name = addRenderableWidget(EditBox(font, left + 1, footer + 26, span - 120, 18, swapText("group_name")))
        name.setMaxLength(SwapProfiles.MAX_NAME_LENGTH)
        name.setHint(swapText("group_name"))
        name.setTooltip(Tooltip.create(swapText("name_hint")))
        name.value = draft
        val rename =
            button(span - 116, footer + 25, 116, swapText("name_group", selected + 1)) {
                if (profile.renameGroup(selected, draft)) {
                    QuickSwap.save()
                    name.value = profile.groupNames[selected].orEmpty()
                    updateRows()
                }
            }
        rename.setTooltip(Tooltip.create(swapText("name_hint")))

        fun validate(text: String) {
            draft = text
            rename.active = text.trim() != profile.groupNames[selected].orEmpty()
        }
        name.setResponder(::validate)
        validate(draft)
        search.setResponder {
            query = it
            page = 0
            updateRows()
        }
        button(0, footer + 50, span, CommonComponents.GUI_DONE, ::onClose)
        updateRows()
    }
}
