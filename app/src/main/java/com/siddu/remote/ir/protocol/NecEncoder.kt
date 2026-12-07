package com.siddu.remote.ir.protocol

/**
 * NEC infrared protocol encoder (38 kHz carrier, pulse-distance coding, LSB first).
 *
 * Frame: 9 ms mark, 4.5 ms space, 32 data bits, one stop mark.
 *  - Standard NEC:  address, ~address, command, ~command
 *  - Extended NEC:  address low byte, address high byte, command, ~command
 *
 * Timings follow the Linux kernel's NEC decoder constants (unit ~563 us), rounded to the
 * widely used 560/1690 us values.
 */
object NecEncoder {
    const val CARRIER_HZ = 38_000
    const val HEADER_MARK = 9_000
    const val HEADER_SPACE = 4_500
    const val BIT_MARK = 560
    const val ZERO_SPACE = 560
    const val ONE_SPACE = 1_690

    fun encode(address: Int, command: Int, extended: Boolean): IrSignal {
        require(command in 0..0xFF) { "NEC command must be 0x00..0xFF" }
        if (extended) {
            require(address in 0..0xFFFF) { "NEC extended address must be 0x0000..0xFFFF" }
        } else {
            require(address in 0..0xFF) { "NEC address must be 0x00..0xFF" }
        }

        val bytes = if (extended) {
            intArrayOf(address and 0xFF, (address shr 8) and 0xFF, command, command.inv() and 0xFF)
        } else {
            intArrayOf(address, address.inv() and 0xFF, command, command.inv() and 0xFF)
        }

        val pattern = IntArray(2 + bytes.size * 8 * 2 + 1)
        var i = 0
        pattern[i++] = HEADER_MARK
        pattern[i++] = HEADER_SPACE
        for (byte in bytes) {
            for (bit in 0 until 8) {
                pattern[i++] = BIT_MARK
                pattern[i++] = if (((byte shr bit) and 1) == 1) ONE_SPACE else ZERO_SPACE
            }
        }
        pattern[i] = BIT_MARK
        return IrSignal(CARRIER_HZ, pattern)
    }
}
