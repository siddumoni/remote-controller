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

    fun tvLayout(): com.siddu.remote.remote.TvLayout
    fun setTvLayout(layout: com.siddu.remote.remote.TvLayout)

    /** Names of Sharp TV widget buttons the user hid. */
    fun widgetHidden(): Set<String>
    fun setWidgetHidden(hidden: Set<String>)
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

    override fun tvLayout(): com.siddu.remote.remote.TvLayout =
        com.siddu.remote.remote.TvLayout.deserialize(prefs.getString(KEY_TV_LAYOUT, null))

    override fun setTvLayout(layout: com.siddu.remote.remote.TvLayout) {
        prefs.edit().putString(KEY_TV_LAYOUT, layout.serialize()).apply()
    }

    override fun widgetHidden(): Set<String> = prefs.getStringSet(KEY_WIDGET_HIDDEN, emptySet()).orEmpty().toSet()

    override fun setWidgetHidden(hidden: Set<String>) {
        prefs.edit().putStringSet(KEY_WIDGET_HIDDEN, hidden.toSet()).apply()
    }

    companion object {
        private const val KEY_WIDGET_HIDDEN = "widget_hidden_v1"
        const val PREFS_NAME = "siddu_remote_settings"
        private const val KEY_PROFILE = "profile"
        private const val KEY_TV_LAYOUT = "tv_layout_v2"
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

    @Volatile
    private var tv: com.siddu.remote.remote.TvLayout = com.siddu.remote.remote.TvLayout.DEFAULT

    override fun tvLayout(): com.siddu.remote.remote.TvLayout = tv

    override fun setTvLayout(layout: com.siddu.remote.remote.TvLayout) {
        tv = layout
    }

    @Volatile
    private var hidden: Set<String> = emptySet()

    override fun widgetHidden(): Set<String> = hidden

    override fun setWidgetHidden(hidden: Set<String>) {
        this.hidden = hidden.toSet()
    }
}
