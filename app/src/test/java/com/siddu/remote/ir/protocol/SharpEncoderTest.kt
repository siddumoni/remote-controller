package com.siddu.remote.ir.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SharpEncoderTest {

    /** Builds the expected raw pattern from two 15-character bit strings, using literal timings. */
    private fun expected(frame1: String, frame2: String): IntArray {
        val out = ArrayList<Int>()
        fun frame(bits: String) {
            for (c in bits) {
                out.add(320)
                out.add(if (c == '1') 1680 else 680)
            }
            out.add(320) // stop mark
        }
        frame(frame1)
        out.add(40_000)
        frame(frame2)
        return out.toIntArray()
    }

    @Test
    fun `power on address 1 sends the command and then its inverted echo`() {
        val signal = SharpEncoder.encode(address = 1, command = 22)

        // address 1 -> 10000, command 22 -> 01101000, expansion 1, check 0
        // echo: same address, ~22 = 0xE9 -> 10010111, expansion 0, check 1
        assertArrayEquals(
            expected("10000" + "01101000" + "1" + "0", "10000" + "10010111" + "0" + "1"),
            signal.pattern,
        )
        assertEquals(38_000, signal.carrierHz)
        assertEquals(63, signal.pattern.size)
    }

    @Test
    fun `frames are separated by a 40 ms gap`() {
        val signal = SharpEncoder.encode(address = 1, command = 20)
        // 15 bits * 2 + stop mark = 31 entries per frame, the gap is entry 31
        assertEquals(40_000, signal.pattern[31])
    }

    @Test
    fun `out of range values are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { SharpEncoder.encode(0x20, 0x00) }
        assertThrows(IllegalArgumentException::class.java) { SharpEncoder.encode(0x00, 0x100) }
        assertThrows(IllegalArgumentException::class.java) { SharpEncoder.encode(-1, 0x00) }
    }

    @Test
    fun `SharpCode validates its fields and encodes through the encoder`() {
        assertThrows(IllegalArgumentException::class.java) { SharpCode(0x20, 0x00) }
        assertThrows(IllegalArgumentException::class.java) { SharpCode(0x01, 0x100) }
        val code = SharpCode(1, 22)
        assertEquals(SharpEncoder.encode(1, 22), code.encode())
        assertEquals(CodeProtocol.SHARP, code.protocol)
    }
}
