package com.siddu.remote.ir.protocol

/**
 * A ready-to-transmit infrared signal: a carrier frequency and an alternating
 * mark/space pattern in microseconds, starting with a mark (the format expected by
 * [android.hardware.ConsumerIrManager.transmit]).
 */
class IrSignal(val carrierHz: Int, val pattern: IntArray) {
    init {
        require(carrierHz > 0) { "Carrier frequency must be positive" }
        require(pattern.isNotEmpty()) { "Pattern must not be empty" }
        require(pattern.all { it > 0 }) { "Every pulse duration must be positive" }
    }

    val durationMicros: Long get() = pattern.sumOf { it.toLong() }

    fun withCarrier(hz: Int): IrSignal = IrSignal(hz, pattern)

    override fun equals(other: Any?): Boolean =
        other is IrSignal && carrierHz == other.carrierHz && pattern.contentEquals(other.pattern)

    override fun hashCode(): Int = 31 * carrierHz + pattern.contentHashCode()

    override fun toString(): String = "IrSignal(${carrierHz}Hz, ${pattern.size} pulses, ${durationMicros}us)"
}
