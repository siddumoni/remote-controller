package com.siddu.remote.remote

import com.siddu.remote.data.InMemorySettingsRepository
import com.siddu.remote.ir.FrequencyRange
import com.siddu.remote.ir.IrTransmitter
import com.siddu.remote.ir.MockIrTransmitter
import com.siddu.remote.ir.TransmitResult
import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.ir.protocol.IrSignal
import com.siddu.remote.ir.protocol.NecCode
import com.siddu.remote.ir.protocol.NecEncoder
import com.siddu.remote.ir.protocol.SharpEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

class RemoteControllerTest {

    private val direct = Executor { it.run() }

    /** Most tests exercise the Aquos NEC codes, so they select that profile explicitly. */
    private fun aquos() = InMemorySettingsRepository().apply { setSelectedProfileId(SharpProfiles.AQUOS_NEC_EXT.id) }
    private var now = 1_000L

    private fun controller(
        transmitter: IrTransmitter,
        settings: InMemorySettingsRepository = aquos(),
        executor: Executor = direct,
    ) = RemoteController(
        transmitter = transmitter,
        registry = CommandRegistry(SharpProfiles.all, SharpProfiles.DEFAULT),
        settings = settings,
        executor = executor,
        clock = { now },
        minRepeatIntervalMs = 60,
    )

    private fun RemoteController.sendAndWait(command: RemoteCommand): SendResult {
        var result: SendResult? = null
        send(command) { result = it }
        return requireNotNull(result) { "callback was not invoked" }
    }

    @Test
    fun `mapped command transmits the encoded signal at 38 kHz`() {
        val tx = MockIrTransmitter()
        val result = controller(tx).sendAndWait(RemoteCommand.POWER)

        assertTrue(result is SendResult.Sent)
        assertEquals(1, tx.sent.size)
        assertEquals(NecEncoder.encode(0x007F, 0x0A, extended = true), tx.sent[0])
        assertEquals(38_000, (result as SendResult.Sent).carrierHz)
    }

    @Test
    fun `unmapped command transmits nothing and says so`() {
        val tx = MockIrTransmitter()
        val result = controller(tx).sendAndWait(RemoteCommand.SETTINGS)

        assertTrue(result is SendResult.Unmapped)
        assertTrue(tx.sent.isEmpty())
        assertTrue(result.userMessage().contains("Settings"))
    }

    @Test
    fun `missing hardware is reported and nothing is sent`() {
        val tx = MockIrTransmitter(hasHardware = false)
        val result = controller(tx).sendAndWait(RemoteCommand.POWER)

        assertTrue(result is SendResult.NoHardware)
        assertTrue(tx.sent.isEmpty())
    }

    @Test
    fun `carrier far outside the supported range is rejected`() {
        val tx = MockIrTransmitter(ranges = listOf(FrequencyRange(1_000, 2_000)))
        val result = controller(tx).sendAndWait(RemoteCommand.POWER)

        assertEquals(SendResult.InvalidFrequency(RemoteCommand.POWER, 38_000), result)
        assertTrue(tx.sent.isEmpty())
    }

    @Test
    fun `carrier slightly outside the range is moved to the nearest supported edge`() {
        val tx = MockIrTransmitter(ranges = listOf(FrequencyRange(30_000, 36_000)))
        val result = controller(tx).sendAndWait(RemoteCommand.POWER)

        assertTrue(result is SendResult.Sent)
        assertEquals(36_000, (result as SendResult.Sent).carrierHz)
        assertEquals(36_000, tx.sent.single().carrierHz)
    }

    @Test
    fun `transmit failure from the driver is surfaced`() {
        val tx = MockIrTransmitter(failure = TransmitResult.Failed("driver died"))
        val result = controller(tx).sendAndWait(RemoteCommand.POWER)

        assertEquals(SendResult.Failed(RemoteCommand.POWER, "driver died"), result)
    }

    @Test
    fun `an unexpected exception from the transmitter becomes a failure instead of a crash`() {
        val exploding = object : IrTransmitter {
            override val hasHardware = true
            override fun carrierRanges() = emptyList<FrequencyRange>()
            override fun transmit(signal: IrSignal): TransmitResult = throw IllegalStateException("kaboom")
        }
        val result = controller(exploding).sendAndWait(RemoteCommand.POWER)

        assertEquals(SendResult.Failed(RemoteCommand.POWER, "kaboom"), result)
    }

    @Test
    fun `a rejected executor reports the transmitter as busy`() {
        val rejecting = Executor { throw RejectedExecutionException() }
        val result = controller(MockIrTransmitter(), executor = rejecting).sendAndWait(RemoteCommand.POWER)

        assertEquals(SendResult.Failed(RemoteCommand.POWER, "Transmitter busy"), result)
    }

    @Test
    fun `a throwing callback does not break the controller`() {
        val tx = MockIrTransmitter()
        val c = controller(tx)
        c.send(RemoteCommand.POWER) { throw IllegalStateException("callback bug") }
        now += 100
        assertTrue(c.sendAndWait(RemoteCommand.POWER) is SendResult.Sent)
        assertEquals(2, tx.sent.size)
    }

