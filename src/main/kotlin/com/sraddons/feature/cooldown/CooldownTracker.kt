package com.sraddons.feature.cooldown

import com.sraddons.config.SRConfig
import com.sraddons.feature.helper.RagnarockCast
import com.sraddons.feature.partycommands.utils.noControlCodes
import com.sraddons.util.SoundPacketHandler
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.Util
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import java.util.EnumMap
import java.util.IdentityHashMap

internal object CooldownTracker {
    private val config get() = SRConfig.settings.cooldown
    val enabled: Boolean get() = config.enabled
    private val timers = CooldownTimers()
    private var soloMage = false
    private val abilities = IdentityHashMap<CustomData, Ability?>()
    private val reviveIcons = EnumMap<Ability, ItemStack>(Ability::class.java)
    private var lastTitle: Component? = null
    private var petMenu = PetMenu.OTHER

    // Data components are immutable. Avoid copying the NBT of every rendered item every frame.
    private fun ability(stack: ItemStack): Ability? {
        val data = stack.get(DataComponents.CUSTOM_DATA) ?: return null
        if (abilities.containsKey(data)) return abilities[data]
        if (abilities.size >= 128) abilities.clear()
        val tag = data.copyTag()
        val id = tag.getString("id").orElse("")
        val skill =
            if (id == "PET") {
                PetMenu.petAbility(tag.getString("petInfo").orElse(""))
            } else {
                Ability.primary(id)
            }
        abilities[data] = skill
        return skill
    }

    fun isOnCooldown(stack: ItemStack): Boolean {
        if (!enabled || timers.empty || stack.isEmpty) return false
        return timers.itemOnCooldown(ability(stack) ?: return false, Util.getMillis())
    }

