package com.pouya.povia

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

private val Forest = Color(0xFF0B1713)
private val Panel = Color(0xFF142820)
private val Mint = Color(0xFF72D6A4)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { PoviaApp(
            onSpeak = { speak(it) },
            onListen = { startListening(it) },
            onOverlay = { toggleOverlay(it) },
            onVoiceService = { enabled ->
                if (enabled) {
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(Intent(this, VoiceService::class.java))
                    else startService(Intent(this, VoiceService::class.java))
                } else stopService(Intent(this, VoiceService::class.java))
            }
        ) }
    }
    override fun onInit(status: Int) { ttsReady = status == TextToSpeech.SUCCESS }
    private fun speak(text: String) {
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "povia_reply")
    }
    private fun startListening(callback: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { callback("تشخیص گفتار روی این دستگاه در دسترس نیست."); return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { callback("تشخیص صدا ناموفق بود. دوباره امتحان کن.") }
            override fun onResults(results: Bundle?) {
                callback(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())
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
        recognizer?.startListening(intent)
    }
    private fun toggleOverlay(enabled: Boolean) {
        if (enabled) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else startService(Intent(this, OverlayService::class.java))
        } else stopService(Intent(this, OverlayService::class.java))
    }
    override fun onDestroy() {
        recognizer?.destroy()
        tts.stop(); tts.shutdown()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoviaApp(
    onSpeak: (String) -> Unit,
    onListen: ((String) -> Unit) -> Unit,
    onOverlay: (Boolean) -> Unit,
    onVoiceService: (Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { Prefs(context) }
    val store = remember { ChatStore(context) }
    val assistant = remember { Assistant(context) }
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf(store.load()) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var endpoint by remember { mutableStateOf(prefs.endpoint) }
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var voice by remember { mutableStateOf(prefs.voiceReplies) }
    var overlay by remember { mutableStateOf(prefs.overlayEnabled) }
    var service by remember { mutableStateOf(false) }
    var assistantName by remember { mutableStateOf(prefs.assistantName) }

    fun add(role: String, text: String) {
        messages = messages + ChatMessage(role, text)
        store.save(messages)
    }
    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return
        add("user", clean); input = ""; busy = true
        scope.launch {
            val answer = assistant.reply(messages, clean)
            add("assistant", answer)
            if (voice) onSpeak(answer)
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, background = Forest, surface = Panel,
        onPrimary = Forest, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Forest, topBar = {
            TopAppBar(
                title = { Column { Text(assistantName, color = Mint); Text("Personal assistant", fontSize = 11.sp, color = Color.LightGray) } },
                actions = {
                    IconButton(onClick = { settings = !settings }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                    IconButton(onClick = { messages = emptyList(); store.clear() }) { Icon(Icons.Default.Delete, "Clear chat", tint = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Forest)
            )
        }) { padding ->
            if (settings) {
                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text("تنظیمات POVIA", color = Mint, fontSize = 22.sp) }
                    item { OutlinedTextField(assistantName, { assistantName = it }, label = { Text("نام دستیار") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(endpoint, { endpoint = it }, label = { Text("Backend URL") }, placeholder = { Text("https://your-server.example/chat") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(apiKey, { apiKey = it }, label = { Text("کلید دسترسی سرور (اختیاری)") }, modifier = Modifier.fillMaxWidth()) }
                    item { Row(verticalAlignment = Alignment.CenterVertically) { Switch(voice, { voice = it }); Spacer(Modifier.width(8.dp)); Text("پاسخ صوتی") } }
                    item { Row(verticalAlignment = Alignment.CenterVertically) { Switch(overlay, { overlay = it; prefs.overlayEnabled = it; onOverlay(it) }); Spacer(Modifier.width(8.dp)); Text("حباب شناور (نیازمند مجوز نمایش روی برنامه‌ها)") } }
                    item { Button(onClick = { service = !service; onVoiceService(service) }) { Text(if (service) "توقف سرویس صوتی" else "فعال‌سازی اعلان سرویس صوتی") } }
                    item { Button(onClick = {
                        prefs.endpoint = endpoint; prefs.apiKey = apiKey; prefs.voiceReplies = voice
                        prefs.assistantName = assistantName
                        settings = false
                    }) { Text("ذخیره تنظیمات") } }
                    item { Text("نکته: سرویس صوتی در این نسخه اعلان foreground را فعال می‌کند؛ شنود دائمی و کلمه بیدارباش پیاده‌سازی نشده است.", color = Color.LightGray, fontSize = 12.sp) }
                    item { Text("برای حفظ امنیت، کلید API را داخل اپ عمومی منتشر نکن. بهتر است فقط روی سرور نگه‌داری شود.", color = Color.LightGray, fontSize = 12.sp) }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (messages.isEmpty()) item {
                            Column(Modifier.fillMaxWidth().padding(top = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("P", fontSize = 64.sp, color = Mint)
                                Text("سلام. من POVIA هستم.", color = Color.White, fontSize = 20.sp)
                                Text("برای شروع، پیام بده یا دکمه میکروفون رو بزن.", color = Color.LightGray)
                            }
                        }
                        items(messages) { m ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.role == "user") Arrangement.End else Arrangement.Start) {
                                Surface(color = if (m.role == "user") Color(0xFF245541) else Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                    Text(m.text, Modifier.padding(12.dp), color = Color.White)
                                }
                            }
                        }
                        if (busy) item { Text("POVIA در حال فکر کردنه…", color = Mint) }
                    }
                    Row(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            listening = true
                            onListen { result ->
                                listening = false
                                if (result.isNotBlank()) send(result)
                            }
                        }, enabled = !busy) { Icon(Icons.Default.Mic, "Voice input", tint = if (listening) Mint else Color.White) }
                        OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("پیام به POVIA…") }, maxLines = 4)
                        IconButton(onClick = { send(input) }, enabled = !busy && input.isNotBlank()) { Icon(Icons.Default.Send, "Send", tint = Mint) }
                    }
                }
            }
        }
    }
}
