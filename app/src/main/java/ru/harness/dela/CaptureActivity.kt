package ru.harness.dela

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

// Быстрый ввод поверх всего (виджет, ярлык, «Поделиться», голосовой помощник): лист
// снизу, отправить — и окно закрывается. Разбирает сервер.
class CaptureActivity : ComponentActivity() {
    // Помощник вызывают и тогда, когда окно уже открыто (система шлёт onNewIntent
    // тому же окну) — каждый вызов начинает окно заново и снова слушает.
    private var generation by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SphereColors.load(this)
        // До setContent: окно, запущенное за экраном блокировки, иначе не рисуется
        // вовсе — и эффекты Compose (где флаг ставился раньше) не выполняются.
        if (isVoiceIntent(intent)) showOverLockScreen(this)
        setContent {
            DelaTheme {
                key(generation) { CaptureFromIntent(this, intent, generation > 0) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isVoiceIntent(intent)) showOverLockScreen(this)
        generation += 1
    }

    override fun onPause() {
        super.onPause()
        Usage.flush(this)
    }
}

// Помощник по умолчанию (долгое нажатие кнопки питания, жест) и ярлык «Голосом» —
// сразу слушать и отправить сказанное. Значение extra «true» в ярлыке система
// превращает в логическое, поэтому — оба вида.
@Suppress("DEPRECATION")
fun isVoiceIntent(intent: Intent?): Boolean =
    intent?.action == Intent.ACTION_ASSIST || intent?.extras?.get("voice").let { it == true || it == "true" }

// Голосом зовут и с заблокированного телефона (как Gemini): окно записи — поверх
// экрана блокировки, разблокировать не нужно. Списка дел в окне нет; чат при
// блокировке — только записи этого окна и без правки (CaptureScreen).
@Suppress("DEPRECATION")
fun showOverLockScreen(activity: ComponentActivity) {
    if (Build.VERSION.SDK_INT >= 27) {
        activity.setShowWhenLocked(true)
        activity.setTurnScreenOn(true)
    } else activity.window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
}

@Composable
private fun CaptureFromIntent(activity: ComponentActivity, intent: Intent?, renewed: Boolean) {
    val voice = isVoiceIntent(intent)
    val source = when {
        intent?.action == Intent.ACTION_ASSIST -> "assist"
        voice -> "voice"
        intent?.action == "ru.harness.dela.CAPTURE" -> "shortcut"
        intent?.action == Intent.ACTION_SEND -> "share"
        else -> "widget"
    }
    val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
    // Кнопка «Идея» на виджете открывает окно сразу в режиме идеи.
    val asIdea = intent?.getStringExtra("as") == "idea"
    LaunchedEffect(Unit) {
        if (voice) activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        Usage.log(activity, "capture.open", "source" to source, "renewed" to renewed)
    }
    val labels = remember { sphereLabels(Api(activity)) }
    val recent = remember { Prefs.recentSpheres(activity) }
    val ctl = remember { CaptureController(shared, idea = asIdea) }
    LaunchedEffect(Unit) { ChatLog.load(activity) }
    CaptureScreen(ctl, recent, labels, source, voice) { activity.finish() }
}

@Composable
fun CaptureScreen(ctl: CaptureController, recent: List<String>, labels: List<String>, source: String, voice: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Окно не закрывается после записи: карточку можно сразу поправить. Закрыть —
    // смахнуть вниз или нажать на затемнение.
    val send: () -> Unit = { scope.launch { ctl.send(context, source) } }
    val actions = remember { ChatActions(context) }
    val onAction: (ChatEntry, ChatActions.Action) -> Unit = { e, a ->
        scope.launch { ctl.error = actions.apply(e, a) }
    }
    // Первое распознавание при голосовом запуске — сразу в отправку. Ничего не
    // услышано или остановлено — окно остаётся, открывается клавиатура: так зовут и
    // чтобы напечатать. Дальше микрофон только дописывает текст, отправка — кнопкой.
    var voiceStarted by rememberSaveable { mutableStateOf(false) }
    // После поворота экрана (voiceStarted уже true) — без автоотправки: микрофон дописывает.
    var autoSend by remember { mutableStateOf(voice && !voiceStarted) }
    val listen = rememberVoiceInput(ctl, source) { spoken ->
        val auto = autoSend
        autoSend = false
        when {
            auto && spoken != null -> send()
            auto -> ctl.focusTick += 1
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
        // Смахнуть лист вниз — закрыть (как у листов в приложении).
        val closeAt = with(LocalDensity.current) { 120.dp.toPx() }
        var drag by remember { mutableFloatStateOf(0f) }
        BottomSheetSurface(
            Modifier.imePadding()
                .offset { IntOffset(0, drag.roundToInt()) }
                .draggable(
                    rememberDraggableState { d -> drag = (drag + d).coerceAtLeast(0f) },
                    Orientation.Vertical,
                    onDragStopped = { v ->
                        if (drag > closeAt || v > 2000f) onClose()
                        else animate(drag, 0f) { x, _ -> drag = x }
                    }
                )
        ) {
            // На экране блокировки — только записи из этого окна и без правки: чужие
            // руки не должны читать и менять остальное за день.
            val locked = isLocked(context)
            val entries = if (locked) ChatLog.entries.filter { it.id in ctl.sent } else ChatLog.entries
            ChatContent(entries, ctl, recent, labels, onSend = send, onAction = onAction, onMic = listen, autoFocus = !voice, maxListHeight = 380.dp, readOnly = locked)
        }
    }
}
