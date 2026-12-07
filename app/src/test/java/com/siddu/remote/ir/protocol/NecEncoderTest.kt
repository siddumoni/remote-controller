package com.siddu.remote.ir.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NecEncoderTest {

    /** Reads the 32 data bits back out of a NEC pattern using literal timings (independent of the encoder constants). */
    private fun dataBits(pattern: IntArray): String = buildString {
        for (i in 0 until 32) {
            append(if (pattern[2 + i * 2 + 1] == 1690) '1' else '0')
        }
    }

    @Test
    fun `standard frame with all zero address and command matches hand-built pattern`() {
        val signal = NecEncoder.encode(address = 0x00, command = 0x00, extended = false)

        // bytes 00, FF, 00, FF
        val expected = buildList {
            add(9000); add(4500)
            repeat(8) { add(560); add(560) }
            repeat(8) { add(560); add(1690) }
            repeat(8) { add(560); add(560) }
            repeat(8) { add(560); add(1690) }
            add(560)
        }.toIntArray()

        assertEquals(38_000, signal.carrierHz)
        assertEquals(67, signal.pattern.size)
        assertArrayEquals(expected, signal.pattern)
    }

    @Test
    fun `extended frame sends address low byte then high byte then command and its inverse`() {
        // Sharp Aquos power: address 0x007F (bytes 7F 00), command 0x0A (bytes 0A F5)
        val signal = NecEncoder.encode(address = 0x007F, command = 0x0A, extended = true)
        assertEquals("11111110" + "00000000" + "01010000" + "10101111", dataBits(signal.pattern))
    }

    @Test
    fun `standard frame sends the address inverse as the second byte`() {
        // Sharp Roku power: address 0x04 (bytes 04 FB), command 0x08 (bytes 08 F7)
        val signal = NecEncoder.encode(address = 0x04, command = 0x08, extended = false)
        assertEquals("00100000" + "11011111" + "00010000" + "11101111", dataBits(signal.pattern))
    }

    @Test
    fun `frame starts with the 9 ms and 4_5 ms header and ends with a stop mark`() {
        val signal = NecEncoder.encode(0x12, 0x34, extended = false)
        assertEquals(9000, signal.pattern[0])
        assertEquals(4500, signal.pattern[1])
        assertEquals(560, signal.pattern.last())
        // marks sit at even indices, so the pattern has odd length and ends on a mark
        assertEquals(1, signal.pattern.size % 2)
    }

    @Test
    fun `every frame has the same length and duration class`() {
        val a = NecEncoder.encode(0x00, 0x00, extended = false)
        val b = NecEncoder.encode(0xFF, 0xFF, extended = false)
        assertEquals(a.pattern.size, b.pattern.size)
    }

    @Test
    fun `out of range values are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { NecEncoder.encode(0x100, 0x00, extended = false) }
        assertThrows(IllegalArgumentException::class.java) { NecEncoder.encode(0x10000, 0x00, extended = true) }
        assertThrows(IllegalArgumentException::class.java) { NecEncoder.encode(0x00, 0x100, extended = false) }
        assertThrows(IllegalArgumentException::class.java) { NecEncoder.encode(-1, 0x00, extended = false) }
    }

    @Test
    fun `NecCode validates its fields and encodes through the encoder`() {
        assertThrows(IllegalArgumentException::class.java) { NecCode(0x100, 0x01, extended = false) }
        assertThrows(IllegalArgumentException::class.java) { NecCode(0x01, 0x100, extended = true) }
        val code = NecCode(0x007F, 0x0A, extended = true)
        assertEquals(NecEncoder.encode(0x007F, 0x0A, extended = true), code.encode())
        assertEquals(CodeProtocol.NEC_EXT, code.protocol)
        assertEquals(CodeProtocol.NEC, NecCode(0x04, 0x08, extended = false).protocol)
    }
}
