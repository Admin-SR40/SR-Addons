package com.sraddons.feature.helper

import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatAlertMatcherTest {
    @Test
    fun `all four legacy modes still match case insensitively`() {
        val contains = assertNotNull(ChatAlertRule.fromLegacy(" Boss | Go "))
        val starts = assertNotNull(ChatAlertRule.fromLegacy("Boss | Go | 3 | NO | yes"))
        val ends = assertNotNull(ChatAlertRule.fromLegacy("Boss | Go | -1 | yEs | no"))
        val exact = assertNotNull(ChatAlertRule.fromLegacy("Boss | Go | invalid | no | no"))
        assertEquals(ChatAlertRule(keyword = "Boss", subtitle = "Go"), contains)
        assertEquals(contains.copy(cooldown = 3, matchMode = KeywordMatchMode.STARTS_WITH), starts)
        assertEquals(contains.copy(cooldown = 0, matchMode = KeywordMatchMode.ENDS_WITH), ends)
        assertEquals(contains.copy(matchMode = KeywordMatchMode.EXACT), exact)
        assertTrue(contains.matches("A BOSS spawned"))
        assertTrue(starts.matches("boss spawned"))
        assertFalse(starts.matches("A boss"))
        assertTrue(ends.matches("A boss"))
        assertFalse(ends.matches("boss spawned"))
        assertTrue(exact.matches("BOSS"))
        assertFalse(exact.matches("boss spawned"))
        assertNull(ChatAlertRule.fromLegacy("Malformed"))
        assertNull(ChatAlertRule.fromLegacy(" | Go"))
        assertNull(ChatAlertRule.fromLegacy("Boss | "))
    }

    @Test
    fun `first ready rule wins and duplicate keywords have independent timers`() {
        val first = ChatAlertRule(keyword = "Boss", subtitle = "Go", cooldown = 5)
        val second = first.copy(subtitle = "Hurry")
        val rules = listOf(first.copy(enabled = false), first, second)
        val matcher = ChatAlertMatcher()
        assertNull(matcher.match(rules, "nothing", 0))
        assertEquals(first, matcher.match(rules, "boss", 0))
        assertEquals(second, matcher.match(rules, "boss", 20))
        assertNull(matcher.match(rules, "boss", 4_999))
        assertEquals(first, matcher.match(rules, "boss", 5_000))
        assertNull(matcher.match(rules, "boss", 5_019))
        assertEquals(second, matcher.match(rules, "boss", 5_020))
        val edited = listOf(second.copy(cooldown = 0))
        repeat(2) { assertEquals(edited.first(), matcher.match(edited, "boss", 5_020)) }
    }
}
