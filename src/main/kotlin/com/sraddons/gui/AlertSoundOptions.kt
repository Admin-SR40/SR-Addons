package com.sraddons.gui

import com.sraddons.config.AlertSound
import com.sraddons.config.SRConfig
import com.sraddons.feature.helper.AlertSounds
import dev.isxander.yacl3.api.ButtonOption
import dev.isxander.yacl3.api.ConfigCategory
import dev.isxander.yacl3.api.Option
import dev.isxander.yacl3.api.OptionDescription
import dev.isxander.yacl3.api.OptionGroup
import dev.isxander.yacl3.api.controller.DropdownStringControllerBuilder
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

internal object AlertSoundOptions {
    private val defaults = AlertSound()

    private fun label(key: String) = Component.translatable("sraddons.gui.sounds.$key")

    fun category(): ConfigCategory {
        val config = SRConfig.settings.alertSounds
        val sounds =
            Minecraft
                .getInstance()
                .soundManager
                .availableSounds
                .map { it.toString() }
        val category =
            ConfigCategory
                .createBuilder()
                .name(label("title"))
                .tooltip(label("desc"))
                .option(
                    Option
                        .createBuilder<Boolean>()
                        .name(label("enabled"))
                        .description(OptionDescription.of(label("desc")))
                        .binding(false, { config.enabled }, { config.enabled = it })
                        .controller(TickBoxControllerBuilder::create)
                        .build(),
                ).group(group(label("rag_cast"), sounds, config.ragCast) { config.ragCast = it })
                .group(group(label("rag_cancel"), sounds, config.ragCancel) { config.ragCancel = it })
                .group(group(label("ping"), sounds, config.ping) { config.ping = it })
                .group(group(label("tps"), sounds, config.tps) { config.tps = it })

        val keywords =
            SRConfig.settings.chatAlert.entries
                .map { it.substringBefore(" | ").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
        for (keyword in keywords) {
            val name = Component.translatable("sraddons.gui.sounds.keyword", keyword)
            category.group(
                group(name, sounds, config.keyword(keyword) ?: defaults, keyword = true) {
                    config.keywords[keyword.lowercase()] = it
                },
            )
        }
        return category.build()
    }

    private fun group(
        title: Component,
        sounds: List<String>,
        current: AlertSound,
        keyword: Boolean = false,
        save: (AlertSound) -> Unit,
    ): OptionGroup {
        // Keep edits pending until YACL saves. Each changed field must build on
        // earlier fields applied in the same save, including for a new keyword.
        var value = current.bounded()

        fun update(next: AlertSound) {
            value = next
            save(next)
        }

        val id =
            Option
                .createBuilder<String>()
                .name(label("id"))
                .description(OptionDescription.of(label("id.desc")))
                .binding(defaults.id, { value.id }, { update(value.copy(id = it)) })
                .controller { DropdownStringControllerBuilder.create(it).values(sounds).allowAnyValue(false) }
                .build()
        val volume = slider("volume", defaults.volume, 0..100, 5, { value.volume }) { update(value.copy(volume = it)) }
        val pitch = slider("pitch", defaults.pitch, 50..200, 5, { value.pitch }) { update(value.copy(pitch = it)) }
        val plays = slider("plays", defaults.plays, 1..4, 1, { value.plays }) { update(value.copy(plays = it)) }
        val interval =
            slider("interval", defaults.intervalTicks, 1..20, 1, { value.intervalTicks }) { update(value.copy(intervalTicks = it)) }

        return OptionGroup
            .createBuilder()
            .name(title)
            .collapsed(true)
            .options(listOf(id, volume, pitch, plays, interval))
            .optionIf(keyword) {
                Option
                    .createBuilder<Boolean>()
                    .name(label("subtitle"))
                    .description(OptionDescription.of(label("subtitle.desc")))
                    .binding(true, { value.showSubtitle }, { update(value.copy(showSubtitle = it)) })
                    .controller(TickBoxControllerBuilder::create)
                    .build()
            }.option(
                ButtonOption
                    .createBuilder()
                    .name(label("preview"))
                    .text(label("play"))
                    .description(OptionDescription.of(label("preview.desc")))
                    .action { _, _ ->
                        AlertSounds.play(
                            AlertSound(
                                id = id.pendingValue(),
                                volume = volume.pendingValue(),
                                pitch = pitch.pendingValue(),
                                plays = plays.pendingValue(),
                                intervalTicks = interval.pendingValue(),
                            ),
                        )
                    }.build(),
            ).build()
    }

    private fun slider(
        name: String,
        default: Int,
        range: IntRange,
        step: Int,
        get: () -> Int,
        set: (Int) -> Unit,
    ) = Option
        .createBuilder<Int>()
        .name(label(name))
        .description(OptionDescription.of(label("$name.desc")))
        .binding(default, get, set)
        .controller { IntegerSliderControllerBuilder.create(it).range(range.first, range.last).step(step) }
        .build()
}
