package com.siddu.remote.ir.profiles

import com.siddu.remote.ir.protocol.NecCode
import com.siddu.remote.ir.protocol.SharpCode
import com.siddu.remote.remote.RemoteCommand.BACK
import com.siddu.remote.remote.RemoteCommand.DOWN
import com.siddu.remote.remote.RemoteCommand.LEFT
import com.siddu.remote.remote.RemoteCommand.MENU
import com.siddu.remote.remote.RemoteCommand.OK
import com.siddu.remote.remote.RemoteCommand.PLAY_PAUSE
import com.siddu.remote.remote.RemoteCommand.POWER
import com.siddu.remote.remote.RemoteCommand.RIGHT
import com.siddu.remote.remote.RemoteCommand.SOURCE
import com.siddu.remote.remote.RemoteCommand.UP
import com.siddu.remote.remote.RemoteCommand.VOLUME_DOWN
import com.siddu.remote.remote.RemoteCommand.VOLUME_UP

/**
 * Built-in Sharp IR profiles.
 *
 * Every code below comes from a public community database (see each profile's [IrProfile.evidence]).
 * None of them has been verified against the owner's television: Sharp does not use one universal
 * code set, so the correct profile has to be found by testing. Where the databases hold no code
 * (e.g. Settings, Play/Pause on the Aquos set) the command is left unmapped on purpose.
 */
object SharpProfiles {

    /** Modern Sharp Aquos LCD/LED TVs: NEC Extended, address bytes 7F 00. */
    val AQUOS_NEC_EXT = IrProfile(
        id = "aquos_nec_ext",
        name = "Sharp Aquos (NEC Extended)",
        description = "NEC Extended, address 0x007F. Common on Sharp Aquos LCD/LED TVs. " +
            "Settings and Play/Pause have no published code and must be calibrated.",
        evidence = "Flipper-IRDB TVs/Sharp: Aquos.ir and Sharp_Aquos_32BG3E.ir (NECext, address 7F 00). " +
            "Back uses the set's Exit key. Not verified on the owner's TV.",
        codes = mapOf(
            POWER to NecCode(0x007F, 0x0A, extended = true),
            VOLUME_UP to NecCode(0x007F, 0x1E, extended = true),
            VOLUME_DOWN to NecCode(0x007F, 0x5F, extended = true),
            MENU to NecCode(0x007F, 0x57, extended = true),
            SOURCE to NecCode(0x007F, 0x53, extended = true),
            BACK to NecCode(0x007F, 0x4E, extended = true),
            OK to NecCode(0x007F, 0x5A, extended = true),
            UP to NecCode(0x007F, 0x5E, extended = true),
            DOWN to NecCode(0x007F, 0x56, extended = true),
            LEFT to NecCode(0x007F, 0x5B, extended = true),
            RIGHT to NecCode(0x007F, 0x58, extended = true),
        ),
        approximations = setOf(BACK),
    )

    /** Older Sharp LCD TVs (LC-20SH1E era) that use the Sharp 15-bit protocol, address 1. */
    val LEGACY_SHARP_15BIT = IrProfile(
        id = "legacy_sharp_15bit",
        name = "Sharp legacy (15-bit Sharp protocol)",
        description = "Sharp 15-bit protocol, address 1. For older Sharp LCD TVs. " +
            "Has no navigation, Back, Settings or Play/Pause codes; calibrate those if your TV needs them.",
        evidence = "IRDB codes/Sharp/TV/LC-20SH1E (Sharp protocol, device 1: Power 22, Vol+ 20, " +
            "Vol- 21, Menu 32, TV/Video 19). Power, Volume and Source confirmed working on the owner's TV; Menu did not respond, so use the IR test scanner.",
        codes = mapOf(
            POWER to SharpCode(1, 22),
            VOLUME_UP to SharpCode(1, 20),
            VOLUME_DOWN to SharpCode(1, 21),
            MENU to SharpCode(1, 32),
            SOURCE to SharpCode(1, 19),
        ),
    )

    /** Sharp TVs with the Roku platform: standard NEC, address 0x04. */
    val ROKU_NEC = IrProfile(
        id = "roku_nec",
        name = "Sharp Roku TV (NEC)",
        description = "Standard NEC, address 0x04. For Sharp TVs running Roku. " +
            "Roku remotes have no Menu, Settings or Source key, so those stay unmapped.",
        evidence = "Flipper-IRDB TVs/Sharp: Sharp_Roku_TV.ir (NEC, address 04). Not verified on the owner's TV.",
        codes = mapOf(
            POWER to NecCode(0x04, 0x08, extended = false),
            VOLUME_UP to NecCode(0x04, 0x02, extended = false),
            VOLUME_DOWN to NecCode(0x04, 0x03, extended = false),
            BACK to NecCode(0x04, 0x04, extended = false),
            OK to NecCode(0x04, 0x5A, extended = false),
            UP to NecCode(0x04, 0x56, extended = false),
            DOWN to NecCode(0x04, 0x57, extended = false),
            LEFT to NecCode(0x04, 0x58, extended = false),
            RIGHT to NecCode(0x04, 0x59, extended = false),
            PLAY_PAUSE to NecCode(0x04, 0x42, extended = false),
        ),
    )

    /** No built-in codes: every button is assigned by the user on the calibration screen. */
    val CUSTOM = IrProfile(
        id = "custom",
        name = "Custom (manual)",
        description = "Starts empty. Assign each button's protocol, address and command on the IR test screen.",
        evidence = "User-defined. Nothing is pre-filled.",
        codes = emptyMap(),
    )

    val all: List<IrProfile> = listOf(LEGACY_SHARP_15BIT, AQUOS_NEC_EXT, ROKU_NEC, CUSTOM)

    /** Confirmed on the owner's TV (Power, Volume, Source respond to the Sharp 15-bit codes at address 1). */
    val DEFAULT: IrProfile = LEGACY_SHARP_15BIT
}
