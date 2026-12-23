package com.sraddons.feature.carry

import com.sraddons.feature.partycommands.utils.noControlCodes
import com.sraddons.render.MobLabels
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.wolf.Wolf
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Blaze
import net.minecraft.world.entity.monster.EnderMan
import net.minecraft.world.entity.monster.spider.Spider
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.player.Player
import kotlin.math.abs

internal object SlayerBossMatcher {
    private val names =
        mapOf(
            "Sven Packmaster" to Wolf::class.java,
            "Packmaster Sven" to Wolf::class.java,
            "Packmaster Soul" to Wolf::class.java,
            "Revenant Horror" to Zombie::class.java,
            "Atoned Horror" to Zombie::class.java,
            "Tarantula Broodfather" to Spider::class.java,
            "Conjoined Brood" to Spider::class.java,
            "Voidgloom Seraph" to EnderMan::class.java,
            "Inferno Demonlord" to Blaze::class.java,
            "Riftstalker Bloodfiend" to Player::class.java,
            "Bloodfiend" to Zombie::class.java,
        )

    private val bossName = Regex("""(?:\[Lv\d+])?[\p{S}\p{Co}\s]*(${names.keys.joinToString("|")})(?:\s+[IV]+)?(?:\s+\d.*)?""")
    private val summon = Regex("""(?:Warrior Wolf|Ranger Wolf|Howling Wolf|Explosive Wolf|Sven Pup|Alpha Pup|Alpha Chief)\b""")

    fun bodyType(name: String): Class<out LivingEntity>? {
        val text = if ('§' in name) name.noControlCodes else name
        val key = bossName.matchEntire(text.trim())?.groupValues?.get(1) ?: return null
        return names[key]
    }

    fun isSummon(name: String): Boolean = summon.containsMatchIn(name)

    fun sameStack(
        dx: Double,
        dy: Double,
        dz: Double,
    ): Boolean = dx * dx + dz * dz <= 0.25 * 0.25 && abs(dy) <= 1.25

    // T5 summons have the same owner line as the boss. Require the boss's name at the
    // same position and resolve the body below that name, even when the owner spawns late.
    fun find(owner: ArmorStand): LivingEntity? {
        val nearby = owner.level().getEntitiesOfClass(LivingEntity::class.java, owner.boundingBox.inflate(1.5, 6.0, 1.5))
        var label: ArmorStand? = null
        var type: Class<out LivingEntity>? = null
        for (stand in nearby) {
            if (stand !is ArmorStand || stand === owner || !stand.isAlive) continue
            if (!sameStack(stand.x - owner.x, stand.y - owner.y, stand.z - owner.z)) continue
            val text = stand.customName?.string ?: continue
            if (MobLabels.slayerOwner(text) != null || isSummon(text)) return null
            val found = bodyType(text) ?: continue
            if (label != null) return null
            label = stand
            type = found
        }

        // Older servers can send just the legacy owner stand.
        if (label == null && "Spawned by:" !in owner.name.string) return null
        val anchor = label ?: owner
        val body =
            nearby.singleOrNull { mob ->
                if (mob is ArmorStand || !mob.isAlive) return@singleOrNull false
                if (type != null && !type.isInstance(mob)) return@singleOrNull false
                if (mob is Player && (type == null || mob.uuid.version() == 4)) return@singleOrNull false
                val dx = anchor.x - mob.x
                val dz = anchor.z - mob.z
                dx * dx + dz * dz <= 0.6 * 0.6 && anchor.y in (mob.y - 0.25)..(mob.boundingBox.maxY + 2.25)
            } ?: return null
        if (body is Wolf && (body.isInvisible || isSummon(body.name.string))) return null
        return body
    }
}
