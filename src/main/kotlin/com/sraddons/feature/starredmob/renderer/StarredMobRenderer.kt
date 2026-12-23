package com.sraddons.feature.starredmob.renderer

import com.sraddons.config.SRConfig
import com.sraddons.config.toARGB
import com.sraddons.render.HighlightUtil
import com.sraddons.render.MobLabels
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import org.apache.logging.log4j.LogManager
import java.util.LinkedHashSet
import java.util.SequencedSet

object StarredMobRenderer {
    private val LOGGER = LogManager.getLogger("SR-Addons-StarredMob")

    private val filledType: RenderType by lazy { HighlightUtil.createFilledType("starredmob") }
    private val linesType: RenderType by lazy { HighlightUtil.createLinesType("starredmob") }

    private var targets: List<LivingEntity>? = null

    fun init() {
        ClientTickEvents.START_CLIENT_TICK.register { targets = null }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ -> targets = null }
        LevelRenderEvents.END_MAIN.register { context ->
            if (!SRConfig.settings.starredMob.enabled) return@register

            val mc = Minecraft.getInstance()
            val world = mc.level ?: return@register
            val player = mc.player ?: return@register

            val starredMobs: List<LivingEntity>
            try {
                starredMobs = targets ?: findStarredMobs(world.entitiesForRendering()).also { targets = it }
            } catch (e: Exception) {
                LOGGER.error("Error finding starred mobs", e)
                return@register
            }

            if (starredMobs.isEmpty()) return@register

            val color = SRConfig.settings.starredMob.toARGB()
            val renderMode =
                SRConfig.settings.starredMob.renderMode
                    .uppercase()
            val lineWidth =
                SRConfig.settings.starredMob.lineWidth
                    .coerceIn(1, 10)
                    .toFloat()
            val maxDistance =
                SRConfig.settings.starredMob.maxDistance
                    .coerceIn(10, 128)
            val partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)

            val camera = mc.gameRenderer.mainCamera()
            val cameraPos = camera.position()
            val poseStack = context.poseStack()

            poseStack.pushPose()
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z)

            val boxes = HighlightUtil.collectBoxes(starredMobs, player, maxDistance, partialTicks, LOGGER)

            if (boxes.isNotEmpty()) {
                HighlightUtil.drawBoxes(
                    context.submitNodeCollector(),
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

            poseStack.popPose()
        }
    }

    private fun isAssassin(
        entity: LivingEntity,
        name: String,
    ): Boolean {
        if (entity !is RemotePlayer) return false
        // A valid player IGN cannot contain the space in "Shadow Assassin".
        if (MobLabels.isShadowAssassinProfile(entity.gameProfile.name())) return true
        return entity.uuid.version() != 4 && MobLabels.isShadowAssassinLabel(name)
    }

    private fun findStarredMobs(entities: Iterable<Entity>): List<LivingEntity> {
        val result: SequencedSet<LivingEntity> = LinkedHashSet()
        val starredArmorStands = mutableListOf<ArmorStand>()
        val assassinStands = mutableListOf<ArmorStand>()
        val assassins = mutableListOf<LivingEntity>()

        for (entity in entities) {
            when (entity) {
                is ArmorStand -> {
                    val name = entity.customName?.string ?: continue
                    when {
                        MobLabels.isShadowAssassinLabel(name) -> assassinStands.add(entity)
                        MobLabels.isStarred(name) -> starredArmorStands.add(entity)
                    }
                }

                is LivingEntity -> {
                    val name = entity.customName?.string ?: entity.name.string
                    when {
                        isAssassin(entity, name) -> assassins.add(entity)
                        MobLabels.isStarred(name) -> result.add(entity)
                    }
                }
            }
        }

        for (armorStand in starredArmorStands) {
            val target = HighlightUtil.findNearestMobBelow(armorStand) { it !is RemotePlayer || it.uuid.version() != 4 }
            if (target != null) {
                result.add(target)
            }
        }

        result.addAll(assassins)
        // A delayed or generic profile can still be identified by its name stand. Match only
        // nearby NPC players, never a teammate or an unrelated monster under the same label.
        if (assassinStands.isNotEmpty()) {
            for (stand in assassinStands) {
                if (assassins.any { it.distanceToSqr(stand) <= 9.0 }) continue
                val npc = HighlightUtil.findNearestMobBelow(stand) { it is RemotePlayer && it.uuid.version() != 4 } ?: continue
                if (npc.distanceToSqr(stand) <= 9.0) result.add(npc)
            }
        }

        return result.toList()
    }
}
