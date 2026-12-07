package com.siddu.remote.remote

import com.siddu.remote.data.SettingsRepository
import com.siddu.remote.ir.FrequencyResolution
import com.siddu.remote.ir.FrequencyValidator
import com.siddu.remote.ir.IrTransmitter
import com.siddu.remote.ir.TransmitResult
import com.siddu.remote.ir.protocol.IrCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/**
 * Single entry point for sending IR commands, shared by the app UI and the home-screen widget.
 *
 * Every send runs on [executor] (a single background thread in production), so transmissions are
 * serialized in tap order and the main thread is never blocked by the IR driver. Identical presses
 * closer together than [minRepeatIntervalMs] are dropped as accidental double-taps; different
 * buttons are never debounced against each other.
 */
class RemoteController(
    private val transmitter: IrTransmitter,
    private val registry: CommandRegistry,
    private val settings: SettingsRepository,
    private val executor: Executor,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val minRepeatIntervalMs: Long = DEFAULT_MIN_REPEAT_INTERVAL_MS,
) {
    private val lock = Any()
    private val lastSentAt = HashMap<RemoteCommand, Long>()
    private var seq = 0L

    private val _events = MutableStateFlow<SendEvent?>(null)
    val events: StateFlow<SendEvent?> = _events.asStateFlow()

    /** Sends [command] using the selected profile (plus any user override). [onResult] is always called once. */
    fun send(command: RemoteCommand, onResult: (SendResult) -> Unit = {}) {
        submit(command, onResult) { sendNow(command) }
    }

    /** Sends an explicit [code] for calibration/testing, bypassing profiles and debouncing. */
    fun sendCode(command: RemoteCommand, code: IrCode, onResult: (SendResult) -> Unit = {}) {
        submit(command, onResult) { transmit(command, code, "manual test") }
    }

    private fun submit(command: RemoteCommand, onResult: (SendResult) -> Unit, work: () -> SendResult) {
        val task = Runnable {
            val result = try {
                work()
            } catch (t: Throwable) {
                SendResult.Failed(command, t.message ?: t.javaClass.simpleName)
            }
            deliver(result, onResult)
        }
        try {
            executor.execute(task)
        } catch (e: RejectedExecutionException) {
            deliver(SendResult.Failed(command, "Transmitter busy"), onResult)
        }
    }

    private fun deliver(result: SendResult, onResult: (SendResult) -> Unit) {
        if (result !is SendResult.Debounced) {
            synchronized(lock) { seq += 1; _events.value = SendEvent(seq, result) }
        }
        try {
            onResult(result)
        } catch (t: Throwable) {
            // A misbehaving callback must never break the transmit thread.
        }
    }

    private fun sendNow(command: RemoteCommand): SendResult {
        val profile = registry.profile(settings.selectedProfileId())
        val code = registry.resolve(profile, command, settings.overrideFor(profile.id, command))
            ?: return SendResult.Unmapped(command, profile.name)
        if (isDebounced(command)) return SendResult.Debounced(command)
        return transmit(command, code, profile.name)
    }

    private fun isDebounced(command: RemoteCommand): Boolean = synchronized(lock) {
        val now = clock()
        val last = lastSentAt[command]
        if (last != null && now - last < minRepeatIntervalMs) {
            true
        } else {
            lastSentAt[command] = now
            false
        }
    }

    private fun transmit(command: RemoteCommand, code: IrCode, profileName: String): SendResult {
        if (!transmitter.hasHardware) return SendResult.NoHardware(command)

        val signal = code.encode()
        val hz = when (val resolution = FrequencyValidator.resolve(signal.carrierHz, transmitter.carrierRanges())) {
            is FrequencyResolution.Rejected -> return SendResult.InvalidFrequency(command, signal.carrierHz)
            else -> resolution.hz
        }

        return when (val result = transmitter.transmit(signal.withCarrier(hz))) {
            TransmitResult.Ok -> SendResult.Sent(command, profileName, hz)
            TransmitResult.NoHardware -> SendResult.NoHardware(command)
            is TransmitResult.InvalidFrequency -> SendResult.InvalidFrequency(command, result.hz)
            is TransmitResult.Failed -> SendResult.Failed(command, result.message)
        }
    }

    companion object {
        /** Long enough to swallow a double-fired tap, short enough that held-key repeats (~130 ms) pass. */
        const val DEFAULT_MIN_REPEAT_INTERVAL_MS = 60L
    }
}
