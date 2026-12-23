package com.sraddons.feature.carry

import com.sraddons.config.SRConfig
import com.sraddons.config.toARGB
import com.sraddons.render.HighlightUtil
import com.sraddons.render.MobLabels
import com.sraddons.util.TitleUtil
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import org.apache.logging.log4j.LogManager
import java.util.LinkedHashSet
import java.util.SequencedSet

object CarryHighlightRenderer {
    private val LOGGER = LogManager.getLogger("SR-Addons-CarryHL")
    private val seenBossUUIDs = HashSet<java.util.UUID>()
    private var lastBossPruneTick = 0

    private val clientFilled: RenderType by lazy { HighlightUtil.createFilledType("carry_client") }
    private val clientLines: RenderType by lazy { HighlightUtil.createLinesType("carry_client") }

    private val bossFilled: RenderType by lazy { HighlightUtil.createFilledType("carry_boss") }
    private val bossLines: RenderType by lazy { HighlightUtil.createLinesType("carry_boss") }

    private val minibossFilled: RenderType by lazy { HighlightUtil.createFilledType("carry_miniboss") }
    private val minibossLines: RenderType by lazy { HighlightUtil.createLinesType("carry_miniboss") }

    private data class Targets(
        val clients: List<LivingEntity>,
        val bosses: List<LivingEntity>,
        val minibosses: List<LivingEntity>,
    )

    private var targets: Targets? = null

    fun init() {
        ClientTickEvents.START_CLIENT_TICK.register { targets = null }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ ->
            targets = null
            seenBossUUIDs.clear()
            lastBossPruneTick = 0
        }
        LevelRenderEvents.END_MAIN.register { context ->
            if (!SRConfig.settings.carry.enabled || CarryState.clients.isEmpty()) return@register

            val cfg = SRConfig.settings.carry
            val clientEnabled = cfg.clientHighlight.enabled
            val bossEnabled = cfg.bossHighlight.enabled
            val minibossEnabled = cfg.minibossHighlight.enabled
            if (!clientEnabled && !bossEnabled && !minibossEnabled) return@register

            val mc = Minecraft.getInstance()
            val world = mc.level ?: return@register
            val player = mc.player ?: return@register

            // Reuse target identities within one tick. Box positions still interpolate every frame.
            val (clientPlayers, bossMobs, minibosses) =
                targets ?: findTargets(world, player.tickCount, cfg).also { targets = it }
            if (clientPlayers.isEmpty() && bossMobs.isEmpty() && minibosses.isEmpty()) return@register

            val renderMode = cfg.renderMode.uppercase()
            val lineWidth = cfg.lineWidth.coerceIn(1, 10).toFloat()
            val maxDistance = cfg.maxDistance.coerceIn(10, 128)
            val partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)

            val camera = mc.gameRenderer.mainCamera()
            val cameraPos = camera.position()
            val poseStack = context.poseStack()

