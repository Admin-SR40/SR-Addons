package com.sraddons.feature.keyprofiles

import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyProfilesTest {
    @field:TempDir
    lateinit var dir: File
    private val file get() = dir.resolve(KeyProfiles.FILE_NAME)
    private val camera = "key.togglePerspective"
    private val modKey = "key.mod.action"
    private val first = mapOf(camera to "key.keyboard.r", modKey to "key.mouse.4")
    private val second = mapOf(camera to "key.keyboard.f5", modKey to "key.keyboard.unknown")

    @Test
    fun `switch persists outgoing edits and round trips unbound and mouse mappings`() {
        val profiles = KeyProfiles(file, first)
        profiles.rename("地牢")
        profiles.create(" Mining Day ", first)
        val unchanged = file.readText()
        assertEquals(first, profiles.preview("地牢", second))
        assertEquals(second, profiles.preview("mining day", second))
        assertEquals(unchanged, file.readText())
        assertEquals(first, profiles.switch("地牢", second))
        val loaded = KeyProfiles(file, first)
        assertEquals("地牢", loaded.active)
        assertEquals(listOf("地牢", "Mining Day"), loaded.names)
        assertEquals(second, loaded.switch("MINING DAY", first))
    }

    @Test
    fun `vanilla edits at startup do not replace the original backup`() {
        val initial = first.toMutableMap()
        val profiles = KeyProfiles(file, initial)
        initial.clear()
        profiles.create("A", first)
        val loaded = KeyProfiles(file, second)
        assertEquals("A", loaded.active)
        assertEquals(first, loaded.cycle(1, second))
        assertEquals(second, loaded.cycle(-1, first))
        assertEquals(first, loaded.restore(second))
        assertEquals(first, KeyProfiles(file, first).restore(second))
    }

    @Test
    fun `only a distinct nonblank label can create a profile`() {
        val profiles = KeyProfiles(file, first)
        profiles.create("Dungeons", first)
        profiles.rename(" DUNGEONS ")
        val original = file.readText()
        for (name in listOf("", "  ", "a\nb", "§c", "dUnGeons", " Default ", "X".repeat(KeyProfiles.MAX_NAME_LENGTH + 1))) {
            assertFalse(profiles.validName(name))
            assertFailsWith<IllegalArgumentException> { profiles.create(name, second) }
        }
        assertFailsWith<IllegalArgumentException> { profiles.rename("default") }
        assertFailsWith<IllegalArgumentException> { profiles.switch("Absent", second) }
        assertTrue(profiles.validName("X".repeat(KeyProfiles.MAX_NAME_LENGTH)))
        assertEquals("DUNGEONS", profiles.active)
        assertEquals(original, file.readText())
    }

    @Test
    fun `rename preserves cycle order and deleting the last entry is forbidden`() {
        val profiles = KeyProfiles(file, first)
        profiles.create("A", first)
        profiles.create("B", second)
        assertEquals(second, profiles.cycle(-1, first))
        profiles.rename("C")
        assertEquals(listOf("Default", "C", "B"), profiles.names)
        assertEquals(first, profiles.delete(second))
        assertEquals("B", profiles.active)
        assertEquals(first, profiles.delete(first))
        assertEquals("Default", profiles.active)
        assertFailsWith<IllegalArgumentException> { profiles.delete(first) }
        assertEquals(listOf("Default"), KeyProfiles(file, first).names)
    }

    @Test
    fun `global keys stay live and other profiles resume their bindings when unmarked`() {
        val profiles = KeyProfiles(file, first)
        profiles.create("A", first)
        profiles.setGlobal(camera, true, second)
        val projected = first + (camera to second.getValue(camera))
        assertEquals(projected, profiles.switch("Default", second))
        assertEquals(projected, profiles.restore(projected))
        val loaded = KeyProfiles(file, projected)
        assertEquals(setOf(camera), loaded.globals)
        assertEquals(second, loaded.switch("A", projected))
        loaded.setGlobal(camera, false, second)
        assertEquals(first, loaded.switch("Default", second))
        assertEquals(second, loaded.switch("A", first))
    }

    @Test
    fun `new actions inherit once and inactive mod bindings survive copying and saving`() {
        val profiles = KeyProfiles(file, first)
        val withoutMod = first - modKey
        profiles.create("A", withoutMod)
        val withNew = withoutMod + ("new" to "key.keyboard.c")
        profiles.save(withNew)
        val live = withNew + ("new" to "key.keyboard.d")
        val target = profiles.switch("Default", live)
        assertEquals(withNew, target)
        assertFalse(modKey in target)
        val loaded = KeyProfiles(file, target)
        val reinstalled = target + (modKey to "key.mouse.5")
        assertEquals(live + (modKey to "key.mouse.4"), loaded.switch("A", reinstalled))
    }

    @Test
    fun `corrupt unsupported or rejected profile data never gets overwritten`() {
        KeyProfiles(file, first)
        val saved = file.readText()
        for (bad in listOf(
            "",
            "{}",
            "null",
            "{",
            saved.replace("\"version\": 1", "\"version\": 2"),
            saved.replace("\"globals\": []", "\"globals\": null"),
        )) {
            file.writeText(bad)
            assertFailsWith<IOException> { KeyProfiles(file, second) }
            assertEquals(bad, file.readText())
        }
        file.writeText(saved)
        assertFailsWith<IOException> { KeyProfiles(file, second) { it != "key.mouse.4" } }
        assertEquals(saved, file.readText())
    }

    @Test
    fun `failed replacement leaves the previous active profile in memory`() {
        val profiles = KeyProfiles(file, first)
        profiles.create("A", first)
        val backup = dir.resolve("previous.json")
        assertTrue(file.renameTo(backup))
        assertTrue(file.mkdir())
        assertFailsWith<IOException> { profiles.switch("Default", second) }
        assertEquals("A", profiles.active)
        assertEquals(setOf(backup, file), dir.listFiles().orEmpty().toSet())
    }
}
