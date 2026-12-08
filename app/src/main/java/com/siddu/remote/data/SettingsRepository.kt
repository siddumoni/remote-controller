package com.siddu.remote.data

import android.content.Context
import android.content.SharedPreferences
import com.siddu.remote.ir.protocol.IrCode
import com.siddu.remote.ir.protocol.IrCodeSerializer
import com.siddu.remote.remote.RemoteCommand
import java.util.concurrent.ConcurrentHashMap

/** Local-only persistence for the selected profile and user-assigned code overrides. */
interface SettingsRepository {
    fun selectedProfileId(): String?
    fun setSelectedProfileId(id: String)
    fun overrideFor(profileId: String, command: RemoteCommand): IrCode?
    fun setOverride(profileId: String, command: RemoteCommand, code: IrCode?)
}

/** SharedPreferences-backed implementation; a tiny file, no extra dependency, safe to read from a receiver. */
class SharedPrefsSettingsRepository(context: Context) : SettingsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun selectedProfileId(): String? = prefs.getString(KEY_PROFILE, null)

    override fun setSelectedProfileId(id: String) {
        prefs.edit().putString(KEY_PROFILE, id).apply()
    }

    override fun overrideFor(profileId: String, command: RemoteCommand): IrCode? =
        IrCodeSerializer.deserialize(prefs.getString(overrideKey(profileId, command), null))

    override fun setOverride(profileId: String, command: RemoteCommand, code: IrCode?) {
        val editor = prefs.edit()
        val key = overrideKey(profileId, command)
        if (code == null) editor.remove(key) else editor.putString(key, IrCodeSerializer.serialize(code))
        editor.apply()
    }

    private fun overrideKey(profileId: String, command: RemoteCommand) = "override.$profileId.${command.name}"

    companion object {
        const val PREFS_NAME = "siddu_remote_settings"
        private const val KEY_PROFILE = "profile"
    }
}

/** Volatile implementation for tests. */
class InMemorySettingsRepository : SettingsRepository {
    @Volatile
    private var profileId: String? = null
    private val overrides = ConcurrentHashMap<String, IrCode>()

    override fun selectedProfileId(): String? = profileId

    override fun setSelectedProfileId(id: String) {
        profileId = id
    }

    override fun overrideFor(profileId: String, command: RemoteCommand): IrCode? = overrides["$profileId.${command.name}"]

    override fun setOverride(profileId: String, command: RemoteCommand, code: IrCode?) {
        val key = "$profileId.${command.name}"
        if (code == null) overrides.remove(key) else overrides[key] = code
    }
}
