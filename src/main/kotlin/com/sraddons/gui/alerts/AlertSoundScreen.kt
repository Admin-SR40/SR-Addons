package com.sraddons.gui.alerts

import com.sraddons.config.AlertSound
import com.sraddons.feature.helper.AlertSounds
import com.sraddons.gui.rules.RuleForm
import net.minecraft.client.gui.components.AbstractSliderButton
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import kotlin.math.roundToInt

private fun soundText(key: String) = Component.translatable("sraddons.gui.sounds.$key")

internal class AlertSoundScreen(
    parent: Screen,
    initial: AlertSound,
    private val onSave: (AlertSound) -> Unit,
) : RuleForm(parent, soundText("title")) {
    private var sound = initial.bounded()
    private var query = ""
    private var page = 0
    private val rowCount get() = 3 + ((height - 240) / 22).coerceIn(0, 8)
    override val top get() = (height - 228 - (rowCount - 3) * 22) / 2

    override fun init() {
        val y = 40 + rowCount * 22
        addSelector(y)
        slider(0, y + 24, "volume", 0..100, sound.volume) { sound = sound.copy(volume = it) }
        slider(156, y + 24, "pitch", 50..200, sound.pitch) { sound = sound.copy(pitch = it) }
        slider(0, y + 48, "plays", 1..4, sound.plays) { sound = sound.copy(plays = it) }
        slider(156, y + 48, "interval", 1..20, sound.intervalTicks) { sound = sound.copy(intervalTicks = it) }
        toggle(y + 72, 152, soundText("subtitle"), sound.showSubtitle) { sound = sound.copy(showSubtitle = it) }
            .setTooltip(Tooltip.create(soundText("subtitle.desc")))
        button(156, y + 72, 152, soundText("preview")) { AlertSounds.play(sound) }
            .setTooltip(Tooltip.create(soundText("preview.desc")))
        button(0, y + 102, 152, CommonComponents.GUI_CANCEL) { onClose() }
        button(156, y + 102, 152, CommonComponents.GUI_DONE) {
            onSave(sound)
            onClose()
        }
    }

    private fun addSelector(y: Int) {
        val selected = label(0, 0, 308, Component.empty())
        val search = input(0, 16, 308, soundText("id"), query, 512)
        search.setHint(Component.translatable("sraddons.rules.sound.search"))
        search.setTooltip(Tooltip.create(soundText("id.desc")))
        val ids =
            minecraft.soundManager.availableSounds
                .map { it.toString() }
                .sorted()

        fun matches(): List<String> {
            val text = query.trim().lowercase()
            if (text.isEmpty()) return ids
            // "pling" should find note_block.pling before bamboo_sapling.break.
            val (exact, partial) = ids.filter { text in it }.partition { it == text || it.endsWith(".$text") || it.endsWith(":$text") }
            return exact + partial
        }

        var results = matches()
        val rows = mutableListOf<Pair<Button, Button>>()
        val counter = label(34, y + 4, 240, Component.empty())
        val arrows = mutableListOf<Button>()

        fun refresh() {
            val pages = (results.size + rowCount - 1) / rowCount
            page = page.coerceIn(0, maxOf(0, pages - 1))
            val currentId = Identifier.tryParse(sound.id)?.toString()
            selected.message =
                if (currentId != null && ids.binarySearch(currentId) >= 0) {
                    CommonComponents.optionNameValue(soundText("id"), Component.literal(sound.id))
                } else {
                    Component.translatable("sraddons.rules.sound.missing", sound.id).withColor(0xFFCC55)
                }
            counter.message =
                if (pages == 0) {
                    Component.translatable("sraddons.rules.sound.empty")
                } else {
                    Component.literal("${page + 1} / $pages")
                }
            counter.x = (width - counter.width) / 2
            arrows.first().active = page > 0
            arrows.last().active = page + 1 < pages
            rows.forEachIndexed { i, (choice, play) ->
                val id = results.getOrNull(page * rowCount + i)
                choice.visible = id != null
                play.visible = id != null
                if (id != null) {
                    choice.message = if (id == currentId) Component.literal("▶ $id").withColor(0x55FF55) else Component.literal(id)
                    choice.setTooltip(Tooltip.create(Component.literal(id)))
                }
            }
        }

        repeat(rowCount) { index ->
            val rowY = 40 + 22 * index
            val choice =
                button(0, rowY, 278, Component.empty()) {
                    sound = sound.copy(id = results[page * rowCount + index])
                    refresh()
                }
            val play =
                button(282, rowY, 26, Component.literal("▶")) {
                    AlertSounds.play(sound.copy(id = results[page * rowCount + index]))
                }
            play.setTooltip(Tooltip.create(soundText("play")))
            rows.add(choice to play)
        }

        fun arrow(
            x: Int,
            symbol: String,
            name: String,
            step: Int,
        ) {
            val arrow =
                button(x, y, 30, Component.literal(symbol)) {
                    page += step
                    refresh()
                }
            arrow.setTooltip(Tooltip.create(Component.translatable("sraddons.rules.$name")))
            arrows.add(arrow)
        }
        arrow(0, "◀", "prev", -1)
        arrow(278, "▶", "next", 1)
        // Update only result widgets while typing, so focus and caret remain in the search field.
        search.setResponder {
            query = it
            page = 0
            results = matches()
            refresh()
        }
        refresh()
    }

    private fun slider(
        x: Int,
        y: Int,
        key: String,
        range: IntRange,
        current: Int,
        action: (Int) -> Unit,
    ) {
        val span = range.last - range.first
        val position = (current - range.first).toDouble() / span
        val slider =
            object : AbstractSliderButton(left + x, top + y, 152, 20, Component.empty(), position) {
                init {
                    updateMessage()
                    setTooltip(Tooltip.create(soundText("$key.desc")))
                }

                private fun number() = range.first + (value * span).roundToInt()

                override fun updateMessage() {
                    message = CommonComponents.optionNameValue(soundText(key), Component.literal(number().toString()))
                }

                override fun applyValue() {
                    action(number())
                }
            }
        addRenderableWidget(slider)
    }
}
