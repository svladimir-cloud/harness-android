@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package ru.harness.dela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONObject
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Какой редактор открыт в карточке (для скриншотов — сразу открытый).
enum class CardEditor { None, Sphere, Due, Text }

// Чат записи: сообщения владельца справа, карточки слева, поле ввода снизу.
// Без сети и Prefs — данные и действия снаружи (скриншоты). maxListHeight —
// окно быстрой записи: список не выше этого, остальное — поле ввода.
@Composable
fun ChatContent(
    entries: List<ChatEntry>,
    ctl: CaptureController,
    recent: List<String>,
    labels: List<String>,
    onSend: () -> Unit,
    onAction: (ChatEntry, ChatActions.Action) -> Unit,
    modifier: Modifier = Modifier,
    onMic: (() -> Unit)? = null,
    autoFocus: Boolean = false,
    maxListHeight: Dp? = null,
    openEditor: Pair<String, CardEditor>? = null,
    readOnly: Boolean = false,
    openContext: String? = null
) {
    val listState = rememberLazyListState()
    // «к»: что видела модель. На экране блокировки — нет (там список дел).
    var ctxOf by remember { mutableStateOf(openContext?.let { id -> entries.firstOrNull { it.id == id } }) }
    val onContext: ((ChatEntry) -> Unit)? = if (readOnly) null else { e -> ctxOf = e }
    // Окно открыто, а телефон заблокировали — закрыть: в запросе видны другие дела.
    LaunchedEffect(readOnly) { if (readOnly) ctxOf = null }
    ctxOf?.takeIf { !readOnly }?.let { e -> ContextDialog(e) { ctxOf = null } }
    // Новая запись или её ответ — прокрутить к концу.
    val last = entries.lastOrNull()
    LaunchedEffect(entries.size, last?.state) { if (entries.isNotEmpty()) listState.animateScrollToItem(entries.size - 1) }
    Column(modifier) {
        val listModifier = if (maxListHeight != null) Modifier.fillMaxWidth().heightIn(max = maxListHeight) else Modifier.fillMaxWidth().weight(1f)
        if (entries.isEmpty() && maxListHeight == null) {
            Box(listModifier.padding(32.dp), contentAlignment = Alignment.Center) {
                EmptyState(MicIcon, "Напишите или скажите", "Что сделать или что пришло в голову — разберу сам. Не так понял — поправьте в карточке.")
            }
        } else if (entries.isNotEmpty()) {
            LazyColumn(listModifier, state = listState, contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(entries, key = { it.id }) { e ->
                    ChatItem(e, recent, labels, onAction, openEditor?.takeIf { it.first == e.id }?.second ?: CardEditor.None, readOnly, onContext)
                }
            }
        }
        ChatInput(ctl, onSend, onMic, autoFocus)
    }
}

@Composable
private fun ChatItem(e: ChatEntry, recent: List<String>, labels: List<String>, onAction: (ChatEntry, ChatActions.Action) -> Unit, editor: CardEditor, readOnly: Boolean, onContext: ((ChatEntry) -> Unit)?) {
    val k: @Composable () -> Unit = { if (e.ctx != null && onContext != null) ContextButton { onContext(e) } }
    Column(Modifier.fillMaxWidth()) {
        UserBubble(e)
        Spacer(Modifier.size(10.dp))
        when (e.state) {
            "sending" -> Note(null) { LoadingIndicator(Modifier.size(28.dp)); Spacer(Modifier.width(8.dp)); Text("Разбираю…", style = MaterialTheme.typography.bodyMedium) }
            "pending" -> Note(null) { Text("Сохранено на телефоне — отправлю, когда появится сеть", style = MaterialTheme.typography.bodyMedium) }
            "lost" -> Note(null) { Text("Ответ не пришёл — проверьте на «Сейчас»", style = MaterialTheme.typography.bodyMedium) }
            "failed" -> Note(MaterialTheme.colorScheme.errorContainer) { Text("Сервер не принял запись — напишите её ещё раз", style = MaterialTheme.typography.bodyMedium) }
            "question" -> Note(MaterialTheme.colorScheme.tertiaryContainer) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text("Уточните", style = MaterialTheme.typography.labelLarge)
                    Text(e.note ?: "", style = MaterialTheme.typography.titleMedium)
                }
                k()
            }
            else -> if (e.editable) ItemCard(e, recent, labels, onAction, editor, readOnly, onContext)
            else Note(null) { Text(e.note ?: "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false)); k() }
        }
    }
}

