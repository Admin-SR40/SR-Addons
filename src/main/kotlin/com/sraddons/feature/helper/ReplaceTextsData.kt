package com.sraddons.feature.helper

import com.google.gson.reflect.TypeToken
import com.sraddons.util.GsonProvider
import com.sraddons.util.trySaveJsonAtomic
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import java.io.File

object ReplaceTextsData {
    private val LOGGER = LogManager.getLogger("SR-Addons-ReplaceTexts")
    private val GSON = GsonProvider.PRETTY
    private val FILE =
        File(
            FabricLoader.getInstance().configDir.toFile(),
            "sraddons-replace-texts.json",
        )

    fun load(): Map<String, String>? {
        if (!FILE.exists()) return emptyMap()
        return try {
            val data = GSON.fromJson(FILE.readText(), object : TypeToken<LinkedHashMap<String, String?>>() {})
            requireNotNull(data).mapValues { requireNotNull(it.value) }
        } catch (e: Exception) {
            LOGGER.error("Failed to load replace-texts data", e)
            null
        }
    }

    fun save(data: Map<String, String>): Boolean = trySaveJsonAtomic(FILE, GSON, data, LOGGER)
}
