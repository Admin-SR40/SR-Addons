package com.sraddons.gui.alerts

import com.sraddons.config.AlertSound
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import com.sraddons.config.SRConfig
import com.sraddons.feature.helper.AlertSounds
import com.sraddons.gui.rules.RuleForm
import com.sraddons.gui.rules.modeLabel
import com.sraddons.util.TitleUtil
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

private fun editText(key: String) = Component.translatable("sraddons.rules.edit.$key")

internal class AlertRuleScreen(
    parent: Screen,
    initial: ChatAlertRule,
    private val onSave: (ChatAlertRule) -> Unit,
) : RuleForm(parent, editText("title")) {
    // Keep the draft outside the widgets. Resizing and returning from sound settings both rebuild the form.
    private var rule = initial
    private var cooldown = initial.cooldown.toString()
    private var customSound = initial.sound?.bounded() ?: AlertSound()
    private var useCustom = initial.sound != null
    private var previewTicks = 0

    override fun init() {
        label(0, 0, span, title).apply { x = (this@AlertRuleScreen.width - width) / 2 }
        label(0, 23, 66, editText("keyword"))
        val keyword = input(68, 19, 240, editText("keyword"), rule.keyword, 512)
        keyword.setHint(editText("keyword_hint"))
        label(0, 48, 66, editText("subtitle"))
        val subtitle = input(68, 44, 240, editText("subtitle"), rule.subtitle, 512)
        subtitle.setHint(editText("subtitle_hint"))
        val preview = label(0, 68, 308, Component.empty())
        label(0, 85, 308, editText("match").withColor(0xAAAAAA))
        choices(100, KeywordMatchMode.entries, { rule.matchMode }, ::modeLabel) { rule = rule.copy(matchMode = it) }

        toggle(125, 109, editText("enabled"), rule.enabled) { rule = rule.copy(enabled = it) }
        label(121, 129, 80, editText("cooldown"))
        val seconds = input(225, 125, 61, editText("cooldown"), cooldown, 11)
        seconds.setCentered(true)
        val minus = button(203, 125, 20, Component.literal("-")) { seconds.value = (cooldown.toInt() - 1).toString() }
        val plus = button(288, 125, 20, Component.literal("+")) { seconds.value = (cooldown.toInt() + 1).toString() }
        addSoundOptions()

        val error = label(0, 189, 308, Component.empty())
        val test = button(0, 208, 100, editText("test")) { testAlert() }
        test.setTooltip(Tooltip.create(editText("test_hint")))
        button(104, 208, 100, CommonComponents.GUI_CANCEL) { onClose() }
        val save =
            button(208, 208, 100, editText("save")) {
                onSave(
                    rule.copy(
                        keyword = rule.keyword.trim(),
                        subtitle = rule.subtitle.trim(),
                        cooldown = cooldown.toInt(),
                        sound = if (useCustom) customSound else null,
                    ),
                )
                onClose()
            }

        fun validate() {
            val duration = cooldown.toIntOrNull()
            val problem =
                when {
                    rule.keyword.isBlank() -> "empty_keyword"
                    rule.subtitle.isBlank() -> "empty_subtitle"
                    duration == null || duration < 0 -> "invalid_cooldown"
                    else -> null
                }
            minus.active = duration != null && duration > 0
            plus.active = duration != null && duration in 0 until Int.MAX_VALUE
            error.message = if (problem == null) Component.empty() else editText(problem).withColor(0xFF7777)
            test.active = rule.subtitle.isNotBlank()
            save.active = problem == null
            preview.message =
                if (rule.subtitle.isBlank()) {
                    editText("preview").withColor(0xAAAAAA)
                } else {
                    Component.literal(TitleUtil.parseColorCodes(rule.subtitle.trim()))
                }
        }
        keyword.setResponder {
            rule = rule.copy(keyword = it)
            validate()
        }
        subtitle.setResponder {
            rule = rule.copy(subtitle = it)
            validate()
        }
        seconds.setResponder {
            cooldown = it
            validate()
        }
        validate()
    }

    private fun addSoundOptions() {
        val hint = label(0, 174, 308, Component.empty())
        val configure =
            button(114, 150, 194, editText("configure")) {
                minecraft.gui.setScreen(
                    AlertSoundScreen(this, customSound) {
                        customSound = it
                        useCustom = true
                    },
                )
            }

        fun refresh() {
            configure.message = if (useCustom) Component.literal(customSound.id) else editText("configure")
            configure.setTooltip(Tooltip.create(editText("configure_hint")))
            hint.message =
                when {
                    useCustom && !SRConfig.settings.alertSounds.enabled -> editText("custom_disabled").withColor(0xFFCC55)
                    !SRConfig.settings.chatAlert.playSound -> editText("muted").withColor(0xFFCC55)
                    else -> editText("cooldown_hint").withColor(0xAAAAAA)
                }
        }
        toggle(150, 109, editText("custom"), useCustom) {
            useCustom = it
            refresh()
        }
        refresh()
    }

    private fun testAlert() {
        val sound = if (useCustom) customSound else AlertSound()
        AlertSounds.play(sound)
        previewTicks = if (sound.showSubtitle) 20 else 0
    }

    override fun tick() {
        if (previewTicks > 0) previewTicks--
    }

    // A menu can cover the HUD. Draw the test here without interrupting an in-game title.
    override fun extractRenderState(
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        if (previewTicks == 0) return
        val text = TitleUtil.parseColorCodes(rule.subtitle.trim())
        val center = height / 2
        graphics.fill(0, center - 15, width, center + 15, 0xE0000000.toInt())
        graphics.centeredText(font, font.plainSubstrByWidth(text, width - 12), width / 2, center - 4, -1)
    }
}
