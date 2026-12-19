package com.pouya.povia

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class Assistant(private val context: Context) {
    private val prefs = Prefs(context)
    private val client = OkHttpClient.Builder()
        .callTimeout(90, TimeUnit.SECONDS).connectTimeout(20, TimeUnit.SECONDS).build()

    suspend fun reply(history: List<ChatMessage>, prompt: String): String {
        val endpoint = prefs.endpoint.trim()
        if (endpoint.isBlank()) return localReply(prompt)
        return withContext(Dispatchers.IO) {
            try {
                val messages = JSONArray()
                messages.put(JSONObject().put("role", "system").put("content",
                    "You are POVIA, a helpful Persian-speaking personal assistant. Reply naturally and concisely in the user's language."))
                history.takeLast(20).forEach { m ->
                    if (m.role == "user" || m.role == "assistant")
                        messages.put(JSONObject().put("role", m.role).put("content", m.text))
                }
                messages.put(JSONObject().put("role", "user").put("content", prompt))
                val body = JSONObject().put("messages", messages)
                val requestBuilder = Request.Builder().url(endpoint)
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                if (prefs.apiKey.isNotBlank()) requestBuilder.header("Authorization", "Bearer ${prefs.apiKey}")
                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) error("Server error: ${response.code}")
                    val json = JSONObject(response.body?.string().orEmpty())
                    json.optString("reply").ifBlank { "پاسخ سرور خالی بود." }
                }
            } catch (e: Exception) {
                "ارتباط با سرور برقرار نشد: ${e.message ?: "خطای نامشخص"}\nبرای پاسخ هوشمند، آدرس سرور را در تنظیمات بررسی کن."
            }
        }
    }

    private fun localReply(input: String): String {
        val s = input.trim().lowercase()
        return when {
            s.contains("سلام") -> "سلام! من پوویا هستم. چه کاری از دستم برمیاد؟"
            s.contains("ساعت") -> "برای دیدن ساعت دقیق، ساعت دستگاهت رو بررسی کن."
            s.contains("اسمت") -> "من POVIA هستم، دستیار شخصی تو."
            s.contains("خوبی") || s.contains("چطوری") -> "خوبم و آماده‌ام کمکت کنم."
            s.contains("کمک") -> "می‌تونم گفت‌وگو کنم، متن رو با صدا بخونم و چند فرمان ساده محلی اجرا کنم. برای هوش مصنوعی آنلاین، سرور رو تنظیم کن."
            else -> "این فرمان در حالت آفلاین تعریف نشده. برای پاسخ هوشمند، آدرس Backend رو در تنظیمات وارد کن."
        }
    }
}
