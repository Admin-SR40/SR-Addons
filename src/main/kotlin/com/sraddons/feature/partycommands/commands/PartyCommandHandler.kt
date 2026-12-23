package com.sraddons.feature.partycommands.commands

import com.sraddons.feature.partycommands.utils.CountdownManager
import com.sraddons.feature.partycommands.utils.PartyListHandler
import com.sraddons.feature.partycommands.utils.resetSendQueue
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents

object PartyCommandHandler {
    fun init() {
        ClientTickEvents.START_CLIENT_TICK.register { _ ->
            PartyListHandler.onTick()
            CountdownManager.onTick()
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            CountdownManager.onDisconnect()
            resetSendQueue()
        }
        registerCommands()
        Commands.rebuildDispatcher()
    }

    private fun registerCommands() {
        InfoCommands.register()
        FunCommands.register()
        PartyManagementCommands.register()
        QueueCommands.register()
        UtilityCommands.register()
    }
}
