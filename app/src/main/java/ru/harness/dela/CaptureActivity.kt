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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Быстрый ввод поверх всего (виджет, ярлык, «Поделиться»): лист снизу, отправить —
// и окно закрывается. Разбирает сервер.
class CaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val source = when (intent?.action) {
            "ru.harness.dela.CAPTURE" -> "shortcut"
            Intent.ACTION_SEND -> "share"
            else -> "widget"
        }
        val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        // Кнопка «Идея» на виджете открывает окно сразу в режиме идеи.
        val asIdea = intent?.getStringExtra("as") == "idea"
        Usage.log(this, "capture.open", "source" to source)
        val labels = sphereLabels(Api(this))
        val recent = Prefs.recentSpheres(this)
        setContent {
            DelaTheme {
                val ctl = remember { CaptureController(shared, CaptureChoice(idea = asIdea)) }
                CaptureScreen(ctl, recent, labels, source) { finish() }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        Usage.flush(this)
    }
}

@Composable
fun CaptureScreen(ctl: CaptureController, recent: List<String>, labels: List<String>, source: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
    ) {
        BottomSheetSurface(Modifier.imePadding()) {
            CaptureSheetContent(ctl, recent, labels, onSend = {
                scope.launch {
                    val msg = ctl.send(context, source) ?: return@launch
                    ctl.result = msg
                    delay(1400)
                    onClose()
                }
            })
        }
    }
}