private fun clock(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }

@Composable
private fun UserBubble(e: ChatEntry) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(color = c.primaryContainer, shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp), modifier = Modifier.widthIn(max = 300.dp)) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(e.text, style = MaterialTheme.typography.bodyLarge, color = c.onPrimaryContainer)
                Text(clock(e.at), style = MaterialTheme.typography.labelSmall, color = c.onPrimaryContainer.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

@Composable
private fun Note(color: Color?, content: @Composable RowScope.() -> Unit) {
    Surface(color = color ?: MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp), modifier = Modifier.widthIn(max = 320.dp)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

fun dueOptions(today: LocalDate = LocalDate.now()): List<Pair<String, String?>> = listOf(
    "Сегодня" to today.toString(),
    "Завтра" to today.plusDays(1).toString(),
    "Через неделю" to today.plusDays(7).toString(),
    "Без срока" to null
)

// Карточка дела или идеи: что записалось и правка одним касанием.
@Composable
// readOnly — экран блокировки: карточку видно, править — после разблокировки.
fun ItemCard(e: ChatEntry, recent: List<String>, labels: List<String>, onAction: (ChatEntry, ChatActions.Action) -> Unit, initialEditor: CardEditor = CardEditor.None, readOnly: Boolean = false, onContext: ((ChatEntry) -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    var editor by remember(e.id) { mutableStateOf(initialEditor) }
    val isTask = e.kind == "task"
    val sphere = e.label ?: e.sphere ?: ""
    Surface(
        // Воздушнее: светлая карточка, цвет сферы — только точкой.
        color = cardColor(),
        shape = RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp),
        modifier = Modifier.fillMaxWidth().alpha(if (e.cancelled) 0.6f else 1f)
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (isTask) Icons.Filled.Check else LightbulbIcon, null, Modifier.size(18.dp), tint = c.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (e.cancelled) "Отменено" else if (isTask) "Дело" else "Идея",
                    style = MaterialTheme.typography.labelLarge, color = c.primary
                )
                if (e.ctx != null && onContext != null) ContextButton { onContext(e) }
                Spacer(Modifier.weight(1f))
                if (readOnly) {}
                else if (e.cancelled) TextButton(onClick = { onAction(e, ChatActions.Action.Restore) }) { Text("Вернуть") }
                else TextButton(onClick = { onAction(e, ChatActions.Action.Cancel) }) {
                    Icon(Icons.Filled.Close, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Отменить")
                }
            }
            if (editor == CardEditor.Text) TextEditor(e.title ?: "", onCancel = { editor = CardEditor.None }) { t ->
                editor = CardEditor.None
                if (t != e.title) onAction(e, ChatActions.Action.Text(t))
            } else Row(
                // Нажатие на текст — правка: отдельная кнопка «Текст» не нужна.
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !e.cancelled && !readOnly, onClickLabel = "Изменить текст") { editor = CardEditor.Text }
                    .padding(top = 4.dp, bottom = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    e.title ?: e.text,
                    style = MaterialTheme.typography.titleLarge,
                    textDecoration = if (e.cancelled) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f)
                )
                if (!e.cancelled && !readOnly) Icon(Icons.Filled.Edit, null, Modifier.padding(start = 8.dp, top = 4.dp).size(18.dp), tint = c.onSurfaceVariant.copy(alpha = 0.6f))
            }
            if (e.fallback && !e.cancelled) Text(
                "Не разобрано автоматически — проверьте сферу и срок",
                style = MaterialTheme.typography.bodySmall, color = c.tertiary, modifier = Modifier.padding(bottom = 8.dp)
            )
            if (!e.cancelled && !readOnly) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InputChip(
                        selected = editor == CardEditor.Sphere, onClick = { editor = if (editor == CardEditor.Sphere) CardEditor.None else CardEditor.Sphere },
                        label = { Text(sphere) }, leadingIcon = { SphereDot(e.sphere ?: sphere, e.sub) },
                        trailingIcon = { Icon(if (editor == CardEditor.Sphere) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp)) },
                        modifier = Modifier.height(40.dp)
                    )
                    if (isTask) InputChip(
                        selected = editor == CardEditor.Due, onClick = { editor = if (editor == CardEditor.Due) CardEditor.None else CardEditor.Due },
                        label = { Text(listOfNotNull(e.due?.let { ruDate(it) } ?: "без срока", e.time).joinToString(" · ")) },
                        leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp)) },
                        modifier = Modifier.height(40.dp)
                    )
                    AssistChip(
                        onClick = { editor = CardEditor.None; onAction(e, ChatActions.Action.ToggleKind) },
                        label = { Text(if (isTask) "В идеи" else "В дела") },
                        leadingIcon = { Icon(if (isTask) LightbulbIcon else Icons.Filled.Check, null, Modifier.size(AssistChipDefaults.IconSize)) },
                        modifier = Modifier.height(40.dp)
                    )
                }
                when (editor) {
                    CardEditor.Sphere -> Box(Modifier.padding(top = 8.dp)) {
                        SpherePicker(sphere, recent, labels, allowAuto = false) { l ->
                            editor = CardEditor.None
                            if (l != null && l != sphere) onAction(e, ChatActions.Action.Sphere(l))
                        }
                    }
                    CardEditor.Due -> FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, due) in dueOptions()) FilterChip(
                            selected = due == e.due, onClick = { editor = CardEditor.None; if (due != e.due) onAction(e, ChatActions.Action.Due(due)) },
                            label = { Text(label) }, modifier = Modifier.height(40.dp)
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun TextEditor(initial: String, onCancel: () -> Unit, onSave: (String) -> Unit) {
    var t by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.padding(vertical = 8.dp)) {
        OutlinedTextField(
            t, { t = it }, Modifier.fillMaxWidth().focusRequester(focus), textStyle = MaterialTheme.typography.titleMedium,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (t.isNotBlank()) onSave(t.trim()) })
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Отмена") }
            TextButton(onClick = { onSave(t.trim()) }, enabled = t.isNotBlank()) { Text("Сохранить") }
        }
    }
}

