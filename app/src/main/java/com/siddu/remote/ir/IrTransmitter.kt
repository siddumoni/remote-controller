package com.siddu.remote.ir

import com.siddu.remote.ir.protocol.IrSignal

/** Result of handing a signal to the IR hardware. */
sealed interface TransmitResult {
    data object Ok : TransmitResult
    data object NoHardware : TransmitResult
    data class InvalidFrequency(val hz: Int) : TransmitResult
    data class Failed(val message: String) : TransmitResult
}

/** Abstraction over the phone's IR emitter so everything above it can be tested without hardware. */
interface IrTransmitter {
    val hasHardware: Boolean

    /** Carrier ranges reported by the emitter; empty when unavailable or not reported. */
    fun carrierRanges(): List<FrequencyRange>

    /** Blocking call: must not be made from the main thread. */
    fun transmit(signal: IrSignal): TransmitResult
}
