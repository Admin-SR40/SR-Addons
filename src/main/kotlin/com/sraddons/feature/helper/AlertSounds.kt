package com.sraddons.feature.helper

import com.sraddons.config.AlertSound
import com.sraddons.config.SRConfig
import com.sraddons.util.TitleUtil
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource

internal object AlertSounds {
    fun notify(
        message: String,
        playSound: Boolean,
        custom: AlertSound?,
        durationTicks: Int = TitleUtil.DEFAULT_SUBTITLE_TICKS,
    ) {
        val sound = SRConfig.settings.alertSounds.resolve(custom)
        if (sound.showSubtitle) TitleUtil.showSubtitle(message, stay = durationTicks)
        if (playSound) play(sound)
    }

    fun play(sound: AlertSound) {
        val settings = sound.bounded()
        if (settings.volume == 0) return

        val manager = Minecraft.getInstance().soundManager
        // A server pack may have unloaded since this sound was selected.
        val id =
            Identifier.tryParse(settings.id)?.takeIf { manager.getSoundEvent(it) != null }
                ?: SoundEvents.NOTE_BLOCK_PLING.value().location
        repeat(settings.plays) { index ->
            val instance = AlertInstance(id, settings)
            if (index == 0) {
                manager.play(instance)
            } else {
                manager.playDelayed(instance, index * settings.intervalTicks)
            }
        }
    }

    private class AlertInstance(
        id: Identifier,
        settings: AlertSound,
    ) : AbstractSoundInstance(id, SoundSource.UI, SoundInstance.createUnseededRandom()) {
        private val gain = settings.volume / 100f

        init {
            pitch = settings.pitch / 100f
            attenuation = SoundInstance.Attenuation.NONE
            relative = true
        }

        // Some world sounds (e.g. bells) use gain above 1 for audible distance.
        // Clamp before scaling so the UI volume slider also works for those events.
        override fun getVolume(): Float = super.getVolume().coerceAtMost(1f) * gain
    }
}