// Поле ввода: текст, микрофон, отправить. Над ним — вопрос сервера, «как идея»
// (кнопка виджета), «слушаю» и ошибка.
@Composable
fun ChatInput(ctl: CaptureController, onSend: () -> Unit, onMic: (() -> Unit)?, autoFocus: Boolean) {
    val c = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val focusManager = LocalFocusManager.current
    // Голос и клавиатура не вместе: запись голосом прячет клавиатуру, а нажатие на поле
    // (клавиатура открылась) останавливает запись.
    LaunchedEffect(ctl.listening) { if (ctl.listening) { keyboard?.hide(); focusManager.clearFocus() } }
    LaunchedEffect(ctl.focusTick) {
        if (ctl.focusTick > 0) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val status = when {
            ctl.listening -> "Слушаю… говорите"
            ctl.question != null -> "Ответ уточнит запись"
            ctl.idea -> "Запишу как идею"
            else -> null
        }
        if (status != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
            Text(status, style = MaterialTheme.typography.titleSmall, color = c.primary, modifier = Modifier.weight(1f))
            if (ctl.idea && !ctl.listening && ctl.question == null) TextButton(onClick = { ctl.idea = false }) { Text("Пусть решит сам") }
        }
        ctl.error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) }
        Row(verticalAlignment = Alignment.Bottom) {
            TextField(
                value = ctl.text, onValueChange = { ctl.text = it },
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { if (it.isFocused && ctl.listening) ctl.stopVoiceForTyping?.invoke() },
                placeholder = { Text(if (ctl.question != null) "Ответ" else "Записать дело или идею…", style = MaterialTheme.typography.bodyLarge) },
                textStyle = MaterialTheme.typography.bodyLarge, maxLines = 5,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = c.surfaceContainerHighest, unfocusedContainerColor = c.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            Spacer(Modifier.width(8.dp))
            if (ctl.busy) LoadingIndicator(Modifier.size(56.dp))
            else if (ctl.text.isBlank() && onMic != null || ctl.listening) {
                // Пустое поле — микрофон, есть текст — отправить (как в мессенджерах).
                if (ctl.listening) FilledIconButton(onClick = { onMic?.invoke() }, modifier = Modifier.size(56.dp)) { Icon(MicIcon, "Остановить") }
                else FilledTonalIconButton(onClick = { onMic?.invoke() }, modifier = Modifier.size(56.dp)) { Icon(MicIcon, "Сказать голосом") }
            } else FilledIconButton(onClick = onSend, enabled = ctl.text.isNotBlank(), modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, "Записать")
            }
        }
    }
}

