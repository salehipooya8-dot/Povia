package com.povia.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Forest = Color(0xFF10251F)
private val Panel = Color(0xFF1A342B)
private val Mint = Color(0xFF80D6AE)
private val SoftText = Color(0xFFE7F1EC)

// Replace this with your deployed HTTPS backend URL.
// For Android Emulator only, local development can use http://10.0.2.2:3000/chat.
private const val BACKEND_URL = ""

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var speechReady = false

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            PoviaScreen(
                onListen = {
                    if (ContextCompat.checkSelfPermission(
                            this, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    ) startListening() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                onSpeak = { speak(it) }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("fa", "IR")
            speechReady = true
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            sendBroadcast(Intent("com.povia.SPEECH_UNAVAILABLE"))
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {}
            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    sendBroadcast(Intent("com.povia.SPEECH_RESULT").putExtra("text", text))
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun speak(text: String) {
        if (speechReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "povia_reply")
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun PoviaScreen(
    onListen: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf("POVIA آماده‌ست. چی کار می‌تونم برات انجام بدم؟") }

    DisposableEffect(Unit) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.povia.SPEECH_RESULT" -> {
                        val spoken = intent.getStringExtra("text").orEmpty()
                        input = spoken
                        if (spoken.isNotBlank()) {
                            scope.launch {
                                busy = true
                                val reply = getReply(spoken)
                                messages.add("تو: $spoken")
                                messages.add("POVIA: $reply")
                                onSpeak(reply)
                                busy = false
                                input = ""
                            }
                        }
                    }
                    "com.povia.SPEECH_UNAVAILABLE" -> messages.add("تشخیص صدا روی این دستگاه در دسترس نیست.")
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction("com.povia.SPEECH_RESULT")
            addAction("com.povia.SPEECH_UNAVAILABLE")
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mint,
            background = Forest,
            surface = Panel,
            onBackground = SoftText,
            onSurface = SoftText
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(Forest).padding(20.dp)
        ) {
            Text("POVIA", color = Mint, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("PERSONAL VOICE ASSISTANT", color = SoftText.copy(alpha = 0.65f), fontSize = 11.sp)
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .background(Panel, RoundedCornerShape(22.dp)).padding(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages) { line ->
                        Text(line, color = SoftText, fontSize = 15.sp)
                    }
                    if (busy) item { Text("در حال فکر کردن…", color = Mint) }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("پیامت رو بنویس…", color = SoftText.copy(alpha = 0.5f)) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SoftText,
                    unfocusedTextColor = SoftText,
                    focusedBorderColor = Mint,
                    unfocusedBorderColor = Mint.copy(alpha = 0.35f),
                    cursorColor = Mint
                ),
                trailingIcon = {
                    IconButton(
                        enabled = input.isNotBlank() && !busy,
                        onClick = {
                            val question = input.trim()
                            scope.launch {
                                busy = true
                                messages.add("تو: $question")
                                input = ""
                                val reply = getReply(question)
                                messages.add("POVIA: $reply")
                                onSpeak(reply)
                                busy = false
                            }
                        }
                    ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Mint) }
                }
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onListen,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Forest)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("صحبت با POVIA", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private suspend fun getReply(message: String): String = withContext(Dispatchers.IO) {
    if (BACKEND_URL.isBlank()) return@withContext localReply(message)
    try {
        val connection = (URL(BACKEND_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        connection.outputStream.use {
            it.write(JSONObject().put("message", message).toString().toByteArray(Charsets.UTF_8))
        }
        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        connection.disconnect()
        if (responseCode !in 200..299) return@withContext "ارتباط با سرور خطا داد: HTTP $responseCode"
        JSONObject(body).optString("reply", "پاسخی از سرور دریافت نشد.")
    } catch (_: Exception) {
        "به سرور POVIA وصل نشدم. اینترنت و آدرس سرور رو بررسی کن."
    }
}

private fun localReply(message: String): String {
    val q = message.lowercase(Locale.ROOT)
    return when {
        "سلام" in q -> "سلام! من پوویا هستم. آماده‌ام."
        "ساعت" in q -> "برای دیدن ساعت دقیق، ساعت گوشی رو بررسی کن."
        "اسمت" in q -> "من POVIA هستم، دستیار شخصی تو."
        "خداحافظ" in q -> "فعلاً! هر وقت لازم داشتی من اینجام."
        else -> "فعلاً در حالت آزمایشی هستم. برای پاسخ هوشمند، سرور امن POVIA رو وصل کن."
    }
}
