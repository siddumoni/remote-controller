package com.siddu.remote.ir.protocol

import com.siddu.remote.utils.toHex

sealed interface ParseResult {
    data class Valid(val code: IrCode) : ParseResult
    data class Invalid(val message: String) : ParseResult
}

/** Validates user-typed hexadecimal address/command values for the calibration screen. */
object CodeParser {
    /** Parses up to four hex digits (optional 0x prefix). Returns null for anything else. */
    fun parseHex(text: String): Int? {
        val t = text.trim().removePrefix("0x").removePrefix("0X")
        if (t.isEmpty() || t.length > 4) return null
        if (!t.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return t.toInt(16)
    }

    fun parse(protocol: CodeProtocol, addressText: String, commandText: String): ParseResult {
        val address = parseHex(addressText)
            ?: return ParseResult.Invalid("Address must be a hexadecimal number")
        if (address > protocol.maxAddress) {
            return ParseResult.Invalid("Address must be 0x00..0x${protocol.maxAddress.toHex(protocol.addressDigits)} for ${protocol.label}")
        }
        val command = parseHex(commandText)
            ?: return ParseResult.Invalid("Command must be a hexadecimal number")
        if (command > 0xFF) {
            return ParseResult.Invalid("Command must be 0x00..0xFF")
        }
        return ParseResult.Valid(CodeFactory.create(protocol, address, command))
    }
}
