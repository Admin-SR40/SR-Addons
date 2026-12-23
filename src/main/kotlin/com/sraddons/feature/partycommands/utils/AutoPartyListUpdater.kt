package com.sraddons.feature.partycommands.utils

import com.sraddons.config.SRConfig
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents

object AutoPartyListUpdater {
    private var wasEnabled = false
    private var lastUpdateTime = 0L

    fun init() {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            wasEnabled = false
            lastUpdateTime = 0L
            PartyListHandler.reset()
            PartyUtils.reset()
        }
        ClientTickEvents.START_CLIENT_TICK.register { _ ->
            val enabled = shouldUpdate()
            if (enabled && !wasEnabled) {
                scheduleForConnection(
                    SRConfig.settings.partyCommands.partyListInitialDelayMs
                        .toLong(),
                ) { refresh() }
            }
            wasEnabled = enabled
        }
    }

    private fun shouldUpdate(): Boolean =
        SRConfig.settings.partyCommands.enabled && !mc.hasSingleplayerServer() && mc.player != null && mc.connection != null

    fun refresh() {
        if (!shouldUpdate()) return
        val settings = SRConfig.settings.partyCommands
        val now = System.currentTimeMillis()
        if (now - lastUpdateTime < settings.partyListUpdateCooldownMs) return
        lastUpdateTime = now
        scheduleForConnection(settings.partyListUpdateDelayMs.toLong()) {
            if (shouldUpdate()) {
                PartyListHandler.startAutoWaiting()
                sendCommand("p list")
            }
        }
    }
}
