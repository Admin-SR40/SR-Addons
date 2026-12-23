package com.sraddons.feature.keyprofiles

import com.google.gson.JsonIOException
import com.google.gson.Strictness
import com.sraddons.util.GsonProvider
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

private typealias Bindings = Map<String, String>

/**
 * Owned by the client thread. A binding maps a translation key to KeyMapping.saveString().
 * The controller excludes its own shortcuts from every live snapshot.
 */
internal class KeyProfiles(
    private val file: File,
    live: Bindings,
    private val validCode: (String) -> Boolean = { true },
) {
    companion object {
        const val FILE_NAME = "sraddons-keybinds.json"
        const val MAX_NAME_LENGTH = 32
        private const val VERSION = 1
        private val gson =
            GsonProvider.PRETTY
                .newBuilder()
                .setStrictness(Strictness.STRICT)
                .create()
    }

    private data class State(
        val version: Int,
        val original: Bindings,
        val active: String,
        val profiles: Map<String, Bindings>,
        val globals: Set<String>,
    )

    private var state: State

    init {
        if (Files.notExists(file.toPath())) {
            val original = live.toMap()
            state = State(VERSION, original, "Default", mapOf("Default" to original), emptySet())
            write(state)
        } else {
            state = read()
            // Vanilla may have changed options.txt outside the profiles UI.
            save(live)
        }
    }

    val active: String get() = state.active
    val names: List<String> get() = state.profiles.keys.toList()
    val globals: Set<String> get() = state.globals.toSet()

    private fun validLabel(name: String): Boolean =
        name.isNotEmpty() &&
            name.length <= MAX_NAME_LENGTH &&
            name == name.trim() &&
            name.none { it.isISOControl() || it == '§' }

    private fun find(name: String): String? {
        val trimmed = name.trim()
        return state.profiles.keys.firstOrNull { it.equals(trimmed, ignoreCase = true) }
    }

    fun validName(name: String): Boolean = validLabel(name.trim()) && find(name) == null

    // Seed a newly installed action in every profile once. Merging also preserves bindings
    // for temporarily absent mods, including when the user copies the active profile.
    private fun capture(
        live: Bindings,
        toggled: String? = null,
    ): State =
        state.copy(
            profiles =
                state.profiles.mapValues { (name, saved) ->
                    val changes =
                        live.filter { (key, value) ->
                            val editable = name == active && (key == toggled || key !in state.globals)
                            key !in saved || (editable && saved[key] != value)
                        }
                    if (changes.isEmpty()) saved else saved + changes
                },
        )

    fun save(live: Bindings) {
        commit(capture(live))
    }

    fun create(
        name: String,
        live: Bindings,
    ) {
        require(validName(name))
        val label = name.trim()
        val saved = capture(live)
        val copy = saved.profiles.getValue(active) + live
        commit(saved.copy(active = label, profiles = saved.profiles + (label to copy)))
    }

    fun rename(name: String) {
        val label = name.trim()
        require(validLabel(label) && (find(label) ?: active) == active)
        val renamed = state.profiles.mapKeys { (old, _) -> if (old == active) label else old }
        commit(state.copy(active = label, profiles = renamed))
    }

    fun setGlobal(
        key: String,
        global: Boolean,
        live: Bindings,
    ) {
        require(key in live)
        if ((key in state.globals) == global) return
        // Preserve each other profile's previous binding while this key is shared.
        val keys = if (global) state.globals + key else state.globals - key
        commit(capture(live, toggled = key).copy(globals = keys))
    }

    private fun project(
        bindings: Bindings,
        live: Bindings,
    ): Bindings =
        live.mapValues { (key, value) ->
            if (key in state.globals) value else bindings[key] ?: value
        }

    fun preview(
        name: String,
        live: Bindings,
    ): Bindings {
        val target = requireNotNull(find(name))
        return if (target == active) live.toMap() else project(state.profiles.getValue(target), live)
    }

    fun switch(
        name: String,
        live: Bindings,
    ): Bindings {
        val target = requireNotNull(find(name))
        val result = preview(target, live)
        commit(capture(live).copy(active = target))
        return result
    }

    fun cycle(
        step: Int,
        live: Bindings,
    ): Bindings {
        val order = names
        val next = (order.indexOf(active).toLong() + step).mod(order.size)
        return switch(order[next], live)
    }

    fun delete(live: Bindings): Bindings {
        val order = names
        require(order.size > 1)
        val target = order[(order.indexOf(active) + 1) % order.size]
        val result = preview(target, live)
        commit(state.copy(active = target, profiles = capture(live).profiles - active))
        return result
    }

    fun restore(live: Bindings): Bindings {
        val result = project(state.original, live)
        save(result)
        return result
    }

    // Only publish a transition once the old profile and the new selection are safely on disk.
    private fun commit(next: State) {
        if (next == state) return
        write(next)
        state = next
    }

    private fun read(): State =
        try {
            val saved = file.bufferedReader().use { gson.fromJson(it, State::class.java) }
            require(saved.version == VERSION && saved.active in saved.profiles)
            val labels = sortedSetOf(String.CASE_INSENSITIVE_ORDER)
            require(saved.profiles.keys.all { validLabel(it) && labels.add(it) })
            require(saved.globals.none { it.isBlank() })
            for (bindings in saved.profiles.values + saved.original) {
                require(bindings.all { (key, code) -> key.isNotBlank() && code.isNotBlank() && validCode(code) })
            }
            saved
        } catch (e: RuntimeException) {
            throw IOException("Invalid keybind profiles in ${file.name}", e)
        }

    private fun write(next: State) {
        val path = file.toPath().toAbsolutePath()
        Files.createDirectories(path.parent)
        val temp = Files.createTempFile(path.parent, file.name, ".tmp")
        try {
            Files.newBufferedWriter(temp).use { gson.toJson(next, it) }
            Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: JsonIOException) {
            throw IOException("Failed to write ${file.name}", e)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}
