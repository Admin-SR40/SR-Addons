package com.sraddons.compatibility.skyblocker

import com.sraddons.mixin.skyblocker.RecipeButtonAccessor
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.world.item.ItemStack
import org.apache.logging.log4j.LogManager

// COMPAT HEAD (SkyBlocker)
internal const val RECIPE_BOOK = "de.hysky.skyblocker.skyblock.itemlist.recipebook."

/** Present on the transformed class only if our optional recipe hooks applied. */
internal interface RecipeBookHook {
    fun sraddonsOpen(
        recipes: List<*>,
        stack: ItemStack,
    )
}

internal object SkyblockerSupport {
    enum class Status(
        val book: Boolean = false,
        val sacks: Boolean = false,
    ) {
        MISSING,
        INCOMPATIBLE,
        DISABLED,
        NO_SACK_DATA(book = true),
        READY(book = true, sacks = true),
    }

    private val logger = LogManager.getLogger("SR-Addons")
    private val installed get() = FabricLoader.getInstance().isModLoaded("skyblocker")

    // These classes belong to an optional mod. Resolve methods once, never cache
    // repository items across a reload, and keep NEU variants (pets, books, runes).
    private class Repository {
        private val type = Class.forName("de.hysky.skyblocker.skyblock.itemlist.ItemRepository", false, javaClass.classLoader)
        val ready = type.getMethod("filesImported")
        val recipes = type.getMethod("getRecipesAndUsages", ItemStack::class.java)
        val item = type.getMethod("getItemStack", String::class.java)
        val stack = item.returnType.getMethod("getStackOrThrow")
        val name = Class.forName("de.hysky.skyblocker.injected.SkyblockerStack").getMethod("getNeuName")
    }

    private val repository by lazy { if (installed) lookup { Repository() } else null }
    private var warned = false

    fun canBrowse(): Boolean = repository != null

    fun canSearch(): Boolean =
        canBrowse() && RecipeSearchScreen::class.java.isAssignableFrom(InventoryScreen::class.java) &&
            lookup {
                val book = Class.forName(RECIPE_BOOK + "SkyblockRecipeBookComponent", false, javaClass.classLoader)
                RecipeSearchBook::class.java.isAssignableFrom(book) && RecipeQuickSearch.available()
            } == true

    private inline fun <T> lookup(block: () -> T): T? =
        try {
            block()
        } catch (e: ReflectiveOperationException) {
            unavailable(e)
        } catch (e: LinkageError) {
            unavailable(e)
        }

    private fun unavailable(error: Throwable): Nothing? {
        if (!warned) logger.warn("SkyBlocker item lookup unavailable", error)
        warned = true
        return null
    }

    fun neuId(stack: ItemStack): String? {
        val api = repository ?: return null
        if (stack.isEmpty || !api.name.declaringClass.isInstance(stack)) return null
        return lookup { (api.name.invoke(stack) as? String)?.takeIf { it.isNotBlank() } }
    }

    fun item(id: String): ItemStack? {
        val api = repository ?: return null
        return lookup {
            val entry = api.item.invoke(null, id) ?: return null
            (api.stack.invoke(entry) as? ItemStack)?.takeUnless { it.isEmpty }
        }
    }

    fun recipes(stack: ItemStack): List<*>? {
        val api = repository ?: return null
        if (neuId(stack) == null) return null
        return lookup {
            if (api.ready.invoke(null) == true) api.recipes.invoke(null, stack) as? List<*> else null
        }
    }

    private val hooks by lazy {
        val loader = javaClass.classLoader
        RecipeBookHook::class.java.isAssignableFrom(Class.forName(RECIPE_BOOK + "SkyblockRecipeResults", false, loader)) &&
            RecipeButtonAccessor::class.java.isAssignableFrom(Class.forName(RECIPE_BOOK + "SkyblockRecipeResultButton", false, loader))
    }

    fun status(): Status {
        if (!installed) return Status.MISSING
        return try {
            when {
                !hooks -> Status.INCOMPATIBLE
                !flag("general", "itemList", "enableRecipeBook") -> Status.DISABLED
                sackIds().isEmpty() -> Status.NO_SACK_DATA
                else -> Status.READY
            }
        } catch (e: ReflectiveOperationException) {
            logger.warn("SkyBlocker recipe book API unavailable", e)
            Status.INCOMPATIBLE
        } catch (e: LinkageError) {
            logger.warn("SkyBlocker recipe book hooks unavailable", e)
            Status.INCOMPATIBLE
        }
    }

    fun priceLookupEnabled(): Boolean =
        try {
            installed && flag("helpers", "itemPrice", "enableItemPriceLookup")
        } catch (e: ReflectiveOperationException) {
            logger.warn("SkyBlocker price lookup settings unavailable", e)
            false
        }

    private fun flag(
        category: String,
        section: String,
        name: String,
    ): Boolean {
        val config = Class.forName("de.hysky.skyblocker.config.SkyblockerConfigManager").getMethod("get").invoke(null)
        val group = config.javaClass.getField(category).get(config)
        val settings = group.javaClass.getField(section).get(group)
        return settings.javaClass.getField(name).getBoolean(settings)
    }

    // SkyBlocker populates its NEU set asynchronously. Retry empty results and
    // keep the first loaded set so hover rendering needs no reflective calls.
    private var loadedSacks: Set<*>? = null
    private val getIds by lazy {
        try {
            Class.forName("de.hysky.skyblocker.skyblock.SackItemAutocomplete").getMethod("getSackItemIds")
        } catch (e: ReflectiveOperationException) {
            logger.warn("SkyBlocker sack lookup unavailable", e)
            null
        }
    }

    fun sackIds(): Set<*> {
        loadedSacks?.let { return it }
        if (!installed) return emptySet<String>()
        return try {
            val ids = getIds?.invoke(null) as? Set<*> ?: emptySet<String>()
            if (ids.isNotEmpty()) loadedSacks = ids
            ids
        } catch (e: ReflectiveOperationException) {
            logger.warn("Could not read SkyBlocker sack items", e)
            emptySet<String>().also { loadedSacks = it }
        }
    }
}
// COMPAT END (SkyBlocker)
