package com.sraddons.feature.helper

import com.sraddons.config.SRConfig
import com.sraddons.feature.cooldown.CooldownTracker
import com.sraddons.feature.partycommands.utils.modMessage
import com.sraddons.feature.partycommands.utils.noControlCodes
import com.sraddons.feature.partycommands.utils.sendPartyChat
import com.sraddons.util.SoundPacketHandler
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.resources.Identifier
import net.minecraft.util.Util
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemLore

object RagnarockNotifier {
    private val config get() = SRConfig.settings.ragnarock
    private val wolfDeathSoundsCache = mutableSetOf<Identifier>()

    private fun getWolfDeathSounds(): Set<Identifier> {
        if (wolfDeathSoundsCache.isNotEmpty()) return wolfDeathSoundsCache
        val level = Minecraft.getInstance().level ?: return emptySet()
        val registry = level.registryAccess().lookupOrThrow(Registries.WOLF_SOUND_VARIANT)
        wolfDeathSoundsCache.addAll(
            registry.entrySet().map {
                it.value
                    .adultSounds()
                    .deathSound()
                    .value()
                    .location
            },
        )
        return wolfDeathSoundsCache
    }

    private const val RAGNAROCK_AXE_ID = "RAGNAROCK_AXE"
    private var cast = RagnarockCast()

    private val ItemStack.itemId: String
        get() {
            val customData = getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
            return customData.copyTag().getString("id").orElse("")
        }

    private val ItemStack.strength: Double?
        get() {
            val lore = getOrDefault(DataComponents.LORE, ItemLore.EMPTY)
            return lore.styledLines().firstNotNullOfOrNull { RagnarockCast.readStrength(it.string) }
        }

    fun init() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ ->
            cast = RagnarockCast()
            wolfDeathSoundsCache.clear()
        }
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!config.enabled && !CooldownTracker.enabled) return@register
            val text = message.string
            if (overlay) {
                onActionBar(text)
            } else if ("Ragnarock" in text && RagnarockCast.isCancellation(text)) {
                cast.cancel(Util.getMillis())
                CooldownTracker.onRagnarock(RagnarockCast.Phase.CANCELLED)
                if (config.enabled && config.cancelNotification) {
                    AlertSounds.notify(config.cancelMessage, config.playSound, SRConfig.settings.alertSounds.ragCancel)
                }
            }
        }
        SoundPacketHandler.register { onSoundPacket(it) }
    }

    private fun onSoundPacket(packet: ClientboundSoundPacket) {
        if ((!config.enabled && !CooldownTracker.enabled) || packet.pitch != RagnarockCast.PITCH) return
        val sound = packet.sound.value().location
        if (!RagnarockCast.isHowl(sound.toString()) && sound !in getWolfDeathSounds()) return
        val item = Minecraft.getInstance().player?.mainHandItem ?: return
        if (item.itemId != RAGNAROCK_AXE_ID) return
        cast.finish(Util.getMillis(), item.strength, soundConfirmed = true)?.let(::notifySuccess)
    }

    // Only a confirmed transition from the axe's windup can substitute for a missing sound.
    private fun onActionBar(text: String) {
        if ("CASTING" !in text && "CANCELLED" !in text) return
        val line = text.noControlCodes
        val now = Util.getMillis()
        when {
            "CANCELLED" in line -> {
                if (cast.isChanneling(now)) cast.cancel(now)
            }

            "CASTING IN " in line -> {
                val item = Minecraft.getInstance().player?.mainHandItem ?: return
                if (item.itemId == RAGNAROCK_AXE_ID) {
                    if (!cast.isChanneling(now)) CooldownTracker.onRagnarock(RagnarockCast.Phase.WINDUP)
                    cast.begin(now, item.strength)
                }
            }

            "CASTING" in line -> {
                cast.finish(now)?.let(::notifySuccess)
            }
        }
    }

    private fun notifySuccess(result: RagnarockCast.Success) {
        CooldownTracker.onRagnarock(RagnarockCast.Phase.SUCCESS)
        if (!config.enabled) return
        if (config.castNotification) {
            AlertSounds.notify(config.castMessage, config.playSound, SRConfig.settings.alertSounds.ragCast)
        }
        val gained = result.gained ?: return
        if (!config.showStrengthGained) return
        modMessage(Component.literal("§6Gained strength: §c$gained"))
        if (config.announceStrengthInParty) {
            sendPartyChat("Gained strength from Ragnarock: $gained")
        }
    }
}
