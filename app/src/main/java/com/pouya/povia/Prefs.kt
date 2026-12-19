package com.pouya.povia

import android.content.Context

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("povia_settings", Context.MODE_PRIVATE)
    var endpoint: String
        get() = p.getString("endpoint", "") ?: ""
        set(v) { p.edit().putString("endpoint", v.trim()).apply() }
    var assistantName: String
        get() = p.getString("assistant_name", "POVIA") ?: "POVIA"
        set(v) { p.edit().putString("assistant_name", v).apply() }
    var voiceReplies: Boolean
        get() = p.getBoolean("voice_replies", true)
        set(v) { p.edit().putBoolean("voice_replies", v).apply() }
    var overlayEnabled: Boolean
        get() = p.getBoolean("overlay_enabled", false)
        set(v) { p.edit().putBoolean("overlay_enabled", v).apply() }
    var apiKey: String
        get() = p.getString("api_key", "") ?: ""
        set(v) { p.edit().putString("api_key", v).apply() }
}
