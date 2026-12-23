package com.sraddons.feature.helper

import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.utils.ServerUtils
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.util.Util

object PingTpsAlertNotifier {
    private const val WORLD_JOIN_GRACE_MS = 15_000L
    private val pingTimer = AlertTimer()
    private val tpsTimer = AlertTimer()
    private var worldJoinTime = 0L

    fun init() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ ->
            worldJoinTime = Util.getMillis()
            pingTimer.reset()
            tpsTimer.reset()
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (mc.player != null && mc.level != null) tick()
        }
    }

    private fun tick() {
        val now = Util.getMillis()
        if (now - worldJoinTime < WORLD_JOIN_GRACE_MS) return

        val ping = SRConfig.settings.pingAlert
        val sample = if (ping.enabled) ServerUtils.currentPing else null
        if (sample == null) {
            pingTimer.reset()
        } else if (pingTimer.update(now, sample > ping.threshold, ping.delaySeconds)) {
            AlertSounds.notify(ping.message, ping.playSound, SRConfig.settings.alertSounds.ping)
        }

        val tps = SRConfig.settings.tpsAlert
        val rate = if (tps.enabled && ServerUtils.hasFreshTps) ServerUtils.currentTps else -1.0
        if (rate < 0.0) {
            tpsTimer.reset()
        } else if (tpsTimer.update(now, rate < tps.threshold, tps.delaySeconds)) {
            AlertSounds.notify(tps.message, tps.playSound, SRConfig.settings.alertSounds.tps)
        }
    }
}
