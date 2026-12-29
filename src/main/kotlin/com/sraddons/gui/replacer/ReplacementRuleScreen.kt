package com.sraddons.gui.replacer

import com.sraddons.feature.helper.ReplacementEditor
import com.sraddons.feature.helper.ReplacementStyle
import com.sraddons.feature.helper.ReplacementValue
import com.sraddons.feature.helper.TextReplacement
import com.sraddons.gui.rules.RuleForm
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

internal class ReplacementRuleScreen(
    parent: Screen,
    initial: TextReplacement?,
    private val reserved: Set<String>,
    private val apply: (TextReplacement) -> Unit,
) : RuleForm(parent, replacerText("edit")),
    ReplacementEditor {
    private var source = initial?.source.orEmpty()
    private var draft = ReplacementValue.parse(initial?.value.orEmpty())

    private fun field(
        y: Int,
        key: String,
        value: String,
    ): EditBox {
        val caption = replacerText(key)
        label(0, y + 5, 73, caption)
        val box = input(77, y, span - 77, caption, value, 512)
        box.setHint(replacerText("${key}_hint"))
        return box
    }

    override fun init() {
        label(0, 0, span, title).apply { x = (this@ReplacementRuleScreen.width - width) / 2 }
        val original = field(18, "source", source)
        val replacement = field(42, "replacement", draft.text)
        val prefix = field(66, "prefix", draft.prefix)
        val choices = mutableListOf<Button>()
        val preview = label(0, 144, span, Component.empty())
        val hint = label(0, 161, span, Component.empty())
        val issue = label(0, 181, span, Component.empty())
        val half = (span - 4) / 2
        button(0, 208, half, CommonComponents.GUI_CANCEL, ::onClose)
        val save =
            button(half + 4, 208, half, Component.translatable("sraddons.rules.edit.save")) {
                apply(TextReplacement(source, draft.encode()))
                onClose()
            }

        fun refresh() {
            choices.forEachIndexed { i, choice ->
                val style = ReplacementStyle.entries[i]
                val text = replacerText("style.${style.name.lowercase()}")
                val name = style.render(text.string)
                choice.message = if (style.id == draft.styleId) Component.literal("▶ ").withColor(0x55FF55).append(name) else name
            }
            val raw = draft.encode()
            val target = if (raw.isEmpty()) replacerText("hidden") else ReplacementValue.parse(raw).preview()
            preview.message = Component.literal(source).append(" → ").append(target)
            val problem =
                when {
                    source.isEmpty() -> "empty_source"
                    source in reserved -> "duplicate"
                    ":g:" in draft.prefix -> "invalid_prefix"
                    else -> null
                }
            val tip =
                when {
                    draft.style == null -> "unknown_style"
                    draft.style == ReplacementStyle.PLAIN -> "plain_hint"
                    else -> "gradient_hint"
                }
            hint.message = replacerText(tip).withColor(0xBBBBBB)
            issue.message = if (problem == null) Component.empty() else replacerText(problem).withColor(0xFF7777)
            save.active = problem == null
        }

        val step = (span + 4) / 3
        ReplacementStyle.entries.forEachIndexed { i, style ->
            val choice =
                button((i % 3) * step, 91 + i / 3 * 24, step - 4, Component.empty()) {
                    draft = draft.copy(styleId = style.id)
                    refresh()
                }
            choice.setTooltip(Tooltip.create(replacerText("style.${style.name.lowercase()}")))
            choices.add(choice)
        }
        original.setResponder {
            source = it
            refresh()
        }
        replacement.setResponder {
            draft = draft.copy(text = it)
            refresh()
        }
        prefix.setResponder {
            draft = draft.copy(prefix = it)
            refresh()
        }
        refresh()
    }
}
