package com.sraddons.config

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.sraddons.util.GsonProvider
import com.sraddons.util.trySaveJsonAtomic
import org.apache.logging.log4j.Logger
import java.io.File
import java.nio.file.Files
import java.util.UUID

/** Call under SRConfig's lock. Never overwrite the source if making its backup failed. */
internal class ConfigStore(
    private val file: File,
    private val logger: Logger,
) {
    private var backupPending = false

    fun prepare(root: JsonObject): Boolean {
        backupPending = migrateAlerts(root)
        return backupPending
    }

    @IgnorableReturnValue
    fun save(data: SRConfig.SRConfigData): Boolean {
        if (backupPending) {
            try {
                val backup = file.resolveSibling("${file.name}.before-alert-rules-${UUID.randomUUID()}.bak")
                Files.copy(file.toPath(), backup.toPath())
                backupPending = false
                logger.info("Backed up original chat alert configuration to {}", backup.name)
            } catch (e: Exception) {
                logger.error("Cannot save migrated chat alerts until the original file is backed up", e)
                return false
            }
        }
        return trySaveJsonAtomic(file, GsonProvider.PRETTY, data, logger)
    }

    fun saveAlertRules(
        data: SRConfig.SRConfigData,
        rules: List<ChatAlertRule>,
    ): Boolean {
        if (rules.any { it.keyword.isBlank() || it.subtitle.isBlank() || it.cooldownTicks < 0 || it.durationTicks < 1 }) return false
        val snapshot = rules.toList()
        if (!save(data.copy(chatAlert = data.chatAlert.copy(entries = snapshot)))) return false
        // YACL keeps references to existing sections while a child screen is open.
        data.chatAlert.entries = snapshot
        return true
    }
}

private fun migrateAlerts(root: JsonObject): Boolean {
    val helper = root["helper"] as? JsonObject
    var changed = false
    for (name in listOf("chatAlert", "alertSounds")) {
        if (!root.has(name) && helper?.has(name) == true) {
            root.add(name, helper[name])
            changed = true
        }
        if (root.has(name) && root[name] !is JsonObject) {
            root.remove(name)
            changed = true
        }
    }
    val oldSounds = (root["alertSounds"] as? JsonObject)?.remove("keywords")
    if (oldSounds != null) changed = true
    val chat = root["chatAlert"] as? JsonObject ?: return changed
    val entries = chat["entries"] ?: return changed
    if (entries !is JsonArray) {
        chat.remove("entries")
        return true
    }

    val sounds =
        (oldSounds as? JsonObject)
            ?.entrySet()
            ?.associate { (key, value) -> key.trim().lowercase() to readSound(value) }
            .orEmpty()
    val converted = JsonArray(entries.size())
    for (item in entries) {
        val rule =
            when {
                item is JsonObject -> {
                    readRule(item)
                }

                item.isJsonPrimitive && item.asJsonPrimitive.isString -> {
                    val old = ChatAlertRule.fromLegacy(item.asString)
                    old?.copy(sound = sounds[old.keyword.lowercase()])
                }

                else -> {
                    null
                }
            }
        if (rule == null) {
            // A broken row remains in the backup without resetting unrelated sections.
            changed = true
            continue
        }
        val encoded = GsonProvider.PLAIN.toJsonTree(rule)
        if (item != encoded) changed = true
        converted.add(encoded)
    }
    if (changed) chat.add("entries", converted)
    return changed
}

private fun readRule(item: JsonObject): ChatAlertRule? =
    try {
        val fields = item.deepCopy()
        val sound = readSound(fields.remove("sound"))
        // Only the legacy field uses seconds. A saved tick value must never be converted again.
        val seconds = fields.remove("cooldown")
        if (!fields.has("cooldownTicks") && seconds != null) {
            fields.addProperty("cooldownTicks", ChatAlertRule.legacyCooldownTicks(seconds.asString.toInt()))
        }
        val rule = GsonProvider.PLAIN.fromJson(fields, ChatAlertRule::class.java)
        rule
            .copy(
                keyword = rule.keyword.trim(),
                subtitle = rule.subtitle.trim(),
                cooldownTicks = rule.cooldownTicks.coerceAtLeast(0),
                durationTicks = rule.durationTicks.takeIf { it > 0 } ?: ChatAlertRule.DEFAULT_DURATION_TICKS,
                sound = sound,
            ).takeIf { it.keyword.isNotEmpty() && it.subtitle.isNotEmpty() }
    } catch (_: RuntimeException) {
        null
    }

private fun readSound(item: JsonElement?): AlertSound? =
    try {
        (item as? JsonObject)
            ?.let { GsonProvider.PLAIN.fromJson(it, AlertSound::class.java) }
            ?.takeIf { it.id.isNotBlank() }
            ?.bounded()
    } catch (_: RuntimeException) {
        null
    }
