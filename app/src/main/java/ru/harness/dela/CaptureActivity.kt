package ru.harness.dela

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.harness.dela.widget.RefreshWorker

// Быстрый ввод: одна строка, отправить — и окно закрывается. Разбирает сервер.
class CaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = when (intent?.action) {
            "ru.harness.dela.CAPTURE" -> "shortcut"
            Intent.ACTION_SEND -> "share"
            else -> "widget"
        }
        val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        // Кнопка «💡 Идея» на виджете открывает окно сразу в режиме идеи.
        val asIdea = intent?.getStringExtra("as") == "idea"
        Usage.log(this, "capture.open", "source" to source)
        setContent {
            MaterialTheme(colorScheme = delaColors()) {
                CaptureCard(
                    initial = shared, source = source, onClose = { finish() },
                    initialChoice = CaptureChoice(idea = asIdea),
                    labels = sphereLabels(Api(this))
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        Usage.flush(this)
    }
}

@Composable
fun CaptureCard(
    initial: String,
    source: String,
    onClose: () -> Unit,
    initialQuestion: String? = null,
    initialChoice: CaptureChoice = CaptureChoice(),
    labels: List<String> = emptyList()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initial) }
    var busy by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf(initialQuestion) }
    var clarify by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var choice by remember { mutableStateOf(initialChoice) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun send() {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        busy = true
        error = null
        val started = System.currentTimeMillis()
        val key = Outbox.newKey()
        val writtenAt = java.time.Instant.now().toString()
        scope.launch {
            try {
                val r = Api(context).capture(t, clarify, sphere = choice.sphere, key = key, writtenAt = writtenAt, asKind = choice.asKind)
                Usage.log(context, "capture.sent", "source" to source, "idea" to choice.idea, "sphere_set" to (choice.sphere != null), "kind" to r.kind, "ms" to (System.currentTimeMillis() - started), "fallback" to r.fallback, "clarified" to (clarify != null))
                if (r.kind == "unclear") {
                    question = r.question
                    clarify = r.clarify
                    text = ""
                } else {
                    result = r.summary
                    RefreshWorker.refreshNow(context)
                    delay(1400)
                    onClose()
                }
            } catch (e: Exception) {
                if (Outbox.isOffline(e)) {
                    // Без сети — запись на телефоне, уйдёт сама. Окно можно закрывать.
                    Outbox.addCapture(context, clarify?.let { "$it\nУточнение: $t" } ?: t, key, writtenAt, choice)
                    Usage.log(context, "capture.queued", "source" to source)
                    result = "⏳ Сохранено на телефоне — отправлю, когда появится сеть"
                    RefreshWorker.refreshWidget(context)
                    delay(1400)
                    onClose()
                } else {
                    Usage.log(context, "capture.error", "source" to source)
                    error = e.message ?: "Не удалось отправить"
                }
            } finally {
                busy = false
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (result != null) {
                Text(result!!, style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            question?.let { Text("❓ $it", style = MaterialTheme.typography.bodyLarge) }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(if (question != null) "Ответ" else if (choice.idea) "Идея…" else "Что сделать?") },
                minLines = 2,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() })
            )
            if (question == null) {
                CaptureOptions(choice, labels) { choice = it }
                CaptureHint(choice)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("Закрыть") }
                if (busy) CircularProgressIndicator(modifier = Modifier.padding(horizontal = 12.dp))
                else Button(onClick = { send() }, enabled = text.isNotBlank()) { Text("Записать") }
            }
        }
    }
}
