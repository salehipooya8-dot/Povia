package com.pouya.povia

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("povia_chat", Context.MODE_PRIVATE)
    fun load(): List<ChatMessage> {
        val raw = prefs.getString("messages", "[]") ?: "[]"
        val a = JSONArray(raw)
        return (0 until a.length()).mapNotNull { i ->
            runCatching {
                val o = a.getJSONObject(i)
                ChatMessage(o.getString("role"), o.getString("text"), o.optLong("time"))
            }.getOrNull()
        }
    }
    fun save(items: List<ChatMessage>) {
        val a = JSONArray()
        items.takeLast(150).forEach {
            a.put(JSONObject().put("role", it.role).put("text", it.text).put("time", it.time))
        }
        prefs.edit().putString("messages", a.toString()).apply()
    }
    fun clear() { prefs.edit().remove("messages").apply() }
}