    @Test
    fun `identical presses inside the debounce window are dropped`() {
        val tx = MockIrTransmitter()
        val c = controller(tx)

        assertTrue(c.sendAndWait(RemoteCommand.POWER) is SendResult.Sent)
        now += 30
        assertTrue(c.sendAndWait(RemoteCommand.POWER) is SendResult.Debounced)
        assertEquals(1, tx.sent.size)

        now += 40 // 70 ms since the last transmitted press
        assertTrue(c.sendAndWait(RemoteCommand.POWER) is SendResult.Sent)
        assertEquals(2, tx.sent.size)
    }

    @Test
    fun `held-key repeat interval is never debounced`() {
        val tx = MockIrTransmitter()
        val c = controller(tx)
        repeat(5) {
            assertTrue(c.sendAndWait(RemoteCommand.VOLUME_UP) is SendResult.Sent)
            now += 130
        }
        assertEquals(5, tx.sent.size)
    }

    @Test
    fun `different buttons pressed rapidly are all transmitted in tap order`() {
        val tx = MockIrTransmitter()
        val c = controller(tx)

        c.sendAndWait(RemoteCommand.VOLUME_UP)
        c.sendAndWait(RemoteCommand.VOLUME_DOWN)
        c.sendAndWait(RemoteCommand.UP)
        c.sendAndWait(RemoteCommand.OK)

        assertEquals(
            listOf(0x1E, 0x5F, 0x5E, 0x5A).map { NecEncoder.encode(0x007F, it, extended = true) },
            tx.sent,
        )
    }

    @Test
    fun `selected profile decides the protocol`() {
        val settings = InMemorySettingsRepository().apply { setSelectedProfileId(SharpProfiles.LEGACY_SHARP_15BIT.id) }
        val tx = MockIrTransmitter()

        controller(tx, settings).sendAndWait(RemoteCommand.POWER)

        assertEquals(SharpEncoder.encode(1, 22), tx.sent.single())
    }

    @Test
    fun `a saved override makes an unmapped button work and beats the profile code`() {
        val settings = aquos()
        val profileId = SharpProfiles.AQUOS_NEC_EXT.id
        settings.setOverride(profileId, RemoteCommand.SETTINGS, NecCode(0x007F, 0x11, true))
        settings.setOverride(profileId, RemoteCommand.POWER, NecCode(0x007F, 0x99, true))
        val tx = MockIrTransmitter()
        val c = controller(tx, settings)

        assertTrue(c.sendAndWait(RemoteCommand.SETTINGS) is SendResult.Sent)
        assertTrue(c.sendAndWait(RemoteCommand.POWER) is SendResult.Sent)

        assertEquals(
            listOf(0x11, 0x99).map { NecEncoder.encode(0x007F, it, extended = true) },
            tx.sent,
        )
    }

    @Test
    fun `overrides belong to their own profile`() {
        val settings = aquos()
        settings.setOverride(SharpProfiles.ROKU_NEC.id, RemoteCommand.POWER, NecCode(0x04, 0x77, false))
        val tx = MockIrTransmitter()

        controller(tx, settings).sendAndWait(RemoteCommand.POWER) // default (Aquos) profile selected

        assertEquals(NecEncoder.encode(0x007F, 0x0A, extended = true), tx.sent.single())
    }

    @Test
    fun `sendCode transmits an explicit code and ignores profile and debounce`() {
        val tx = MockIrTransmitter()
        val c = controller(tx)
        val code = NecCode(0x007F, 0x33, true)
        var first: SendResult? = null
        var second: SendResult? = null

        c.sendCode(RemoteCommand.SETTINGS, code) { first = it }
        c.sendCode(RemoteCommand.SETTINGS, code) { second = it }

        assertTrue(first is SendResult.Sent)
        assertTrue(second is SendResult.Sent)
        assertEquals(2, tx.sent.size)
    }

    @Test
    fun `events publish each result with a growing sequence but skip debounced presses`() {
        val c = controller(MockIrTransmitter())
        assertEquals(null, c.events.value)

        c.sendAndWait(RemoteCommand.POWER)
        val first = c.events.value
        assertNotNull(first)
        assertTrue(first!!.result is SendResult.Sent)

        now += 10
        c.sendAndWait(RemoteCommand.POWER) // debounced
        assertEquals(first, c.events.value)

        now += 100
        c.sendAndWait(RemoteCommand.POWER)
        assertEquals(first.seq + 1, c.events.value!!.seq)
    }

    @Test
    fun `user messages are readable for every outcome`() {
        val results = listOf(
            SendResult.Sent(RemoteCommand.POWER, "p", 38_000),
            SendResult.Unmapped(RemoteCommand.MENU, "p"),
            SendResult.NoHardware(RemoteCommand.POWER),
            SendResult.InvalidFrequency(RemoteCommand.POWER, 38_000),
            SendResult.Failed(RemoteCommand.POWER, "x"),
        )
        results.forEach { assertTrue(it.userMessage().isNotBlank()) }
        assertEquals("", SendResult.Debounced(RemoteCommand.POWER).userMessage())
    }
}
