package com.siddu.remote.ir.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeParserTest {

    @Test
    fun `parseHex accepts plain and prefixed hexadecimal`() {
        assertEquals(0x7F, CodeParser.parseHex("7F"))
        assertEquals(0x7F, CodeParser.parseHex("7f"))
        assertEquals(0x7F, CodeParser.parseHex(" 0x7F "))
        assertEquals(0xFFFF, CodeParser.parseHex("FFFF"))
    }

    @Test
    fun `parseHex rejects empty, non-hex and over-long input`() {
        assertNull(CodeParser.parseHex(""))
        assertNull(CodeParser.parseHex("  "))
        assertNull(CodeParser.parseHex("0x"))
        assertNull(CodeParser.parseHex("ZZ"))
        assertNull(CodeParser.parseHex("12345"))
        assertNull(CodeParser.parseHex("-1"))
    }

    @Test
    fun `valid input produces the matching code type`() {
        val ext = CodeParser.parse(CodeProtocol.NEC_EXT, "007F", "0A") as ParseResult.Valid
        assertEquals(NecCode(0x007F, 0x0A, extended = true), ext.code)

        val nec = CodeParser.parse(CodeProtocol.NEC, "04", "08") as ParseResult.Valid
        assertEquals(NecCode(0x04, 0x08, extended = false), nec.code)

        val sharp = CodeParser.parse(CodeProtocol.SHARP, "1", "16") as ParseResult.Valid
        assertEquals(SharpCode(0x01, 0x16), sharp.code)
    }

    @Test
    fun `out of range values are reported as invalid, never thrown`() {
        assertTrue(CodeParser.parse(CodeProtocol.SHARP, "20", "00") is ParseResult.Invalid)
        assertTrue(CodeParser.parse(CodeProtocol.NEC, "100", "00") is ParseResult.Invalid)
        assertTrue(CodeParser.parse(CodeProtocol.NEC_EXT, "0000", "100") is ParseResult.Invalid)
        assertTrue(CodeParser.parse(CodeProtocol.NEC, "", "00") is ParseResult.Invalid)
        assertTrue(CodeParser.parse(CodeProtocol.NEC, "00", "") is ParseResult.Invalid)
        assertTrue(CodeParser.parse(CodeProtocol.NEC, "xx", "00") is ParseResult.Invalid)
    }

    @Test
    fun `invalid results carry a readable message`() {
        val result = CodeParser.parse(CodeProtocol.SHARP, "20", "00") as ParseResult.Invalid
        assertTrue(result.message.contains("Address"))
    }
}
