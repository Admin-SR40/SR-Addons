package com.sraddons.compatibility.skyblocker

import com.sraddons.mixin.skyblocker.RecipeButtonAccessor
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager

// COMPAT HEAD (SkyBlocker)
internal const val RECIPE_BOOK = "de.hysky.skyblocker.skyblock.itemlist.recipebook."

/** Present on the transformed class only if our optional recipe hooks applied. */
internal interface RecipeBookHook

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
