package com.sraddons.feature.quickswap

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.feature.cooldown.CooldownTracker
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import net.minecraft.client.input.KeyEvent
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import org.lwjgl.sdl.SDLMouse
import java.util.IdentityHashMap

internal fun swapText(
    key: String,
    vararg args: Any,
) = Component.translatable("sraddons.swap.$key", *args)

internal fun ItemStack.quickSwapId(): String? {
    if (isEmpty) return null
    val data = get(DataComponents.CUSTOM_DATA) ?: return null
    return swapId(data.copyTag().getString("id").orElse(""))
}

internal object QuickSwap {
    private val store = SwapStore(FabricLoader.getInstance().configDir.resolve("sraddons/quick-swap.json"))
    val data = store.load()
    private val notice = SystemToast.SystemToastId(3000L)

    fun save() {
        if (!store.save(data)) {
            SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(), notice, swapText("title"), swapText("save_error"))
        }
    }
}

internal class QuickSwapBar(
    private val screen: InventoryScreen,
) {
    // A click leaves a vanilla button focused. Space must never re-toggle it.
    private class BarButton(
        width: Int,
        label: Component,
        action: Button.OnPress,
    ) : Button.Plain(0, 0, width, 14, label, action, DEFAULT_NARRATION) {
        override fun keyPressed(event: KeyEvent): Boolean = event.key != InputConstants.KEY_SPACE && super.keyPressed(event)
    }

    private val mc = Minecraft.getInstance()
    private val data = QuickSwap.data
    private val space = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_SPACE)
    private val ids = IdentityHashMap<CustomData, String?>()
    private val hotbar = MutableList<String?>(9) { null }
    private val conflictHint = swapText("conflict").withColor(0xFF5555)
    private var conflictSlot: Slot? = null
    private var held = InputConstants.isKeyDown(InputConstants.KEY_SPACE)
    private var press: KeyEvent? = null

    // Reserve the longer label so toggling never shifts the adjacent hitboxes.
    private val toggleWidth = maxOf(mc.font.width(swapText("on")), mc.font.width(swapText("off"))) + 10
    private val toggle =
        BarButton(toggleWidth, Component.empty()) {
            if (screen.menu.carried.isEmpty) {
                data.enabled = !data.enabled
                QuickSwap.save()
                refresh()
            }
        }

    private val profile =
        BarButton(48, Component.empty()) {
            if (screen.menu.carried.isEmpty) {
                if (data.profiles.size > 1) {
                    data.cycle(1)
                    QuickSwap.save()
                    refresh()
                } else {
                    manage()
                }
            }
        }

    private val manage = swapText("manage").let { BarButton(mc.font.width(it) + 10, it) { manage() } }

    init {
        val y = screen.height - 5 - toggle.height
        manage.setPosition(screen.width - 5 - manage.width, y)
        profile.setPosition(manage.x - 2 - profile.width, y)
        toggle.setPosition(profile.x - 2 - toggle.width, y)

        val widgets = Screens.getWidgets(screen)
        widgets.filterIsInstance<BarButton>().forEach { widgets.remove(it) }
        widgets.add(toggle)
        widgets.add(profile)
        widgets.add(manage)
        toggle.setTooltip(Tooltip.create(swapText("usage")))
        manage.setTooltip(Tooltip.create(swapText("manage_hint")))
        refresh()
        // Capture the first press even if it goes to an edit box or an empty slot.
        ScreenKeyboardEvents.beforeKeyPress(screen).register { _, event ->
            if (event.key == InputConstants.KEY_SPACE) {
                press = if (held) null else event
                held = true
            }
        }
        ScreenKeyboardEvents.beforeKeyRelease(screen).register { _, event ->
            if (event.key == InputConstants.KEY_SPACE) {
                held = false
                press = null
            }
        }
    }

    private fun refresh() {
        toggle.message = if (data.enabled) swapText("on").withColor(0x55FF55) else swapText("off")
        profile.message = Component.literal(data.current.name)
        val hint = if (data.profiles.size == 1) "manage_hint" else "cycle"
        profile.setTooltip(Tooltip.create(Component.literal(data.current.name).append("\n").append(swapText(hint))))
    }

    private fun manage() {
        if (screen.menu.carried.isEmpty) mc.gui.setScreen(SwapEditor(screen))
    }

    fun preview(
        graphics: GuiGraphicsExtractor,
        slot: Slot,
    ) {
        conflictSlot = null
        val id = prepare(slot) ?: return
        when (val match = data.current.match(id, hotbar)) {
            null -> return
            SwapProfile.Conflict -> conflictSlot = slot
            is SwapProfile.Target -> previewMatches(graphics, slot, id, match)
        }
    }

    private fun previewMatches(
        graphics: GuiGraphicsExtractor,
        slot: Slot,
        id: String,
        match: SwapProfile.Target,
    ) {
        val destination = screen.menu.getSlot(InventoryMenu.USE_ROW_SLOT_START + match.index)
        if (slot === destination) {
            var found = false
            for (index in InventoryMenu.INV_SLOT_START until InventoryMenu.INV_SLOT_END) {
                val candidate = screen.menu.getSlot(index)
                if (!match.accepts(cachedId(candidate.item)) || !canSwap(candidate, destination)) continue
                highlight(graphics, candidate)
                found = true
            }
            if (!found) return
        } else {
            if (!match.accepts(id) || !canSwap(slot, destination)) return
            highlight(graphics, slot)
        }
        highlight(graphics, destination)
    }

    fun conflictHint(slot: Slot): Component? = conflictHint.takeIf { conflictSlot === slot }

    private fun highlight(
        graphics: GuiGraphicsExtractor,
        slot: Slot,
    ) {
        val rgb = if (CooldownTracker.isOnCooldown(slot.item)) 0xFFAA33 else 0x55FFCC
        graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x40000000 or rgb)
        graphics.outline(slot.x - 1, slot.y - 1, 18, 18, 0xFF000000.toInt() or rgb)
        // The inventory moves when the recipe book opens. Use the same transform as the outline.
        val bounds = ScreenRectangle(slot.x - 1, slot.y - 1, 18, 18)
        (graphics as SwapTooltipHost).sraddonsAvoidSlot(bounds.transformAxisAligned(graphics.pose()))
    }

    fun target(
        event: KeyEvent,
        slot: Slot,
    ): Int? {
        if (press !== event) return null
        press = null
        val modifiers = InputConstants.MOD_SHIFT or InputConstants.MOD_CONTROL or InputConstants.MOD_ALT or InputConstants.MOD_SUPER
        if (event.modifiers and modifiers != 0) return null
        val id = prepare(slot) ?: return null
        // A focused recipe button would reopen the book and shift the slots on a preview-only press.
        if (screen.focused is ImageButton && data.current.match(id, hotbar) != null) screen.clearFocus()
        // Hotbar hover is preview-only. Never choose an inventory item on the player's behalf.
        if (slot.index !in InventoryMenu.INV_SLOT_START until InventoryMenu.INV_SLOT_END) return null
        val target = data.current.hotbarSlot(id, hotbar) ?: return null
        if (!canSwap(slot, screen.menu.getSlot(InventoryMenu.USE_ROW_SLOT_START + target))) return null
        return target
    }

    // The preview and key press both resolve the live slots. Never act on a previous frame's target.
    private fun prepare(slot: Slot): String? {
        if (!data.enabled || slot.index !in InventoryMenu.INV_SLOT_START until InventoryMenu.USE_ROW_SLOT_END) return null
        val player = mc.player ?: return null
        if (slot.container !== player.inventory || !slot.isActive) return null
        if (mc.gui.screen() !== screen || mc.gui.overlay() != null || player.isSpectator || !player.isAlive) return null
        val menu = screen.menu
        if (player.containerMenu !== menu || menu !== player.inventoryMenu || !menu.carried.isEmpty) return null
        val id = cachedId(slot.item) ?: return null
        if (mc.options.keyInventory.matches(space) || isTyping()) return null
        // Screens can consume clicks before MouseHandler updates its pressed flags.
        val buttons = SDLMouse.SDL_BUTTON_LMASK or SDLMouse.SDL_BUTTON_MMASK or SDLMouse.SDL_BUTTON_RMASK
        if (SDLMouse.SDL_GetMouseState(null, null) and buttons != 0) return null
        for (index in hotbar.indices) hotbar[index] = cachedId(player.inventory.getItem(index))
        return id
    }

    private fun canSwap(
        source: Slot,
        destination: Slot,
    ): Boolean {
        val player = mc.player ?: return false
        return source.container === player.inventory && destination.container === player.inventory &&
            source.isActive && destination.isActive && source.mayPickup(player) && destination.mayPickup(player) &&
            destination.mayPlace(source.item) && source.mayPlace(destination.item)
    }

    // The recipe book handles Space before the inventory, and its search box is a nested widget.
    private fun isTyping(): Boolean =
        screen.children().any {
            (it !is RecipeBookComponent<*> || it.isVisible) && it.capturesInput()
        }

    // CustomData is immutable. Avoid copying full item tags every frame, including tags without an id.
    private fun cachedId(stack: ItemStack): String? {
        if (stack.isEmpty) return null
        val tag = stack.get(DataComponents.CUSTOM_DATA) ?: return null
        if (!ids.containsKey(tag)) {
            if (ids.size >= 64) ids.clear()
            ids[tag] = stack.quickSwapId()
        }
        return ids[tag]
    }
}
