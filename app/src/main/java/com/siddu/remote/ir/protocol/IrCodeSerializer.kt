package com.siddu.remote.ir.protocol

import com.siddu.remote.utils.toHex

/** Compact text form used to persist user-assigned codes, e.g. "NECX:007F:5A". */
object IrCodeSerializer {
    private const val NEC = "NEC"
    private const val NEC_EXT = "NECX"
    private const val SHARP = "SHARP"

    fun serialize(code: IrCode): String {
        val tag = when (code.protocol) {
            CodeProtocol.NEC -> NEC
            CodeProtocol.NEC_EXT -> NEC_EXT
            CodeProtocol.SHARP -> SHARP
        }
        return "$tag:${code.address.toHex(code.protocol.addressDigits)}:${code.command.toHex(2)}"
    }

    /** Returns null for missing, malformed or out-of-range input instead of throwing. */
    fun deserialize(text: String?): IrCode? {
        if (text == null) return null
        val parts = text.split(':')
        if (parts.size != 3) return null
        val protocol = when (parts[0]) {
            NEC -> CodeProtocol.NEC
            NEC_EXT -> CodeProtocol.NEC_EXT
            SHARP -> CodeProtocol.SHARP
            else -> return null
        }
        val address = CodeParser.parseHex(parts[1]) ?: return null
        val command = CodeParser.parseHex(parts[2]) ?: return null
        if (address > protocol.maxAddress || command > 0xFF) return null
        return CodeFactory.create(protocol, address, command)
    }
}
