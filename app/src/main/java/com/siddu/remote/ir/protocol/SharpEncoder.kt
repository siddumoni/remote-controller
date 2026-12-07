package com.siddu.remote.ir.protocol

/**
 * Sharp 15-bit infrared protocol encoder (38 kHz carrier, pulse-distance coding, LSB first).
 *
 * Each frame is 5 address bits, 8 command bits, 1 expansion bit and 1 check bit, followed by a
 * stop mark. The frame is sent twice, 40 ms apart; in the second copy the command, expansion and
 * check bits are inverted (frame 1 ends "1,0", frame 2 ends "0,1").
 *
 * Timings follow the Linux kernel's Sharp decoder: 320 us bit mark, 680 us space for 0,
 * 1680 us space for 1, 40 ms echo gap.
 */
object SharpEncoder {
    const val CARRIER_HZ = 38_000
    const val BIT_MARK = 320
    const val ZERO_SPACE = 680
    const val ONE_SPACE = 1_680
    const val FRAME_GAP = 40_000

    fun encode(address: Int, command: Int): IrSignal {
        require(address in 0..0x1F) { "Sharp address must be 0x00..0x1F" }
        require(command in 0..0xFF) { "Sharp command must be 0x00..0xFF" }

        val pattern = ArrayList<Int>(63)
        appendFrame(pattern, address, command, expansion = 1, check = 0)
        pattern += FRAME_GAP
        appendFrame(pattern, address, command.inv() and 0xFF, expansion = 0, check = 1)
        return IrSignal(CARRIER_HZ, pattern.toIntArray())
    }

    private fun appendFrame(out: MutableList<Int>, address: Int, command: Int, expansion: Int, check: Int) {
        for (bit in 0 until 5) appendBit(out, (address shr bit) and 1)
        for (bit in 0 until 8) appendBit(out, (command shr bit) and 1)
        appendBit(out, expansion)
        appendBit(out, check)
        out += BIT_MARK // stop mark
    }

    private fun appendBit(out: MutableList<Int>, bit: Int) {
        out += BIT_MARK
        out += if (bit == 1) ONE_SPACE else ZERO_SPACE
    }
}
