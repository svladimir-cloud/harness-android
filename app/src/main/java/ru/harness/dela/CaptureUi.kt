@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package ru.harness.dela

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.harness.dela.widget.RefreshWorker

// Настройки записи, которые владелец может задать сам (иначе решает сервер):
// идея или дело, сфера — одним касанием.
data class CaptureChoice(val idea: Boolean = false, val sphere: String? = null) {
    val asKind: String? get() = if (idea) "idea" else "task"
}

fun captureHint(choice: CaptureChoice): String =
    "Запишу как: ${if (choice.idea) "идея" else "дело"} · ${choice.sphere ?: "сферу определю сам"}"

// Состояние и отправка записи — общие для окна поверх всего (виджет, ярлык,
// «Поделиться») и листа в приложении.
class CaptureController(initial: String = "", choice: CaptureChoice = CaptureChoice(), question: String? = null) {
    var text by mutableStateOf(initial)
    var choice by mutableStateOf(choice)
    var busy by mutableStateOf(false)
    var question by mutableStateOf(question)
    var clarify by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var result by mutableStateOf<String?>(null)

    private fun reset() {
        text = ""; question = null; clarify = null; choice = CaptureChoice()
    }

    // Итог для показа (записано или сохранено на телефоне); null — окно остаётся
    // открытым: сервер задал вопрос или не принял запись.
    suspend fun send(context: Context, source: String): String? {
        val t = text.trim()
        if (t.isEmpty() || busy) return null
        busy = true
        error = null
        val started = System.currentTimeMillis()
        // Ключ и время записи — до первой попытки: без сети запись уйдёт позже с ними же.
        val key = Outbox.newKey()
        val writtenAt = java.time.Instant.now().toString()
        val sent = choice
        try {
            val r = Api(context).capture(t, clarify, sphere = sent.sphere, key = key, writtenAt = writtenAt, asKind = sent.asKind)
            Usage.log(context, "capture.sent", "source" to source, "idea" to sent.idea, "sphere_set" to (sent.sphere != null), "kind" to r.kind, "ms" to (System.currentTimeMillis() - started), "fallback" to r.fallback, "clarified" to (clarify != null))
            if (r.kind == "unclear") {
                question = r.question
                clarify = r.clarify
                text = ""
                return null
            }
            sent.sphere?.let { Prefs.rememberSphere(context, it) }
            reset()
            RefreshWorker.refreshNow(context)
            return r.summary + if (r.fallback) " (не разобрано — поправьте сферу)" else ""
        } catch (e: Exception) {
            if (Outbox.isOffline(e)) {
                // Без сети — запись на телефоне, уйдёт сама.
                Outbox.addCapture(context, clarify?.let { "$it\nУточнение: $t" } ?: t, key, writtenAt, sent)
                Usage.log(context, "capture.queued", "source" to source)
                sent.sphere?.let { Prefs.rememberSphere(context, it) }
                reset()
                RefreshWorker.refreshWidget(context)
                return "Сохранено на телефоне — отправлю, когда появится сеть"
            }
            Usage.log(context, "capture.error", "source" to source)
            error = e.message ?: "Не удалось отправить"
            return null
        } finally {
            busy = false
        }
    }
}

// Голосовой ввод: распознаёт системный сервис речи (на телефоне с Google — Google,
// русский можно скачать для работы без сети). Без разрешения на микрофон: окно
// распознавания — чужое. Сказанное дописывается в поле; onText — после этого
// (окно-помощник тут же отправляет). Отмена — onText(null).
fun voiceIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Что записать?")

fun appendSpoken(current: String, spoken: String): String =
    if (current.isBlank()) spoken.trim().replaceFirstChar { it.uppercase() } else "${current.trimEnd()} ${spoken.trim()}"