            poseStack.pushPose()
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z)
            val collector = context.submitNodeCollector()

            if (clientEnabled && clientPlayers.isNotEmpty()) {
                renderGroup(
                    collector,
                    poseStack,
                    player,
                    clientPlayers,
                    cfg.clientHighlight,
                    maxDistance,
                    partialTicks,
                    renderMode,
                    lineWidth,
                    clientFilled,
                    clientLines,
                )
            }
            if (bossMobs.isNotEmpty()) {
                renderGroup(
                    collector,
                    poseStack,
                    player,
                    bossMobs,
                    cfg.bossHighlight,
                    maxDistance,
                    partialTicks,
                    renderMode,
                    lineWidth,
                    bossFilled,
                    bossLines,
                )
            }
            if (minibosses.isNotEmpty()) {
                renderGroup(
                    collector,
                    poseStack,
                    player,
                    minibosses,
                    cfg.minibossHighlight,
                    maxDistance,
                    partialTicks,
                    renderMode,
                    lineWidth,
                    minibossFilled,
                    minibossLines,
                )
            }

            poseStack.popPose()
        }
    }

    private fun findTargets(
        world: ClientLevel,
        tick: Int,
        cfg: SRConfig.CarryConfigData,
    ): Targets {
        val clients = mutableListOf<LivingEntity>()
        val bosses = linkedSetOf<LivingEntity>()
        val minibossLabels = mutableListOf<ArmorStand>()
        val checkMiniboss = cfg.minibossHighlight.enabled
        val checkBoss = cfg.bossHighlight.enabled
        val checkClient = cfg.clientHighlight.enabled || checkMiniboss

        for (entity in world.entitiesForRendering()) {
            when (entity) {
                is Player if checkClient -> {
                    if (CarryState.clients.containsKey(entity.gameProfile.name().lowercase())) clients.add(entity)
                }

                is ArmorStand if checkBoss || checkMiniboss -> {
                    val name = entity.customName?.string ?: continue
                    if (checkBoss) {
                        val owner = MobLabels.slayerOwner(name)
                        if (owner != null && CarryState.clients.containsKey(owner.lowercase())) {
                            SlayerBossMatcher.find(entity)?.let { bosses.add(it) }
                        }
                    }
                    if (checkMiniboss && CarryState.minibossNames.any { name.contains(it, ignoreCase = true) }) {
                        minibossLabels.add(entity)
                    }
                }
            }
        }

        if (checkBoss && cfg.bossSpawnNotification) {
            var spawned = false
            for (boss in bosses) {
                if (seenBossUUIDs.add(boss.uuid)) spawned = true
            }
            if (spawned) triggerBossSpawnNotification()
            if (tick < lastBossPruneTick || tick - lastBossPruneTick >= cfg.bossUuidPruneInterval) {
                lastBossPruneTick = tick
                seenBossUUIDs.removeIf { world.getEntity(it)?.isAlive != true }
            }
        }

        val minibosses =
            if (minibossLabels.isEmpty() || clients.isEmpty()) {
                emptyList()
            } else {
                resolveMinibosses(minibossLabels, clients, cfg.minibossMaxDistance.coerceIn(4, 32))
            }
        return Targets(clients, bosses.toList(), minibosses)
    }

    private fun renderGroup(
        collector: net.minecraft.client.renderer.SubmitNodeCollector,
        poseStack: com.mojang.blaze3d.vertex.PoseStack,
        player: Player,
        entities: List<LivingEntity>,
        config: SRConfig.CarryHighlightConfig,
        maxDistance: Int,
        partialTicks: Float,
        renderMode: String,
        lineWidth: Float,
        filledType: net.minecraft.client.renderer.rendertype.RenderType,
        linesType: net.minecraft.client.renderer.rendertype.RenderType,
    ) {
        val color = config.toARGB()
        val boxes = HighlightUtil.collectBoxes(entities, player, maxDistance, partialTicks, LOGGER)
        if (boxes.isNotEmpty()) {
            HighlightUtil.drawBoxes(
                collector,
                poseStack,
                boxes,
                color,
                renderMode,
                lineWidth,
                filledType,
                linesType,
                LOGGER,
            )
        }
    }

    private fun triggerBossSpawnNotification() {
        TitleUtil.showSubtitle(
            SRConfig.settings.carry.bossSpawnNotificationText
                .trim(),
        )
    }

    private fun resolveMinibosses(
        minibossArmorStands: List<ArmorStand>,
        clientPlayers: List<LivingEntity>,
        maxDistance: Int,
    ): List<LivingEntity> {
        val maxDistSq = (maxDistance * maxDistance).toDouble()
        val result: SequencedSet<LivingEntity> = LinkedHashSet()
        for (armorStand in minibossArmorStands) {
            val nearAnyClient = clientPlayers.any { armorStand.distanceToSqr(it) <= maxDistSq }
            if (!nearAnyClient) continue
            val target = HighlightUtil.findNearestMobBelow(armorStand) { it !is Player }
            if (target != null) result.add(target)
        }
        return result.toList()
    }
}
