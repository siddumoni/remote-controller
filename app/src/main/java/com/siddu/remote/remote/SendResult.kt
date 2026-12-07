package com.siddu.remote.remote

/** Outcome of asking the remote to send a command. IR is one-way, so "Sent" never means "TV obeyed". */
sealed interface SendResult {
    val command: RemoteCommand

    data class Sent(
        override val command: RemoteCommand,
        val profileName: String,
        val carrierHz: Int,
    ) : SendResult

    data class Unmapped(override val command: RemoteCommand, val profileName: String) : SendResult

    data class NoHardware(override val command: RemoteCommand) : SendResult

    data class InvalidFrequency(override val command: RemoteCommand, val requestedHz: Int) : SendResult

    /** An identical press arrived within the debounce window and was dropped. */
    data class Debounced(override val command: RemoteCommand) : SendResult

    data class Failed(override val command: RemoteCommand, val message: String) : SendResult
}

/** A result stamped with a sequence number so repeated identical results still reach the UI. */
data class SendEvent(val seq: Long, val result: SendResult)

fun SendResult.userMessage(): String = when (this) {
    is SendResult.Sent -> "Sent ${command.label}"
    is SendResult.Unmapped -> "${command.label} has no code in \"$profileName\". Open Settings > IR test to assign one."
    is SendResult.NoHardware -> "No IR transmitter on this device"
    is SendResult.InvalidFrequency -> "$requestedHz Hz is outside this phone's IR range"
    is SendResult.Debounced -> ""
    is SendResult.Failed -> "Transmit failed: $message"
}