@Composable
fun rememberVoiceInput(ctl: CaptureController, source: String, onText: (String?) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val spoken = if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() } else null
        Usage.log(context, "capture.voice", "source" to source, "ok" to (spoken != null))
        if (spoken != null) ctl.text = appendSpoken(ctl.text, spoken)
        onText(spoken)
    }
    return {
        try {
            ctl.error = null
            launcher.launch(voiceIntent())
        } catch (e: ActivityNotFoundException) {
            Usage.log(context, "capture.voice", "source" to source, "ok" to false, "status" to "unavailable")
            ctl.error = "Распознавание речи на телефоне недоступно — наберите текст"
            onText(null)
        }
    }
}

@Composable
fun KindToggle(idea: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ToggleButton(
            checked = !idea, onCheckedChange = { onChange(false) }, shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Дело") }
        ToggleButton(
            checked = idea, onCheckedChange = { onChange(true) }, shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) { Icon(LightbulbIcon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Идея") }
    }
}

// Окно записи: Дело/Идея, крупный текст, сферы плитками 2×2 (три последние и
// «Ещё сферы»), большая кнопка отправки.
@Composable
fun CaptureSheetContent(
    ctl: CaptureController, recent: List<String>, all: List<String>,
    onSend: () -> Unit, initialMore: Boolean = false, autoFocus: Boolean = true,
    onMic: (() -> Unit)? = null
) {
    val c = MaterialTheme.colorScheme
    var more by remember { mutableStateOf(initialMore) }
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    ctl.result?.let { r ->
        Row(Modifier.padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = c.primaryContainer, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.padding(12.dp), tint = c.onPrimaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Text(r, style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    Column {
        val question = ctl.question
        if (question == null) KindToggle(ctl.choice.idea, { ctl.choice = ctl.choice.copy(idea = it) }, Modifier.fillMaxWidth())
        else Surface(color = c.tertiaryContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Уточните", style = MaterialTheme.typography.labelLarge, color = c.onTertiaryContainer)
                Text(question, style = MaterialTheme.typography.titleMedium, color = c.onTertiaryContainer)
            }
        }
        TextField(
            value = ctl.text, onValueChange = { ctl.text = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).focusRequester(focus),
            placeholder = { Text(if (question != null) "Ответ" else if (ctl.choice.idea) "Идея…" else "Что сделать?", style = MaterialTheme.typography.headlineSmall) },
            textStyle = MaterialTheme.typography.headlineSmall, minLines = 2, maxLines = 5,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() })
        )
        if (question == null) {
            Text("Сфера", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            val shown = shownSpheres(ctl.choice.sphere, recent, all)
            val others = all.filter { it !in shown }
            val tiles: List<String?> = shown + if (others.isNotEmpty()) listOf(null) else emptyList()
            tiles.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (l in pair) {
                        val sel = l != null && ctl.choice.sphere == l
                        Surface(
                            onClick = { if (l == null) more = !more else ctl.choice = ctl.choice.copy(sphere = if (sel) null else l) },
                            shape = RoundedCornerShape(if (sel) 28.dp else 16.dp),
                            color = if (sel) c.secondaryContainer else if (l == null) c.surfaceContainerHighest else sphereTint(l, null, 0.14f),
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (l != null) { SphereDot(l, size = 12.dp); Spacer(Modifier.width(10.dp)) }
                                Text(l ?: "Ещё сферы", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (sel) Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                                if (l == null) Icon(if (more) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (more) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (l in others) FilterChip(selected = false, onClick = { more = false; ctl.choice = ctl.choice.copy(sphere = l) }, label = { Text(l) }, leadingIcon = { SphereDot(l) })
            }
        }
        ctl.error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (question != null) "Ответ уточнит запись" else captureHint(ctl.choice),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)
            )
            if (ctl.busy) LoadingIndicator(Modifier.size(64.dp))
            else {
                if (onMic != null) {
                    FilledTonalIconButton(
                        onClick = onMic, shape = RoundedCornerShape(24.dp), modifier = Modifier.size(64.dp)
                    ) { Icon(MicIcon, "Сказать голосом") }
                    Spacer(Modifier.width(8.dp))
                }
                FilledIconButton(
                onClick = onSend, enabled = ctl.text.isNotBlank(),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.size(width = 80.dp, height = 64.dp)
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Записать") }
            }
        }
    }
}
