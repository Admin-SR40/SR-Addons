package com.sraddons.config

import com.google.gson.JsonParser
import com.sraddons.util.GsonProvider
import org.apache.logging.log4j.simple.SimpleLoggerContext
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChatAlertMigrationTest {
    @field:TempDir
    lateinit var dir: File
    private val file get() = dir.resolve("sraddons.json")
    private val store by lazy { ConfigStore(file, SimpleLoggerContext().getLogger("TestConfig")) }
    private val backups get() = dir.listFiles().orEmpty().filter { it.name.startsWith("sraddons.json.before-alert-rules-") }

    @Test
    fun `migration preserves legacy text and attaches per-keyword sounds even while disabled`() {
        val legacy =
            """
            {
              "chatAlert": {"entries": ["Boss | &aGo | 5 | no | yes", "BOSS | Hurry", "Ping | Alert"]},
              "alertSounds": {"keywords": {"boss": {"volume": 35, "showSubtitle": false}}, "ragCast": {"pitch": 70}},
              "pingAlert": {"playSound": false}
            }
            """.trimIndent()
        file.writeText(legacy)
        val root = JsonParser.parseString(legacy).asJsonObject
        assertTrue(store.prepare(root))
        val data = GsonProvider.PLAIN.fromJson(root, SRConfig.SRConfigData::class.java)
        val custom = AlertSound(volume = 35, showSubtitle = false)
        val expected =
            listOf(
                ChatAlertRule(keyword = "Boss", subtitle = "&aGo", matchMode = KeywordMatchMode.STARTS_WITH, sound = custom),
                ChatAlertRule(keyword = "BOSS", subtitle = "Hurry", sound = custom),
                ChatAlertRule(keyword = "Ping", subtitle = "Alert"),
            )
        assertEquals(expected, data.chatAlert.entries)
        assertTrue(data.chatAlert.entries.all { it.durationTicks == 20 })
        assertTrue(data.chatAlert.playSound)
        assertFalse(data.pingAlert.playSound)
        assertFalse(data.alertSounds.enabled)
        assertEquals(AlertSound(pitch = 70), data.alertSounds.ragCast)
        assertTrue(store.save(data))
        assertEquals(legacy, backups.single().readText())
        val saved = JsonParser.parseString(file.readText()).asJsonObject
        assertFalse(saved.getAsJsonObject("alertSounds").has("keywords"))
        assertFalse(store.prepare(saved))
        assertEquals(data, GsonProvider.PLAIN.fromJson(saved, SRConfig.SRConfigData::class.java))
        assertTrue(store.save(data))
        assertEquals(legacy, backups.single().readText())
    }

    @Test
    fun `structured seconds migrate once and custom tick values survive saving`() {
        val previous =
            """
            {"chatAlert":{"entries":[
              {"enabled":true,"keyword":"Boss","subtitle":"Go","cooldown":7,"matchMode":"EXACT"},
              {"keyword":"A","subtitle":"B","cooldown":2147483647,"durationTicks":37},
              {"keyword":"C","subtitle":"D","cooldownTicks":5,"durationTicks":1}
            ]}}
            """.trimIndent()
        file.writeText(previous)
        val root = JsonParser.parseString(previous).asJsonObject
        assertTrue(store.prepare(root))
        val data = GsonProvider.PLAIN.fromJson(root, SRConfig.SRConfigData::class.java)
        val rules = data.chatAlert.entries
        assertEquals(listOf(140, Int.MAX_VALUE, 5), rules.map { it.cooldownTicks })
        assertEquals(listOf(20, 37, 1), rules.map { it.durationTicks })
        assertTrue(store.save(data))
        assertEquals(previous, backups.single().readText())
        val migrated = JsonParser.parseString(file.readText()).asJsonObject
        assertFalse(store.prepare(migrated))
        assertEquals(data, GsonProvider.PLAIN.fromJson(migrated, SRConfig.SRConfigData::class.java))

        val updated = rules.first().copy(cooldownTicks = 37, durationTicks = 45)
        assertTrue(store.saveAlertRules(data, listOf(updated)))
        val saved = JsonParser.parseString(file.readText()).asJsonObject
        assertFalse(store.prepare(saved))
        val loaded = GsonProvider.PLAIN.fromJson(saved, SRConfig.SRConfigData::class.java)
        assertEquals(updated, loaded.chatAlert.entries.single())
        assertEquals(previous, backups.single().readText())
    }

    @Test
    fun `nonpositive durations fall back on load and are rejected on save`() {
        for (invalid in listOf(0, -1)) {
            val json = """{"chatAlert":{"entries":[{"keyword":"A","subtitle":"B","durationTicks":$invalid}]}}"""
            val root = JsonParser.parseString(json).asJsonObject
            assertTrue(store.prepare(root))
            val data = GsonProvider.PLAIN.fromJson(root, SRConfig.SRConfigData::class.java)
            val rule = data.chatAlert.entries.single()
            assertEquals(20, rule.durationTicks)
            file.writeText(json)
            assertFalse(store.saveAlertRules(data, listOf(rule.copy(durationTicks = invalid))))
            assertEquals(rule, data.chatAlert.entries.single())
            assertEquals(json, file.readText())
        }
        assertTrue(backups.isEmpty())
    }

    @Test
    fun `helper configs and mixed rows keep usable alerts despite damaged entries`() {
        val json =
            """
            {
              "helper": {
                "chatAlert": {"enabled": false, "entries": [
                  null, 123, "invalid", "Coin | Drop", {"keyword": null, "subtitle": "ignored"},
                  {"keyword": "X", "subtitle": "Y", "matchMode": "UNKNOWN"},
                  {"keyword": "X", "subtitle": "Y", "cooldown": {}},
                  {"keyword": "A | B", "subtitle": "C | D", "enabled": false, "sound": {"id": "bell", "plays": 999}}
                ]},
                "alertSounds": {"enabled": true, "keywords": {"coin": {"volume": "broken"}}}
              },
              "general": {"hideArmorBar": true}
            }
            """.trimIndent()
        val root = JsonParser.parseString(json).asJsonObject
        assertTrue(store.prepare(root))
        val data = GsonProvider.PLAIN.fromJson(root, SRConfig.SRConfigData::class.java)
        assertTrue(data.general.hideArmorBar)
        assertTrue(data.alertSounds.enabled)
        assertFalse(data.chatAlert.enabled)
        assertEquals(
            listOf(
                ChatAlertRule(keyword = "Coin", subtitle = "Drop"),
                ChatAlertRule(enabled = false, keyword = "A | B", subtitle = "C | D", sound = AlertSound(id = "bell", plays = 4)),
            ),
            data.chatAlert.entries,
        )
    }

    @Test
    fun `editing commits a snapshot only after the file and backup can be written`() {
        val data = SRConfig.SRConfigData()
        val section = data.chatAlert
        val rules = mutableListOf(ChatAlertRule(keyword = "A | B", subtitle = "C | D"))
        val legacy = """{"chatAlert":{"entries":["A | B"]}}"""
        assertTrue(store.prepare(JsonParser.parseString(legacy).asJsonObject))
        // The source file is missing, so the backup fails.
        assertFalse(store.saveAlertRules(data, rules))
        assertTrue(section.entries.isEmpty())
        assertFalse(file.exists())

        file.writeText(legacy)
        val blocked = dir.resolve("sraddons.json.tmp")
        assertTrue(blocked.mkdir())
        blocked.resolve("block").writeText("")
        assertFalse(store.saveAlertRules(data, rules))
        assertTrue(section.entries.isEmpty())
        assertEquals(legacy, file.readText())
        assertTrue(blocked.deleteRecursively())

        assertTrue(store.saveAlertRules(data, rules))
        val saved = GsonProvider.PLAIN.fromJson(file.readText(), SRConfig.SRConfigData::class.java)
        rules.clear()
        assertSame(section, data.chatAlert)
        assertEquals("A | B", section.entries.single().keyword)
        assertEquals(data, saved)
        assertEquals(legacy, backups.single().readText())
    }
}
