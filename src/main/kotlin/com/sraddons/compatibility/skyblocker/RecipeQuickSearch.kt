package com.sraddons.compatibility.skyblocker

import com.mojang.blaze3d.platform.InputConstants
import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.utils.CommandKeyBinding
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import net.minecraft.client.input.InputWithModifiers

// COMPAT HEAD (SkyBlocker)
internal interface RecipeSearchScreen {
    fun sraddonsSearch(
        book: RecipeBookComponent<*>,
        input: InputWithModifiers,
    ): Boolean
}

internal interface RecipeSearchBook {
    fun sraddonsCraftingResults(): RecipeBookHook?
}

internal object RecipeQuickSearch {
    // SkyblockCraftingTab is a package-private record. Its results() component
    // keeps the live search, filter and page history for this particular book.
    private val results by lazy {
        try {
            val tab = Class.forName(RECIPE_BOOK + "SkyblockCraftingTab", false, javaClass.classLoader)
            tab.getDeclaredMethod("results").takeIf { it.trySetAccessible() }
        } catch (_: ReflectiveOperationException) {
            null
        } catch (_: LinkageError) {
            null
        }
    }

    fun available(): Boolean = results != null

    fun resultsOf(tab: Any?): RecipeBookHook? {
        val getter = results ?: return null
        if (!getter.declaringClass.isInstance(tab)) return null
        return try {
            getter.invoke(tab) as? RecipeBookHook
        } catch (_: ReflectiveOperationException) {
            null
        }
    }

    fun init() {
        if (!FabricLoader.getInstance().isModLoaded("skyblocker")) return
        val key =
            KeyMappingHelper.registerKeyMapping(
                KeyMapping("key.sraddons.recipe_search", InputConstants.KEY_U, CommandKeyBinding.CATEGORY_SR_ADDONS),
                KeyMappingContext.forScreen(InventoryScreen::class.java),
            )
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is InventoryScreen || screen !is RecipeSearchScreen) return@register
            val book = screen.children().firstOrNull { it is RecipeSearchBook } as? RecipeBookComponent<*> ?: return@register
            bind(screen, book, key)
        }
    }

    private fun bind(
        screen: InventoryScreen,
        book: RecipeBookComponent<*>,
        key: KeyMapping,
    ) {
        fun search(event: InputWithModifiers): Boolean {
            if (!SRConfig.settings.general.recipeQuickSearch || !available()) return false
            if ((screen as? SackDialogHost)?.sraddonsSacks?.isOpen() == true) return false
            if (screen.children().any { (it !== book || book.isVisible) && it.capturesInput() }) return false
            return (screen as RecipeSearchScreen).sraddonsSearch(book, event)
        }

        // Ignore repeats even if the press began in an edit box or over an empty slot.
        val binding = KeyMappingHelper.getBoundKeyOf(key)
        var held = binding.type == InputConstants.Type.KEYBOARD && !key.isUnbound && InputConstants.isKeyDown(binding.value)
        var consumed = false
        ScreenKeyboardEvents.allowKeyPress(screen).register { _, event ->
            if (!key.matches(event)) return@register true
            if (!held) {
                held = true
                consumed = search(event)
            }
            !consumed
        }
        ScreenKeyboardEvents.beforeKeyRelease(screen).register { _, event ->
            if (key.matches(event)) {
                held = false
                consumed = false
            }
        }
        ScreenKeyboardEvents.allowCharType(screen).register { _, _ -> !consumed }

        var pressed: Int? = null
        ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
            if (!key.matchesMouse(event) || !search(event)) return@register true
            pressed = event.button()
            false
        }
        ScreenMouseEvents.allowMouseDrag(screen).register { _, event, _, _ -> pressed != event.button() }
        ScreenMouseEvents.allowMouseRelease(screen).register { _, event ->
            if (pressed != event.button()) return@register true
            pressed = null
            false
        }
    }
}
// COMPAT END (SkyBlocker)
