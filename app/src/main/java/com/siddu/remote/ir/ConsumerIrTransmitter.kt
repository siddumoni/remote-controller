package com.siddu.remote.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import com.siddu.remote.ir.protocol.IrSignal

/** Real transmitter backed by the platform [ConsumerIrManager] (the phone's physical IR blaster). */
class ConsumerIrTransmitter(context: Context) : IrTransmitter {

    private val manager: ConsumerIrManager? =
        context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    override val hasHardware: Boolean
        get() = try {
            manager?.hasIrEmitter() == true
        } catch (e: RuntimeException) {
            false
        }

    override fun carrierRanges(): List<FrequencyRange> = try {
        manager?.carrierFrequencies
            ?.map { FrequencyRange(it.minFrequency, it.maxFrequency) }
            .orEmpty()
    } catch (e: RuntimeException) {
        emptyList()
    }

    override fun transmit(signal: IrSignal): TransmitResult {
        val m = manager ?: return TransmitResult.NoHardware
        return try {
            m.transmit(signal.carrierHz, signal.pattern)
            TransmitResult.Ok
        } catch (e: IllegalArgumentException) {
            TransmitResult.InvalidFrequency(signal.carrierHz)
        } catch (e: RuntimeException) {
            TransmitResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }
}
