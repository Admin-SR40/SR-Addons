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
import net.minecraft.client.gui.components.Button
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
    private var cooldown = initial.cooldownTicks.toString()
    private var duration = initial.durationTicks.toString()
    private var customSound = initial.sound?.bounded() ?: AlertSound()
    private var useCustom = initial.sound != null
    private var previewTicks = 0
    private lateinit var test: Button

    override fun init() {
        previewTicks = 0
        label(0, 5, 195, title)
        toggle(0, 109, editText("enabled"), rule.enabled) { rule = rule.copy(enabled = it) }.x = left + 199
        label(0, 28, 66, editText("keyword"))
        val keyword = input(68, 24, 240, editText("keyword"), rule.keyword, 512)
        keyword.setHint(editText("keyword_hint"))
        label(0, 52, 66, editText("subtitle"))
        val subtitle = input(68, 48, 240, editText("subtitle"), rule.subtitle, 512)
        subtitle.setHint(editText("subtitle_hint"))
        val preview = label(0, 72, 308, Component.empty())
        label(0, 86, 308, editText("match").withColor(0xAAAAAA))
        choices(100, KeywordMatchMode.entries, { rule.matchMode }, ::modeLabel) { rule = rule.copy(matchMode = it) }

        val cooldownInput = TimeField(0, "cooldown", cooldown, 0)
        val durationInput = TimeField(156, "duration", duration, 1)
        addSoundOptions()

        val error = label(0, 195, 308, Component.empty())
        test = button(0, 208, 100, editText("test")) { testAlert() }
        test.setTooltip(Tooltip.create(editText("test_hint")))
        button(104, 208, 100, CommonComponents.GUI_CANCEL) { onClose() }
        val save =
            button(208, 208, 100, editText("save")) {
                onSave(
                    rule.copy(
                        keyword = rule.keyword.trim(),
                        subtitle = rule.subtitle.trim(),
                        cooldownTicks = cooldown.toInt(),
                        durationTicks = duration.toInt(),
                        sound = if (useCustom) customSound else null,
                    ),
                )
                onClose()
            }

        fun validate() {
            if (previewTicks > 0) stopPreview()
            val validCooldown = cooldownInput.validate()
            val validDuration = durationInput.validate()
            val problem =
                when {
                    rule.keyword.isBlank() -> "empty_keyword"
                    rule.subtitle.isBlank() -> "empty_subtitle"
                    !validCooldown -> "invalid_cooldown"
                    !validDuration -> "invalid_duration"
                    else -> null
                }
            error.message = if (problem == null) Component.empty() else editText(problem).withColor(0xFF7777)
            test.active = rule.subtitle.isNotBlank() && validDuration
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
        cooldownInput.field.setResponder {
            cooldown = it
            validate()
        }
        durationInput.field.setResponder {
            duration = it
            validate()
        }
        validate()
    }

    private inner class TimeField(
        x: Int,
        key: String,
        initial: String,
        private val minimum: Int,
    ) {
        private val name = editText(key)
        val field = input(x + 22, 136, 108, name, initial, 11)
        private val minus = button(x, 136, 20, Component.literal("-")) { step(-1) }
        private val plus = button(x + 132, 136, 20, Component.literal("+")) { step(1) }

        init {
            label(x + (152 - font.width(name)) / 2, 123, 152, name)
            field.setCentered(true)
            field.setTooltip(Tooltip.create(editText("${key}_hint")))
        }

        private fun step(delta: Int) {
            field.value = (field.value.toInt() + delta).toString()
        }

        fun validate(): Boolean {
            val value = field.value.toIntOrNull()
            minus.active = value != null && value > minimum
            plus.active = value != null && value in minimum until Int.MAX_VALUE
            return value != null && value >= minimum
        }
    }

    private fun addSoundOptions() {
        val hint = label(0, 183, 308, Component.empty())
        val configure =
            button(114, 160, 194, editText("configure")) {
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
                    else -> editText("timing_hint").withColor(0xAAAAAA)
                }
        }
        toggle(160, 109, editText("custom"), useCustom) {
            useCustom = it
            refresh()
        }
        refresh()
    }

    private fun testAlert() {
        if (previewTicks > 0) return stopPreview()
        val sound = if (useCustom) customSound else AlertSound()
        AlertSounds.play(sound)
        if (sound.showSubtitle) {
            previewTicks = duration.toInt()
            test.message = editText("stop")
        }
    }

    private fun stopPreview() {
        previewTicks = 0
        test.message = editText("test")
    }

    override fun tick() {
        if (previewTicks > 0 && --previewTicks == 0) stopPreview()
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
