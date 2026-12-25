package com.sraddons.feature.quickswap

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwapProfilesTest {
    @field:TempDir
    lateinit var dir: Path
    private val path get() = dir.resolve("swaps.json")
    private val gyro = "GYROKINETIC_WAND"
    private val rag = "RAGNAROCK_AXE"
    private val ice = "ICE_SPRAY_WAND"
    private val starred = "STARRED_ICE_SPRAY_WAND"

    @Test
    fun `any member can cycle into and back out of the current hotbar slot`() {
        val data = SwapProfiles()
        assertFalse(data.enabled)
        val profile = data.current
        val hotbar = MutableList<String?>(9) { null }
        hotbar[2] = gyro
        assertEquals(2, profile.hotbarSlot(rag, hotbar))
        assertEquals(2, profile.hotbarSlot(starred, hotbar))
        hotbar[2] = rag
        assertEquals(2, profile.hotbarSlot(gyro, hotbar))
        assertEquals(2, profile.hotbarSlot(ice, hotbar))
        hotbar[2] = null
        hotbar[8] = starred
        assertEquals(8, profile.hotbarSlot(gyro, hotbar))
        assertEquals(8, profile.hotbarSlot(rag, hotbar))
    }

    @Test
    fun `do not pick a slot when there is ambiguity or no distinct matching item`() {
        val profile = SwapProfiles().current
        assertNull(profile.hotbarSlot(gyro, listOf(null, null, "SOS_FLARE")))
        assertNull(profile.hotbarSlot("SOS_FLARE", listOf(rag)))
        assertNull(profile.hotbarSlot(gyro, listOf(gyro)))
        assertNull(profile.hotbarSlot(ice, listOf(starred)))
        assertNull(profile.hotbarSlot(gyro, listOf(ice, rag)))
        assertNull(profile.hotbarSlot(gyro, listOf(rag, rag)))
        assertNull(profile.hotbarSlot(gyro, List(9) { null } + rag))
        profile.groups.add(linkedSetOf(gyro, "SOS_FLARE"))
        assertNull(profile.hotbarSlot(gyro, listOf(rag)))
        assertNull(profile.hotbarSlot(rag, listOf(gyro)))
    }

    @Test
    fun `hotbar previews only inventory items that would swap to that exact slot`() {
        val profile = SwapProfiles().current
        profile.groups.add(linkedSetOf("WEIRDER_TUBA", "SOS_FLARE"))
        val bar = MutableList<String?>(9) { null }
        bar[0] = "WEIRDER_TUBA"
        for (hotbarId in listOf(gyro, rag, starred)) {
            bar[8] = hotbarId
            val preview = assertIs<SwapProfile.Target>(profile.match(hotbarId, bar))
            assertEquals(8, preview.index)
            assertFalse(preview.accepts(null))
            assertFalse(preview.accepts(hotbarId))
            for (id in listOf(gyro, rag, ice, starred, "SOS_FLARE", "OTHER")) {
                assertEquals(profile.hotbarSlot(id, bar) == 8, preview.accepts(id), id)
            }
        }
    }

    @Test
    fun `multiple hotbar items report a conflict from both directions without choosing one`() {
        val profile = SwapProfiles().current
        for (bar in listOf(listOf(gyro, rag), listOf(ice, starred), listOf(rag, rag))) {
            for (id in listOf(gyro, rag, ice, starred)) {
                assertEquals(SwapProfile.Conflict, profile.match(id, bar))
                assertNull(profile.hotbarSlot(id, bar))
            }
            assertNull(profile.match("UNRELATED", bar))
        }
        assertNull(profile.match(gyro, listOf("SOS_FLARE")))
    }

    @Test
    fun `copy preserves all groups and order but edits and deletion stay independent`() {
        val data = SwapProfiles(enabled = true)
        val original = data.current
        original.groups.add(linkedSetOf("SOS_FLARE", "WEIRDER_TUBA"))
        original.groups.add(linkedSetOf())
        assertFalse(data.create(" default ", copyCurrent = true))
        assertFalse(data.create(" ", copyCurrent = true))
        assertTrue(data.create(" M7 ", copyCurrent = true))
        assertEquals("M7", data.current.name)
        assertTrue(data.enabled)
        assertEquals(original.groups.map { it.toList() }, data.current.groups.map { it.toList() })
        assertTrue(data.current.toggle(0, gyro))
        data.current.groups.removeAt(1)
        assertEquals(3, original.groups.size)
        assertTrue(gyro in original.groups.first())
        val store = SwapStore(path)
        assertTrue(store.save(data))
        val loaded = store.load()
        assertEquals("M7", loaded.current.name)
        assertFalse(gyro in loaded.current.groups.first())
        assertTrue(loaded.delete())
        assertEquals(original.groups, loaded.current.groups)
    }

    @Test
    fun `adding and removing normalized IDs never steals an item from a different group`() {
        val profile = SwapProfile("Dungeons")
        profile.groups.add(linkedSetOf())
        assertFalse(profile.toggle(0, " "))
        assertFalse(profile.toggle(-1, gyro))
        assertTrue(profile.toggle(0, starred))
        assertTrue(profile.toggle(0, gyro))
        assertFalse(profile.toggle(1, ice))
        assertEquals(setOf(ice, gyro), profile.groups[0])
        assertTrue(profile.toggle(0, ice))
        assertTrue(profile.toggle(1, starred))
        assertTrue(profile.toggle(1, rag))
        assertEquals(0, profile.hotbarSlot(starred, listOf(rag, gyro)))
        assertNull(profile.hotbarSlot(gyro, listOf(starred)))
        assertEquals("STARRED_OTHER", swapId("STARRED_OTHER"))
        assertNull(swapId(""))
    }

    @Test
    fun `profiles have independent groups and validated names and always keep one profile`() {
        val data = SwapProfiles()
        assertFalse(data.delete())
        assertFalse(data.create(" default "))
        assertFalse(data.create("  "))
        assertFalse(data.create("x".repeat(SwapProfiles.MAX_NAME_LENGTH + 1)))
        assertFalse(data.rename("§aBad"))
        assertTrue(data.create(" 地牢 "))
        assertEquals("地牢", data.current.name)
        assertNull(data.current.hotbarSlot(gyro, listOf(rag)))
        assertTrue(data.current.toggle(0, "SOS_FLARE"))
        assertTrue(data.rename("M7"))
        assertFalse(data.rename("DEFAULT"))
        data.cycle(1)
        assertEquals("Default", data.current.name)
        assertEquals(0, data.current.hotbarSlot(gyro, listOf(rag)))
        data.cycle(-1)
        assertEquals("M7", data.current.name)
        assertEquals(setOf("SOS_FLARE"), data.current.groups.single())
        assertTrue(data.delete())
        assertEquals("Default", data.current.name)
        assertFalse(data.delete())
    }

    @Test
    fun `save and reload preserve the toggle selection and ordered groups`() {
        val store = SwapStore(path)
        val data = store.load()
        assertFalse(Files.exists(path))
        assertTrue(data.create("测试"))
        data.enabled = true
        data.current.groups.add(linkedSetOf(rag, gyro, ice))
        assertTrue(store.save(data))
        val restored = SwapStore(path).load()
        assertTrue(restored.enabled)
        assertEquals(1, restored.active)
        assertEquals("测试", restored.current.name)
        assertEquals(listOf(rag, gyro, ice), restored.current.groups[1].toList())
        assertEquals(0, restored.current.hotbarSlot(starred, listOf(gyro)))
        assertTrue(
            restored.current.groups
                .first()
                .isEmpty(),
        )
    }

    @Test
    fun `broken or ambiguous profiles fail closed and are backed up before replacement`() {
        val store = SwapStore(path)
        val valid = """{"enabled":true,"active":0,"profiles":[{"name":"test","groups":[["A","B"]]}]}"""
        for (bad in listOf(
            "",
            "{",
            "null",
            """{"enabled":true}""",
            valid.replace("true", "\"true\""),
            valid.replace(":0", ":8"),
            valid.replace("test", " "),
            valid.replace("""[["A","B"]]""", "[]"),
            valid.replace("""["A","B"]""", """["A"],["A","B"]"""),
            valid.replace("""["A","B"]""", """["$ice","$starred"]"""),
        )) {
            Files.writeString(path, bad)
            assertFalse(store.load().enabled)
            assertEquals(bad, Files.readString(path))
        }
        val original = Files.readString(path)
        assertTrue(store.save(SwapProfiles()))
        val backup =
            dir
                .toFile()
                .listFiles()
                .orEmpty()
                .single { it.extension == "bak" }
        assertEquals(original, backup.readText())
        assertEquals("Default", store.load().current.name)
    }

    @Test
    fun `invalid edits leave the previous file untouched`() {
        val store = SwapStore(path)
        val data = SwapProfiles()
        assertTrue(store.save(data))
        val original = Files.readString(path)
        data.current.groups.add(linkedSetOf(gyro))
        assertFalse(store.save(data))
        assertEquals(original, Files.readString(path))
    }
}