    fun init() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ ->
            timers.reset()
            soloMage = false
            lastTitle = null
            abilities.clear()
            reviveIcons.clear()
        }
        ClientTickEvents.END_CLIENT_TICK.register {
            if (!enabled) {
                if (!timers.empty || abilities.isNotEmpty() || reviveIcons.isNotEmpty()) {
                    timers.reset()
                    abilities.clear()
                    reviveIcons.clear()
                }
            } else if (!timers.empty) {
                timers.expire(Util.getMillis())
            }
        }
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!enabled) return@register
            val text = message.string.noControlCodes.trim()
            if (overlay) {
                Ability.fromActionBar(text)?.let { confirmClick(it) }
            } else if (text == MageReduction.SOLO_MESSAGE) {
                soloMage = true
            } else {
                when (val skill = Ability.fromChat(text)) {
                    Ability.SOS -> confirmClick(skill)
                    null -> Unit
                    else -> activate(skill)
                }
            }
        }
        SoundPacketHandler.register { packet ->
            if (!enabled) return@register
            val id =
                packet.sound
                    .value()
                    .location
                    .toString()
            Ability.fromSound(id, packet.pitch, packet.volume)?.let { confirmClick(it) }
        }
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.HOTBAR,
            Identifier.fromNamespaceAndPath("sraddons", "mask_cooldown"),
        ) { graphics, _ -> drawHotbar(graphics) }
    }

    fun onClick(left: Boolean) {
        if (!enabled) return
        val held = Minecraft.getInstance().player?.mainHandItem ?: return
        val skill =
            when (val primary = ability(held)) {
                Ability.GRAVITY_STORM -> if (left) Ability.GRAVITY_STORM else Ability.CELLS_ALIGNMENT
                Ability.ICE_SPRAY, Ability.TUBA, Ability.SOS -> if (left) return else primary
                else -> return
            }
        timers.expect(skill, Util.getMillis())
    }

    private fun confirmClick(skill: Ability) {
        if (timers.consumeClick(skill, Util.getMillis())) activate(skill)
    }

    fun onRagnarock(phase: RagnarockCast.Phase) {
        if (!enabled) return
        // Strength begins on success, even when the windup already started the cooldown.
        if (phase == RagnarockCast.Phase.SUCCESS) timers.startBuff(Ability.RAGNAROCK, Util.getMillis())
        activate(Ability.RAGNAROCK, if (phase == RagnarockCast.Phase.WINDUP) 0L else 3_000L)
    }

    private fun activate(
        skill: Ability,
        elapsed: Long = 0,
    ) {
        val now = Util.getMillis()
        if (timers.current(skill, now) != null) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        // Rekindle belongs to the player. It needs neither an inventory item nor a Mage adjustment.
        if (skill == Ability.PHOENIX) {
            timers.start(skill, now, skill.baseSeconds * 1_000L)
            return
        }
        val required = if (skill == Ability.CELLS_ALIGNMENT) Ability.GRAVITY_STORM else skill
        val slot = if (skill.isMask) EquipmentSlot.HEAD else EquipmentSlot.MAINHAND
        // The player may have switched slots before receiving the acknowledgement.
        val item =
            player.getItemBySlot(slot).takeIf { ability(it) == required }
                ?: player.inventory.nonEquipmentItems.firstOrNull { ability(it) == required }
                ?: player.containerMenu.carried.takeIf { ability(it) == required }
        // A confirmed revive can arrive between the helmet removal and its destination slot update.
        if (item == null && !skill.isMask) return
        if (item != null && skill.isMask) reviveIcons[skill] = item.copyWithCount(1)
        val lines =
            item
                ?.get(DataComponents.LORE)
                ?.lines()
                ?.asSequence()
                ?.map { it.string } ?: emptySequence()
        val base = skill.cooldownMillis(lines)
        val tab =
            player.connection.listedOnlinePlayers
                .asSequence()
                .mapNotNull { it.tabListDisplayName?.string }
        val reduction = MageReduction.percent(tab, player.gameProfile.name(), soloMage)
        timers.start(skill, now, base * (100 - reduction) / 100, elapsed)
    }

    // Read the real slots after the hotbar. Item decoration callbacks may receive copied stacks.
    private fun drawHotbar(graphics: GuiGraphicsExtractor) {
        if (!enabled || timers.empty) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (player.isSpectator || mc.cameraEntity !== player) return
        val center = graphics.guiWidth() / 2
        val y = graphics.guiHeight() - 19
        val now = Util.getMillis()
        for (index in 0 until Inventory.getSelectionSize()) {
            drawItem(graphics, player.inventory.getItem(index), center - 88 + index * 20, y, now)
        }
        val offhand = if (player.mainArm == HumanoidArm.RIGHT) center - 117 else center + 101
        drawItem(graphics, player.offhandItem, offhand, y, now)

        if (!config.equippedMask && !config.showReviveTimers) return
        val helmet = player.getItemBySlot(EquipmentSlot.HEAD)
        val worn = ability(helmet)
        // Leave room for either offhand and the attack indicator. Wrap on narrow screens.
        val width = graphics.guiWidth()
        val start = minOf(center + 122, width - 18)
        var x = start
        var row = if (start < center + 122) y - 24 else y
        timers.forEachRevive(now, config.showReviveTimers, worn) { skill, window ->
            if (x + 18 > width) {
                x = start
                row -= 18
            }
            val icon = if (skill == worn) helmet else reviveIcons[skill]
            if (icon != null) {
                graphics.item(icon, x, row)
            } else {
                graphics.fill(x, row, x + 16, row + 16, 0x90000000.toInt())
            }
            drawTimer(graphics, x, row, window, now)
            // The server may report a revive before it has sent the mask or pet icon.
            if (icon == null) drawReviveLabel(graphics, x, row, skill)
            x += 18
        }
    }

    private fun drawReviveLabel(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        skill: Ability,
    ) {
        when (skill) {
            Ability.BONZO -> drawTimeText(graphics, x, y, "Bon", 0xFFFF88EE.toInt(), topLeft = true)
            Ability.SPIRIT -> drawTimeText(graphics, x, y, "Spi", 0xFF55FFFF.toInt(), topLeft = true)
            Ability.PHOENIX -> drawTimeText(graphics, x, y, "Phx", 0xFFFFAA00.toInt(), topLeft = true)
            else -> Unit
        }
    }

    fun drawSlot(
        graphics: GuiGraphicsExtractor,
        slot: Slot,
    ) {
        if (!enabled || !slot.hasItem()) return
        val needPhoenix = config.showReviveTimers && !reviveIcons.containsKey(Ability.PHOENIX)
        if (timers.empty && !needPhoenix) return
        val mc = Minecraft.getInstance()
        val now = Util.getMillis()
        if (slot.container === mc.player?.inventory) {
            if (!timers.empty) drawItem(graphics, slot.item, slot.x, slot.y, now)
            return
        }
        val window = timers.current(Ability.PHOENIX, now)
        if (window == null && !needPhoenix) return
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return
        val chest = screen.menu as? ChestMenu ?: return
        if (slot.container !== chest.container) return
        if (lastTitle !== screen.title) {
            lastTitle = screen.title
            petMenu = PetMenu.fromTitle(screen.title.string)
        }
        val index = slot.containerSlot
        if (!petMenu.isCandidate(index)) return
        val stack = slot.item
        val phoenix = ability(stack) == Ability.PHOENIX
        if (!petMenu.showsRekindle(stack.hoverName.string, phoenix)) return
        // The two menu shortcuts can show the timer even when the selected pet is not a Phoenix.
        if (needPhoenix && (phoenix || petMenu == PetMenu.PETS)) reviveIcons[Ability.PHOENIX] = stack.copyWithCount(1)
        if (window != null) drawTimer(graphics, slot.x, slot.y, window, now)
    }

    private fun drawItem(
        graphics: GuiGraphicsExtractor,
        stack: ItemStack,
        x: Int,
        y: Int,
        now: Long,
    ) {
        if (stack.isEmpty) return
        val skill = ability(stack) ?: return
        if (config.showReviveTimers && (skill.isMask || skill == Ability.PHOENIX) && !reviveIcons.containsKey(skill)) {
            reviveIcons[skill] = stack.copyWithCount(1)
        }
        val gyro = skill == Ability.GRAVITY_STORM
        timers.current(skill, now)?.let { drawTimer(graphics, x, y, it, now, left = gyro) }
        if (gyro) {
            timers.current(Ability.CELLS_ALIGNMENT, now)?.let { drawTimer(graphics, x, y, it, now, right = true) }
        } else if (skill.buffSeconds > 0 && config.showBuffDuration) {
            val text = timers.buffText(skill, now) ?: return
            drawTimeText(graphics, x, y, text, 0xFF55FF55.toInt(), topLeft = true)
        }
    }

    private fun drawTimer(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        window: CooldownTimers.Window,
        now: Long,
        left: Boolean = false,
        right: Boolean = false,
    ) {
        if (config.shading) {
            val start = if (right) x + 8 else x
            val end = if (left) x + 8 else x + 16
            graphics.fill(start, y + 16 - window.shadeHeight(now), end, y + 16, 0x88000000.toInt())
        }
        val color = if (left) 0xFFD8B4FF.toInt() else 0xFFFFFFFF.toInt()
        drawTimeText(graphics, x, y, window.seconds(now).toString(), color, topLeft = left)
    }

    private fun drawTimeText(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        text: String,
        color: Int,
        topLeft: Boolean,
    ) {
        val font = Minecraft.getInstance().font
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(0.75f)
        graphics.text(font, text, if (topLeft) 0 else 21 - font.width(text), if (topLeft) 0 else 12, color, true)
        pose.popMatrix()
    }
}
