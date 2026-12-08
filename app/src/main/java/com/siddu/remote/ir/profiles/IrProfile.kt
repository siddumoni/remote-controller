package com.siddu.remote.ir.profiles

import com.siddu.remote.ir.protocol.IrCode
import com.siddu.remote.remote.RemoteCommand

/**
 * A named set of IR codes for one family of Sharp TVs.
 *
 * [codes] only contains commands for which a code source exists. Commands missing from the map are
 * deliberately unmapped (never guessed) and can be filled in on the calibration screen.
 * [approximations] lists mapped commands whose source key is a close match rather than an exact one.
 */
data class IrProfile(
    val id: String,
    val name: String,
    val description: String,
    val evidence: String,
    val codes: Map<RemoteCommand, IrCode>,
    val approximations: Set<RemoteCommand> = emptySet(),
) {
    val unmappedCommands: List<RemoteCommand> get() = RemoteCommand.entries.filter { it !in codes }
}
