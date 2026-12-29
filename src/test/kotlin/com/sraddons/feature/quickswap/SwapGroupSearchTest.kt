package com.sraddons.feature.quickswap

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwapGroupSearchTest {
    @field:TempDir
    lateinit var dir: Path

    @Test
    fun `search finds names group numbers and member pages without altering swaps`() {
        val profile = SwapProfiles().current
        profile.groups.add(linkedSetOf("ONE", "TWO", "THREE", "FOUR", "SOS_FLARE", "WEIRDER_TUBA"))
        profile.groups.add(linkedSetOf())
        assertTrue(profile.renameGroup(1, " Support "))
        assertTrue(profile.renameGroup(2, "地牢"))
        assertEquals(listOf(0, 1, 2), profile.searchGroups(" ").map { it.index })
        assertEquals(SwapGroupHit(1), profile.searchGroups("supPORT").single())
        assertEquals(SwapGroupHit(2), profile.searchGroups("地牢").single())
        assertEquals(SwapGroupHit(2), profile.searchGroups("#3").single())
        assertEquals(SwapGroupHit(1), profile.searchGroups("2").single())
        assertEquals(SwapGroupHit(0, 2), profile.searchGroups("ICE SPRAY").single())
        assertEquals(SwapGroupHit(1, 4), profile.searchGroups("sos_flare").single())
        assertEquals(SwapGroupHit(1, 5), profile.searchGroups("号角", mapOf("WEIRDER_TUBA" to "强力号角")).single())
        assertTrue(profile.searchGroups("unassigned").isEmpty())
        assertEquals(0, profile.hotbarSlot("WEIRDER_TUBA", listOf("SOS_FLARE")))
    }

    @Test
    fun `old profiles still load and new labels follow copies deletion and reloads`() {
        val file = dir.resolve("profile.json")
        val store = SwapStore(file)
        Files.writeString(file, """{"enabled":true,"active":0,"profiles":[{"name":"old","groups":[["A"],["B"],["C","D"]]}]}""")
        val profiles = store.load()
        val original = profiles.current
        assertTrue(profiles.enabled)
        assertTrue(original.groupNames.isEmpty())
        assertFalse(original.renameGroup(-1, "bad"))
        assertFalse(original.renameGroup(1, "§6bad"))
        assertTrue(original.renameGroup(0, "A"))
        assertTrue(original.renameGroup(2, "CD"))
        assertTrue(profiles.create("Copy", copyCurrent = true))
        val copy = profiles.current
        copy.removeGroup(0)
        assertEquals(mapOf(1 to "CD"), copy.groupNames)
        assertEquals(mapOf(0 to "A", 2 to "CD"), original.groupNames)
        assertTrue(store.save(profiles))
        val loaded = store.load().current
        assertEquals(copy.groupNames, loaded.groupNames)
        assertEquals(copy.groups, loaded.groups)
        assertTrue(loaded.renameGroup(1, "  "))
        assertTrue(loaded.groupNames.isEmpty())
        assertEquals(0, loaded.hotbarSlot("D", listOf("C")))
    }
}
