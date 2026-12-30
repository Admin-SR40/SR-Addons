package com.sraddons.compatibility.skyblocker

import com.sraddons.util.CalcUtil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// COMPAT HEAD (SkyBlocker)
class SackCalculationTest {
    private val request = assertNotNull(SackRequest.create("SULPHUR", setOf("SULPHUR")))

    @Test
    fun `sack expressions use calculator precedence and only send the resolved count`() {
        val examples =
            mapOf(
                "64*8" to 512,
                "1.5k" to 1500,
                "(32 + 8) x 4" to 160,
                "1M - 2K * 3" to 994000,
                "2^3^2" to 512,
                "100%32" to 4,
                "0.5B/1m" to 500,
                "2b+147483647" to Int.MAX_VALUE,
            )
        for ((expression, expected) in examples) {
            assertEquals(expected.toDouble(), CalcUtil.evaluate(expression), expression)
            assertEquals(expected, SackRequest.parse(expression), expression)
            assertEquals("gfs SULPHUR $expected", request.command(expression), expression)
        }
    }

    @Test
    fun `quantities must be mathematically integral without floating point rounding`() {
        assertEquals(1001, SackRequest.parse("1.001k"))
        assertEquals(1, SackRequest.parse("(0.1 + 0.2) * 10 - 2"))
        assertEquals(10, SackRequest.parse("5/2*4"))
        assertEquals(64, SackRequest.parse("64/3*3"))
        assertEquals(1, SackRequest.parse("(8/3%2)*1.5"))
        for (text in listOf("1.0000000000000000001", "2147483647.0000001", "3/2", "1/3", "1.0001k", "2-2", "1-2")) {
            assertNull(request.command(text), text)
        }
    }

    @Test
    fun `invalid and incomplete input cannot become another command or a partial count`() {
        val syntax = listOf("2 +", "1a", "0.1.2", "1**2", "1 2", "(1", "1)", "()", "2(4)", "(1)3", "1k2", "1kk", "1e2")
        val input = listOf("/gfs TEST 1", "32\nwarp", "3\t+4", "2;warp", "1K")
        val math = listOf("1/0", "1%0", "(1/0)^0", "2^31", "3b", "1^999999999", "(64^64)^64")
        for (text in syntax + input + math) assertNull(request.command(text), text)
        assertNull(request.command("1".repeat(SackRequest.MAX_INPUT_LENGTH + 1)))
        assertNull(request.command("(".repeat(17) + "1" + ")".repeat(17)))
    }

    @Test
    fun `increment buttons apply to the expression result and never wrap around`() {
        assertEquals(513, SackRequest.step("64*8", 1))
        assertEquals(500, SackRequest.step("1.5k", -1000))
        assertEquals(Int.MAX_VALUE, SackRequest.step("2b+147483647", 1))
        assertEquals(1, SackRequest.step("1/0", -1))
    }

    @Test
    fun `chat calculator still accepts signed fractional values and powers`() {
        assertEquals(-1000.5, CalcUtil.evaluate("-1k - 1 / 2"))
        assertEquals(3.0, CalcUtil.evaluate("9^0.5"))
        assertEquals(42.0, CalcUtil.evaluate("+42"))
    }
}
// COMPAT END (SkyBlocker)
