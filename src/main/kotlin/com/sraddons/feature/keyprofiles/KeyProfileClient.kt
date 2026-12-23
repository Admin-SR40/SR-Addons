package com.sraddons.feature.keyprofiles

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.feature.partycommands.utils.CommandKeyBinding
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager

internal fun profileText(
    key: String,
    vararg args: Any,
) = Component.translatable("sraddons.profiles.$key", *args)

internal object KeyProfileClient {
    private const val PREFIX = "key.sraddons.profiles."
    private val logger = LogManager.getLogger("SR-Addons-KeyProfiles")
    private val notice = SystemToast.SystemToastId(2500L)
    private val mc get() = Minecraft.getInstance()
    private var store: KeyProfiles? = null
    private var openRequested = false

    private fun shortcut(id: String) =
        KeyMappingHelper.registerKeyMapping(
            KeyMapping(PREFIX + id, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.value, CommandKeyBinding.CATEGORY_SR_ADDONS),
        )

    fun init() {
        val menu = shortcut("menu")
        val previous = shortcut("previous")
        val next = shortcut("next")
        val shortcuts = listOf(menu, previous, next)
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen is KeyBindsScreen) {
                val profiles = profiles() ?: return@register
                ProfileBar.attach(screen, profiles)
                ScreenEvents.remove(screen).register { edit { it.save(snapshot()) } }
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (openRequested) {
                openRequested = false
                if (client.gui.screen() == null && client.player != null) open(null)
            }
            for (key in shortcuts) {
                if (!key.consumeClick()) continue
                while (key.consumeClick()) {
                    // Collapse repeated clicks into one switch per tick.
                }
                if (client.player == null || client.gui.screen() != null) continue
                when (key) {
                    menu -> open(null)
                    previous -> cycle(-1)
                    next -> cycle(1)
                }
            }
        }
    }

    // Defer the GUI until the command's chat screen has closed.
    fun requestOpen() {
        openRequested = true
    }

    fun open(
        parent: Screen?,
        choosing: Boolean = false,
    ) {
        val profiles = profiles() ?: return
        mc.gui.setScreen(ProfileScreen(parent, profiles, choosing))
    }

    fun bindings() = mc.options.keyMappings.filterNot { it.name.startsWith(PREFIX) }

    fun resetCandidates(keys: Array<KeyMapping>): Array<KeyMapping> {
        val globals = store?.globals ?: return keys
        return keys.filterNot { it.name.startsWith(PREFIX) || it.name in globals }.toTypedArray()
    }

    private fun snapshot() = bindings().associate { it.name to it.saveString() }

    fun profiles(): KeyProfiles? {
        store?.let { return it }
        return try {
            val file =
                FabricLoader
                    .getInstance()
                    .configDir
                    .resolve(KeyProfiles.FILE_NAME)
                    .toFile()
            KeyProfiles(file, snapshot()) { code -> InputConstants.getKey(code).name == code }.also { store = it }
        } catch (e: Exception) {
            reportError(e)
            null
        }
    }

    private fun reportError(error: Exception) {
        logger.error("Could not update keybind profiles", error)
        val reason = if (error is IllegalArgumentException) "invalid" else "io_error"
        SystemToast.addOrUpdate(mc.gui.toastManager(), notice, profileText("title"), profileText(reason))
    }

    fun edit(change: (KeyProfiles) -> Unit): Boolean {
        val profiles = profiles() ?: return false
        return try {
            change(profiles)
            true
        } catch (e: Exception) {
            reportError(e)
            false
        }
    }

    fun copy(name: String) = edit { it.create(name, snapshot()) }

    fun global(key: String) = edit { it.setGlobal(key, key !in it.globals, snapshot()) }

    fun switch(name: String) = apply { profiles, live -> profiles.switch(name, live) }

    fun cycle(step: Int) = apply { profiles, live -> profiles.cycle(step, live) }

    fun delete() = apply { profiles, live -> profiles.delete(live) }

    fun restore() = apply { profiles, live -> profiles.restore(live) }

    private fun apply(change: (KeyProfiles, Map<String, String>) -> Map<String, String>): Boolean =
        edit { profiles ->
            val keys = bindings()
            val target = change(profiles, keys.associate { it.name to it.saveString() })
            val changes =
                keys.mapNotNull { key ->
                    val code = target[key.name] ?: return@mapNotNull null
                    if (code == key.saveString()) return@mapNotNull null
                    key to InputConstants.getKey(code)
                }
            for ((key, binding) in changes) {
                // Drop pending input only for actions being rebound. Leave held movement keys alone.
                key.setDown(false)
                while (key.consumeClick()) {
                    // Never fire a previous profile's click under the new binding.
                }
                key.setKey(binding)
            }
            if (changes.isNotEmpty()) KeyMapping.resetMapping()
            mc.options.save()
            val conflicts =
                changes.count { (changed, _) ->
                    !changed.isUnbound && mc.options.keyMappings.any { it !== changed && it.same(changed) }
                }
            if (conflicts > 0 || mc.gui.screen() == null) {
                val body = if (conflicts > 0) profileText("conflicts", conflicts) else profileText("switched")
                SystemToast.addOrUpdate(mc.gui.toastManager(), notice, profileText("active", profiles.active), body)
            }
        }
}
