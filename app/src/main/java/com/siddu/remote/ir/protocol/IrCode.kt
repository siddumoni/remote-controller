package com.siddu.remote.ir.protocol

import com.siddu.remote.utils.toHex

/** Infrared protocols this app can encode. */
enum class CodeProtocol(val label: String, val maxAddress: Int, val addressDigits: Int) {
    NEC("NEC (8-bit address)", 0xFF, 2),
    NEC_EXT("NEC Extended (16-bit address)", 0xFFFF, 4),
    SHARP("Sharp 15-bit (5-bit address)", 0x1F, 2),
}

/** One IR command in a specific protocol, e.g. "NEC Extended, address 0x007F, command 0x0A". */
sealed interface IrCode {
    val protocol: CodeProtocol
    val address: Int
    val command: Int

    fun encode(): IrSignal

    fun describe(): String =
        "${protocol.label}: address 0x${address.toHex(protocol.addressDigits)}, command 0x${command.toHex(2)}"
}

data class NecCode(
    override val address: Int,
    override val command: Int,
    val extended: Boolean,
) : IrCode {
    init {
        require(command in 0..0xFF) { "NEC command must be 0x00..0xFF" }
        require(address in 0..(if (extended) 0xFFFF else 0xFF)) { "NEC address out of range" }
    }

    override val protocol: CodeProtocol get() = if (extended) CodeProtocol.NEC_EXT else CodeProtocol.NEC

    override fun encode(): IrSignal = NecEncoder.encode(address, command, extended)
}

data class SharpCode(
    override val address: Int,
    override val command: Int,
) : IrCode {
    init {
        require(address in 0..0x1F) { "Sharp address must be 0x00..0x1F" }
        require(command in 0..0xFF) { "Sharp command must be 0x00..0xFF" }
    }

    override val protocol: CodeProtocol get() = CodeProtocol.SHARP

    override fun encode(): IrSignal = SharpEncoder.encode(address, command)
}

object CodeFactory {
    fun create(protocol: CodeProtocol, address: Int, command: Int): IrCode = when (protocol) {
        CodeProtocol.NEC -> NecCode(address, command, extended = false)
        CodeProtocol.NEC_EXT -> NecCode(address, command, extended = true)
        CodeProtocol.SHARP -> SharpCode(address, command)
    }
}
