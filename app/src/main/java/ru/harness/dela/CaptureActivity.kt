package ru.harness.dela

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Быстрый ввод поверх всего (виджет, ярлык, «Поделиться», голосовой помощник): лист снизу, отправить —
// и окно закрывается. Разбирает сервер.
class CaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Помощник по умолчанию (долгое нажатие кнопки питания, жест) и ярлык
        // «Голосом» (extra в ярлыке — строка) — сразу слушать и отправить сказанное.
        val voice = intent?.action == Intent.ACTION_ASSIST || intent?.getStringExtra("voice") == "true"
        val source = when {
            intent?.action == Intent.ACTION_ASSIST -> "assist"
            voice -> "voice"
            intent?.action == "ru.harness.dela.CAPTURE" -> "shortcut"
            intent?.action == Intent.ACTION_SEND -> "share"
            else -> "widget"
        }
        if (voice) window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        // Кнопка «Идея» на виджете открывает окно сразу в режиме идеи.
        val asIdea = intent?.getStringExtra("as") == "idea"
        Usage.log(this, "capture.open", "source" to source)
        val labels = sphereLabels(Api(this))
        val recent = Prefs.recentSpheres(this)
        setContent {
            DelaTheme {
                val ctl = remember { CaptureController(shared, CaptureChoice(idea = asIdea)) }
                CaptureScreen(ctl, recent, labels, source, voice) { finish() }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        Usage.flush(this)
    }
}

@Composable
fun CaptureScreen(ctl: CaptureController, recent: List<String>, labels: List<String>, source: String, voice: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val send: () -> Unit = {
        scope.launch {
            val msg = ctl.send(context, source) ?: return@launch
            ctl.result = msg
            delay(1400)
            onClose()
        }
    }
    // Первое распознавание при голосовом запуске — сразу в отправку; отмена — окно
    // закрывается (позвали голосом — клавиатура не нужна). Дальше микрофон только
    // дописывает текст, отправка — кнопкой.
    var voiceStarted by rememberSaveable { mutableStateOf(false) }
    var autoSend by remember { mutableStateOf(voice) }
    val listen = rememberVoiceInput(ctl, source) { spoken ->
        val auto = autoSend
        autoSend = false
        when {
            auto && spoken != null -> send()
            auto && ctl.text.isBlank() && ctl.error == null -> onClose()
        }
    }
    if (voice) LaunchedEffect(Unit) {
        if (!voiceStarted) {
            voiceStarted = true
            listen()
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
    ) {
        BottomSheetSurface(Modifier.imePadding()) {
            CaptureSheetContent(ctl, recent, labels, onSend = send, autoFocus = !voice, onMic = listen)
        }
    }
}
