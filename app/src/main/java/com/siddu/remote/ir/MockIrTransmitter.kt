package com.siddu.remote.ir

import com.siddu.remote.ir.protocol.IrSignal
import java.util.concurrent.CopyOnWriteArrayList

/**
 * In-memory transmitter used by unit and instrumentation tests so they run without IR hardware.
 * Records every signal it is asked to send; [failure] makes the next transmits fail on demand.
 */
class MockIrTransmitter(
    override val hasHardware: Boolean = true,
    private val ranges: List<FrequencyRange> = listOf(FrequencyRange(30_000, 60_000)),
    @Volatile var failure: TransmitResult? = null,
) : IrTransmitter {

    private val recorded = CopyOnWriteArrayList<IrSignal>()

    val sent: List<IrSignal> get() = recorded

    override fun carrierRanges(): List<FrequencyRange> = if (hasHardware) ranges else emptyList()

    override fun transmit(signal: IrSignal): TransmitResult {
        failure?.let { return it }
        if (!hasHardware) return TransmitResult.NoHardware
        recorded.add(signal)
        return TransmitResult.Ok
    }
}
