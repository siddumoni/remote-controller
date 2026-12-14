package com.siddu.remote.data

import android.content.Context
import com.siddu.remote.fire.FireFastProfile
import com.siddu.remote.fire.FireLayout

/** Local-only persistence for the Fire TV address and the customized layout. */
interface FireSettings {
    fun endpoint(): String?
    fun setEndpoint(text: String?)
    fun layout(): FireLayout
    fun setLayout(layout: FireLayout)

    /** The Fire TV home-screen widget has its own layout, separate from the app screen. */
    fun widgetLayout(): FireLayout
    fun setWidgetLayout(layout: FireLayout)

    /** Fast (sendevent) key profile, or null when fast mode is off. */
    fun fast(): FireFastProfile?
    fun setFast(profile: FireFastProfile?)

    /** Client token from pairing with the Fire TV (official remote protocol), or null when not paired. */
    fun token(): String?
    fun setToken(token: String?)
}

class SharedPrefsFireSettings(context: Context) : FireSettings {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun endpoint(): String? = prefs.getString(KEY_ENDPOINT, null)

    override fun setEndpoint(text: String?) {
        val editor = prefs.edit()
        if (text.isNullOrBlank()) editor.remove(KEY_ENDPOINT) else editor.putString(KEY_ENDPOINT, text)
        editor.apply()
    }

    override fun layout(): FireLayout = FireLayout.deserialize(prefs.getString(KEY_LAYOUT, null))

    override fun setLayout(layout: FireLayout) {
        prefs.edit().putString(KEY_LAYOUT, layout.serialize()).apply()
    }

    override fun widgetLayout(): FireLayout = FireLayout.deserialize(prefs.getString(KEY_WIDGET_LAYOUT, null))

    override fun setWidgetLayout(layout: FireLayout) {
        prefs.edit().putString(KEY_WIDGET_LAYOUT, layout.serialize()).apply()
    }

    override fun token(): String? = prefs.getString(KEY_TOKEN, null)

    override fun setToken(token: String?) {
        val editor = prefs.edit()
        if (token.isNullOrBlank()) editor.remove(KEY_TOKEN) else editor.putString(KEY_TOKEN, token)
        editor.apply()
    }

    override fun fast(): FireFastProfile? = FireFastProfile.deserialize(prefs.getString(KEY_FAST, null))

    override fun setFast(profile: FireFastProfile?) {
        val editor = prefs.edit()
        if (profile == null) editor.remove(KEY_FAST) else editor.putString(KEY_FAST, profile.serialize())
        editor.apply()
    }

    companion object {
        private const val KEY_FAST = "fast"
        private const val KEY_TOKEN = "lightning_token"
        const val PREFS_NAME = "siddu_remote_fire"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_LAYOUT = "layout_v4"
        private const val KEY_WIDGET_LAYOUT = "widget_layout_v1"
    }
}

class InMemoryFireSettings(
    @Volatile private var endpoint: String? = null,
    @Volatile private var layout: FireLayout = FireLayout.DEFAULT,
    @Volatile private var fast: FireFastProfile? = null,
) : FireSettings {
    @Volatile private var token: String? = null

    override fun token(): String? = token

    override fun setToken(token: String?) {
        this.token = token?.takeIf { it.isNotBlank() }
    }

    override fun fast(): FireFastProfile? = fast

    override fun setFast(profile: FireFastProfile?) {
        fast = profile
    }

    override fun endpoint(): String? = endpoint

    override fun setEndpoint(text: String?) {
        endpoint = text?.takeIf { it.isNotBlank() }
    }

    override fun layout(): FireLayout = layout

    override fun setLayout(layout: FireLayout) {
        this.layout = layout
    }

    @Volatile private var widget: FireLayout = FireLayout.DEFAULT

    override fun widgetLayout(): FireLayout = widget

    override fun setWidgetLayout(layout: FireLayout) {
        widget = layout
    }
}
