package com.siddu.remote.data

import android.content.Context
import com.siddu.remote.fire.FireLayout

/** Local-only persistence for the Fire TV address and the customized layout. */
interface FireSettings {
    fun endpoint(): String?
    fun setEndpoint(text: String?)
    fun layout(): FireLayout
    fun setLayout(layout: FireLayout)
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

    companion object {
        const val PREFS_NAME = "siddu_remote_fire"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_LAYOUT = "layout_v2"
    }
}

class InMemoryFireSettings(
    @Volatile private var endpoint: String? = null,
    @Volatile private var layout: FireLayout = FireLayout.DEFAULT,
) : FireSettings {
    override fun endpoint(): String? = endpoint

    override fun setEndpoint(text: String?) {
        endpoint = text?.takeIf { it.isNotBlank() }
    }

    override fun layout(): FireLayout = layout

    override fun setLayout(layout: FireLayout) {
        this.layout = layout
    }
}
