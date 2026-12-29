package com.sraddons.feature.quickswap

import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.sraddons.util.GsonProvider
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

internal fun swapId(raw: String): String? =
    when {
        raw.isBlank() || raw != raw.trim() || raw.any { it.isISOControl() } -> null
        raw == "STARRED_ICE_SPRAY_WAND" -> "ICE_SPRAY_WAND"
        else -> raw
    }

internal class SwapProfile(
    var name: String,
    val groups: MutableList<MutableSet<String>> = mutableListOf(linkedSetOf()),
) {
    // Keep groups as ordered arrays of IDs. Labels only affect the editor.
    val groupNames = mutableMapOf<Int, String>()

    fun renameGroup(
        index: Int,
        raw: String,
    ): Boolean {
        val label = raw.trim()
        if (index !in groups.indices || (label.isNotEmpty() && !validLabel(label))) return false
        if (label.isEmpty()) groupNames.remove(index) else groupNames[index] = label
        return true
    }

    fun removeGroup(index: Int) {
        if (groups.size <= 1 || index !in groups.indices) return
        groups.removeAt(index)
        groupNames.remove(index)
        for (i in index until groups.size) {
            groupNames.remove(i + 1)?.let { groupNames[i] = it }
        }
    }

    fun toggle(
        group: Int,
        id: String,
    ): Boolean {
        val items = groups.getOrNull(group) ?: return false
        val key = swapId(id) ?: return false
        if (groups.any { it !== items && key in it }) return false
        return items.remove(key) || items.add(key)
    }

    sealed interface Match

    data object Conflict : Match

    inner class Target(
        val index: Int,
        private val item: String,
        private val group: Set<String>,
    ) : Match {
        fun accepts(id: String?): Boolean {
            val candidate = id?.let(::swapId) ?: return false
            return candidate != item && candidate in group && groups.none { it !== group && candidate in it }
        }
    }

    // Resolve the group once, even when previewing all 27 inventory slots from the hotbar.
    fun match(
        id: String,
        hotbar: List<String?>,
    ): Match? {
        val source = swapId(id) ?: return null
        val group = groups.singleOrNull { source in it } ?: return null
        var match: Target? = null
        for ((index, raw) in hotbar.withIndex()) {
            val target = raw?.let(::swapId) ?: continue
            if (target !in group) continue
            if (index > 8 || groups.any { it !== group && target in it }) return null
            if (match != null) return Conflict
            match = Target(index, target, group)
        }
        return match
    }

    fun hotbarSlot(
        id: String,
        hotbar: List<String?>,
    ): Int? {
        val target = match(id, hotbar) as? Target ?: return null
        return target.index.takeIf { target.accepts(id) }
    }
}

private fun validLabel(label: String): Boolean =
    label.length in 1..SwapProfiles.MAX_NAME_LENGTH &&
        label == label.trim() &&
        label.none { it.isISOControl() || it == '§' }

internal class SwapProfiles(
    var enabled: Boolean = false,
    var active: Int = 0,
    val profiles: MutableList<SwapProfile> =
        mutableListOf(
            SwapProfile("Default", mutableListOf(linkedSetOf("GYROKINETIC_WAND", "RAGNAROCK_AXE", "ICE_SPRAY_WAND"))),
        ),
) {
    companion object {
        const val MAX_NAME_LENGTH = 32
    }

    val current: SwapProfile get() = profiles[active]

    fun cycle(step: Int) {
        active = (active.toLong() + step).mod(profiles.size)
    }

    fun create(
        name: String,
        copyCurrent: Boolean = false,
    ): Boolean {
        val label = name.trim()
        if (!validLabel(label) || profiles.any { it.name.equals(label, ignoreCase = true) }) return false
        val profile =
            if (copyCurrent) {
                SwapProfile(label, current.groups.mapTo(mutableListOf()) { LinkedHashSet(it) }).also {
                    it.groupNames.putAll(current.groupNames)
                }
            } else {
                SwapProfile(label)
            }
        profiles.add(profile)
        active = profiles.lastIndex
        return true
    }

    fun rename(name: String): Boolean {
        val label = name.trim()
        if (!validLabel(label) || profiles.any { it !== current && it.name.equals(label, ignoreCase = true) }) return false
        current.name = label
        return true
    }

    fun delete(): Boolean {
        if (profiles.size <= 1) return false
        profiles.removeAt(active)
        active %= profiles.size
        return true
    }
}

/** Separate from keybind profiles. Keep a damaged file intact until the user makes an edit. */
internal class SwapStore(
    val path: Path,
) {
    private val gson =
        GsonProvider.PRETTY
            .newBuilder()
            .setStrictness(Strictness.STRICT)
            .create()
    private var backupNeeded = false

    fun load(): SwapProfiles {
        backupNeeded = false
        if (Files.notExists(path)) return SwapProfiles()
        return try {
            val root = Files.newBufferedReader(path).use { gson.fromJson(it, JsonObject::class.java) }
            val enabled = root["enabled"].asJsonPrimitive
            val active = root["active"].asJsonPrimitive
            require(enabled.isBoolean && active.isNumber)
            val profiles =
                root.getAsJsonArray("profiles").mapTo(mutableListOf()) { entry ->
                    val profile = entry.asJsonObject
                    val name = profile["name"].asJsonPrimitive
                    require(name.isString)
                    val groups = mutableListOf<MutableSet<String>>()
                    for (group in profile.getAsJsonArray("groups")) {
                        val ids = linkedSetOf<String>()
                        for (item in group.asJsonArray) {
                            require(item.asJsonPrimitive.isString)
                            require(ids.add(requireNotNull(swapId(item.asString))))
                        }
                        groups.add(ids)
                    }
                    SwapProfile(name.asString, groups).also { restored ->
                        // Missing or malformed optional labels must never reset valid bindings.
                        val names = profile["groupNames"] as? JsonObject
                        for ((key, value) in names?.entrySet().orEmpty()) {
                            val index = key.toIntOrNull() ?: continue
                            if (value.isJsonPrimitive && value.asJsonPrimitive.isString) restored.renameGroup(index, value.asString)
                        }
                    }
                }
            SwapProfiles(enabled.asBoolean, active.asString.toInt(), profiles).also { validate(it) }
        } catch (_: Exception) {
            backupNeeded = true
            SwapProfiles()
        }
    }

    private fun validate(data: SwapProfiles) {
        require(data.active in data.profiles.indices)
        val names = sortedSetOf(String.CASE_INSENSITIVE_ORDER)
        for (profile in data.profiles) {
            require(validLabel(profile.name) && names.add(profile.name))
            require(profile.groups.isNotEmpty())
            require(profile.groupNames.all { (index, label) -> index in profile.groups.indices && validLabel(label) })
            val seen = mutableSetOf<String>()
            for (group in profile.groups) {
                require(group.all { id -> swapId(id) == id && seen.add(id) })
            }
        }
    }

    fun save(data: SwapProfiles): Boolean =
        try {
            validate(data)
            val dir = path.toAbsolutePath().parent
            Files.createDirectories(dir)
            val temp = Files.createTempFile(dir, path.fileName.toString(), ".tmp")
            try {
                Files.newBufferedWriter(temp).use { gson.toJson(data, it) }
                if (backupNeeded && Files.exists(path)) {
                    require(Files.isRegularFile(path))
                    Files.copy(path, dir.resolve("${path.fileName}.${UUID.randomUUID()}.bak"))
                    backupNeeded = false
                }
                Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
                true
            } finally {
                Files.deleteIfExists(temp)
            }
        } catch (_: Exception) {
            false
        }
}
