package com.siddu.remote.remote

import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.ir.protocol.IrCode

/**
 * Resolves a [RemoteCommand] to an [IrCode]. A user-assigned override always wins over the
 * profile's built-in code. A null result means "unmapped"; it is never replaced by a guess.
 */
class CommandRegistry(
    val profiles: List<IrProfile>,
    val defaultProfile: IrProfile,
) {
    init {
        require(profiles.isNotEmpty()) { "At least one profile is required" }
        require(profiles.map { it.id }.toSet().size == profiles.size) { "Profile ids must be unique" }
        require(defaultProfile in profiles) { "Default profile must be registered" }
    }

    /** Unknown or missing ids (e.g. a profile removed in an update) fall back to the default. */
    fun profile(id: String?): IrProfile = profiles.firstOrNull { it.id == id } ?: defaultProfile

    fun resolve(profile: IrProfile, command: RemoteCommand, override: IrCode?): IrCode? =
        override ?: profile.codes[command]
}