// «к» в кружке: что ушло модели и что она ответила.
@Composable
private fun ContextButton(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Что видела модель", onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(24.dp).border(1.dp, c.outline, CircleShape), contentAlignment = Alignment.Center) {
            Text("к", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun ContextDialog(e: ChatEntry, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Закрыть") } },
        title = { Text("Что видела модель") },
        text = { ContextBody(e.ctx) }
    )
}

// Содержимое окна «к» — отдельно, чтобы снять на скриншот (диалог — своё окно).
@Composable
fun ContextBody(ctx: String?) {
    val o = remember(ctx) { runCatching { JSONObject(ctx ?: "{}") }.getOrDefault(JSONObject()) }
    val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    // Все круги разговора с моделью; старые записи — один круг без расхода.
    val rounds = remember(o) { contextRounds(o) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        val head = listOfNotNull(
            o.optStringOrNull("model")?.let { "Модель: $it" },
            if (rounds.size > 1) "кругов: ${rounds.size}" else null,
            costLabel(o.optLongOrNull("tokens"), o.optDoubleOrNull("rub"))
        ).joinToString(" · ")
        if (head.isNotEmpty()) Text(head, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Инструкция модели — одна на все круги, свёрнута; доля — оценка сервера по знакам.
        o.optStringOrNull("system")?.let { sys ->
            var open by remember { mutableStateOf(false) }
            val st = o.optLongOrNull("systemTokens")
            val share = st?.let { s -> rounds.firstOrNull()?.tokens?.takeIf { it > 0 }?.let { (100 * s / it).toInt() } }
            val label = listOfNotNull("Инструкция модели — уходит в каждом круге", costLabel(st, o.optDoubleOrNull("systemRub"))?.let { "≈$it" }, share?.let { "≈$it% круга" }).joinToString(" · ")
            Text((if (open) "▾ " else "▸ ") + label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp).clickable { open = !open })
            if (open) Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text(sys, style = mono, modifier = Modifier.padding(10.dp))
            }
        }
        rounds.forEachIndexed { i, r ->
            if (rounds.size > 1) Text(listOfNotNull("Круг ${i + 1}", costLabel(r.tokens, r.rub)).joinToString(" · "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            Text("Запрос (дела и сообщение)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp)) {
                Text(r.prompt, style = mono, modifier = Modifier.padding(10.dp))
            }
            Text("Ответ модели", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp)) {
                Text(r.reply.ifBlank { "—" }, style = mono, modifier = Modifier.padding(10.dp))
            }
        }
    }
}

data class ContextRound(val prompt: String, val reply: String, val tokens: Long?, val rub: Double?)

fun contextRounds(o: JSONObject): List<ContextRound> {
    val arr = o.optJSONArray("rounds")
    if (arr == null || arr.length() == 0) return listOf(ContextRound(o.optString("prompt"), o.optString("reply"), null, null))
    return (0 until arr.length()).map { i -> arr.getJSONObject(i).let { r -> ContextRound(r.optString("prompt"), r.optString("reply"), r.optLongOrNull("tokens"), r.optDoubleOrNull("rub")) } }
}

private fun JSONObject.optLongOrNull(k: String): Long? = if (has(k) && !isNull(k)) optLong(k) else null
private fun JSONObject.optDoubleOrNull(k: String): Double? = if (has(k) && !isNull(k)) optDouble(k) else null

// «5 300 ток. · 0,69 коп.»: копейки — копейками, иначе рубли.
fun costLabel(tokens: Long?, rub: Double?): String? {
    if (tokens == null) return null
    val t = String.format(java.util.Locale.ROOT, "%,d", tokens).replace(',', ' ')
    val m = when {
        rub == null -> null
        rub < 1 -> String.format(java.util.Locale.ROOT, "%.2f", rub * 100).replace('.', ',') + " коп."
        else -> String.format(java.util.Locale.ROOT, "%.2f", rub).replace('.', ',') + " ₽"
    }
    return listOfNotNull("$t ток.", m).joinToString(" · ")
}
