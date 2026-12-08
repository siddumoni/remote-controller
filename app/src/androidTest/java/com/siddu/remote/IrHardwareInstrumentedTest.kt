package com.siddu.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.siddu.remote.data.InMemorySettingsRepository
import com.siddu.remote.ir.ConsumerIrTransmitter
import com.siddu.remote.ir.FrequencyRange
import com.siddu.remote.ir.MockIrTransmitter
import com.siddu.remote.ir.TransmitResult
import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.ir.protocol.NecEncoder
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IrHardwareInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun graph(transmitter: MockIrTransmitter) =
        AppGraph(context, transmitter, InMemorySettingsRepository())

    @Test
    fun realTransmitterReportsAConsistentHardwareState() {
        val transmitter = ConsumerIrTransmitter(context)
        if (!transmitter.hasHardware) {
            // CI emulators have no IR blaster: everything must degrade gracefully.
            assertTrue(transmitter.carrierRanges().isEmpty())
            assertEquals(
                TransmitResult.NoHardware,
                transmitter.transmit(NecEncoder.encode(0x007F, 0x0A, extended = true)),
            )
        } else {
            // On a phone with an IR blaster the platform must report at least one range.
            assertTrue(transmitter.carrierRanges().isNotEmpty())
        }
    }

    @Test
    fun hardwareUnavailableIsReportedAndNothingIsSent() {
        val mock = MockIrTransmitter(hasHardware = false)
        val result = graph(mock).controller.sendBlocking(RemoteCommand.POWER)

        assertTrue(result is SendResult.NoHardware)
        assertTrue(mock.sent.isEmpty())
    }

    @Test
    fun hardwareAvailableTransmitsTheEncodedSignal() {
        val mock = MockIrTransmitter(hasHardware = true)
        val result = graph(mock).controller.sendBlocking(RemoteCommand.POWER)

        assertTrue(result is SendResult.Sent)
        assertEquals(listOf(SharpProfiles.DEFAULT.codes.getValue(RemoteCommand.POWER).encode()), mock.sent)
    }

    @Test
    fun invalidFrequencyIsRejectedBeforeReachingTheHardware() {
        val mock = MockIrTransmitter(ranges = listOf(FrequencyRange(1_000, 2_000)))
        val result = graph(mock).controller.sendBlocking(RemoteCommand.POWER)

        assertTrue(result is SendResult.InvalidFrequency)
        assertTrue(mock.sent.isEmpty())
    }

    @Test
    fun driverFailureIsReportedWithoutCrashing() {
        val mock = MockIrTransmitter(failure = TransmitResult.Failed("driver error"))
        val result = graph(mock).controller.sendBlocking(RemoteCommand.POWER)

        assertEquals(SendResult.Failed(RemoteCommand.POWER, "driver error"), result)
    }
}
