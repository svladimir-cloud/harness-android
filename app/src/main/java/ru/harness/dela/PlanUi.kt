package ru.harness.dela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// План дня и «Одно дело» (как в вебе, решение владельца 2027-01-02). Без сети и Prefs — данные и
// действия снаружи (скриншоты).

// Круг «сделано» с галочкой; зона нажатия — box.
@Composable
fun CheckCircle(color: Color, done: Boolean, label: String, box: Dp = 48.dp, size: Dp = 22.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(box).clip(CircleShape).clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = if (done) "Вернуть: $label" else "Сделано: $label" },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(size).then(if (done) Modifier.background(color, CircleShape) else Modifier.border(2.dp, color, CircleShape)), contentAlignment = Alignment.Center) {
            if (done) Icon(Icons.Filled.Check, null, Modifier.size(size * 0.7f), tint = MaterialTheme.colorScheme.surface)
        }
    }
}

@Composable
private fun plainField() = TextFieldDefaults.colors(
    focusedContainerColor = cardColor(), unfocusedContainerColor = cardColor(),
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
)

// «Взять дело»: список открытых дел; нажатие — на день, время подберёт сервер. Лист остаётся
// открытым: за раз накидывают несколько. У дела с шагами можно взять отдельный шаг.
@Composable
fun PickContent(tasks: List<Task>, plan: DayPlan?, busy: Boolean, onPick: (Task, Step?) -> Unit, error: String? = null) {
    val c = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown = tasks.filter { t -> t.waitUntil == null && (q.isEmpty() || t.title.contains(q, true) || t.steps.any { it.title.contains(q, true) }) }
        .sortedWith(compareBy({ it.due ?: "9" }, { it.time ?: "99" }))
    val today = java.time.LocalDate.now().toString()
    val overdue = shown.filter { isOverdue(it) }
    val now = shown.filter { it.due == today }
    val rest = shown.filter { !isOverdue(it) && it.due != today }.groupBy { it.sphere }
    Column(Modifier.fillMaxWidth()) {
        Text("Взять дело", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        TextField(
            value = query, onValueChange = { query = it.replace("\n", " ") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Найти") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, shape = CircleShape, colors = plainField()
        )
        error?.let { StatusBanner(it) }
        if (shown.isEmpty()) Text("Ничего не нашлось", color = c.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        val groups = listOf("Просроченное" to overdue, "Сегодня" to now) + rest.toList()
        for ((name, list) in groups) {
            if (list.isEmpty()) continue
            SectionTitle(name, list.size, color = if (name == "Просроченное") c.error else c.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                list.forEachIndexed { i, t ->
                    Surface(shape = segmentShape(i, list.size), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
                        Column {
                            PickRow(t.title, listOfNotNull(t.label, t.due?.takeIf { it != today }?.let { ruDate(it) }, if (t.steps.isNotEmpty()) "${t.stepsDone} из ${t.steps.size}" else null).joinToString(" · "),
                                t, plan?.find(t.id), false, busy) { onPick(t, null) }
                            t.steps.filterNot { it.done }.forEach { s -> PickRow(s.title, null, t, plan?.find(t.id, s.id), true, busy) { onPick(t, s) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickRow(title: String, meta: String?, t: Task, item: PlanItem?, step: Boolean, busy: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(enabled = item == null && !busy, onClick = onClick).heightIn(min = if (step) 44.dp else 56.dp).padding(start = if (step) 40.dp else 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!step) { SphereDot(t.sphere, t.sub, 12.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = if (step) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = if (item == null) c.onSurface else c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!meta.isNullOrEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = if (isOverdue(t)) c.error else c.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        if (item != null) Text(item.time ?: "✓", style = MaterialTheme.typography.labelLarge, color = c.primary)
        else Icon(Icons.Filled.Add, "Взять на день", tint = c.primary)
    }
}

// Пункт дня: время, длительность, убрать, открыть дело.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlanItemSheet(i: PlanItem, busy: Boolean, onTime: (String?) -> Unit, onLen: (Int) -> Unit, onRemove: () -> Unit, onDone: () -> Unit, onOpen: (() -> Unit)?, error: String? = null) {
    val c = MaterialTheme.colorScheme
    var picker by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SphereDot(i.task.sphere, i.task.sub, 12.dp); Spacer(Modifier.width(8.dp))
            Text(if (i.step != null) i.task.title else i.task.label, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        Text(i.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        Surface(shape = segmentShape(0, 2), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.clickable(enabled = !busy) { picker = true }.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Время", color = c.onSurfaceVariant, modifier = Modifier.width(120.dp))
                Text(i.time ?: "без времени", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (i.time != null) IconButton(onClick = { onTime(null) }, enabled = !busy) { Icon(Icons.Filled.Close, "Убрать из календаря", Modifier.size(18.dp)) }
                else TextButton(onClick = { onTime("auto") }, enabled = !busy) { Text("Подобрать") }
            }
        }
        Spacer(Modifier.height(2.dp))
        Surface(shape = segmentShape(1, 2), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Сколько", color = c.onSurfaceVariant, modifier = Modifier.width(120.dp))
                Text(durText(i.len), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { onLen(i.len - 15) }, enabled = !busy && i.len > 15) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(onClick = { onLen(i.len + 15) }, enabled = !busy && i.len < 720) { Text("+", style = MaterialTheme.typography.titleLarge) }
            }
        }
        error?.let { StatusBanner(it) }
        FlowRow(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (i.done) "Вернуть" else "Сделано") }
            if (onOpen != null) FilledTonalButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text("Открыть дело") }
            OutlinedButton(onClick = onRemove, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("Не сегодня") }
        }
    }
    if (picker) {
        val m = i.start ?: 720
        val state = rememberTimePickerState(initialHour = m / 60, initialMinute = m % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picker = false },
            confirmButton = { TextButton(onClick = { picker = false; onTime(planTime(state.hour * 60 + state.minute)) }) { Text("Поставить") } },
            dismissButton = { TextButton(onClick = { picker = false }) { Text("Отмена") } },
            text = { TimePicker(state) }
        )
    }
}

class FocusActions(
    val onDay: () -> Unit = {}, val onPick: () -> Unit = {},
    val onOk: (PlanItem) -> Unit = {}, val onItemDone: (PlanItem) -> Unit = {}, val onItem: (PlanItem) -> Unit = {},
    val onTimer: () -> Unit = {}, val onOther: () -> Unit = {}, val onBreakdown: (Task) -> Unit = {},
    val onSteps: (Task, List<Step>, String, String?) -> Boolean = { _, _, _, _ -> true },
    val onSkipEvent: (Event) -> Unit = {}, val onShowEvent: () -> Unit = {}, val onEvent: (Event) -> Unit = {}
)

// «Одно дело»: план дня по очереди — крупно один шаг. Идёт мероприятие — крупно оно.
@Composable
fun FocusContent(
    plan: DayPlan?, error: String?, now: Long, timerEnd: Long, order: List<String>, skippedEvent: String?,
    actions: FocusActions, onFeedback: (() -> Unit)?
) {
    val c = MaterialTheme.colorScheme
    val hm = remember { SimpleDateFormat("HH:mm", Locale("ru")) }
    fun left(e: Event) = "до ${hm.format(Date(e.end))}, ещё ${durText(((e.end - now + 59_999) / 60_000).toInt().coerceAtLeast(1))}"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 120.dp)) {
        ScreenHeader("Одно дело", fullDate(plan?.date ?: java.time.LocalDate.now().toString()), onFeedback) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = actions.onDay, modifier = Modifier.heightIn(min = 48.dp)) { Text("Весь день") }
                FilledTonalButton(onClick = actions.onPick, modifier = Modifier.heightIn(min = 48.dp)) { Text("+ Взять дело") }
            }
        }
        error?.let { StatusBanner(it) }
        if (plan == null) return@Column
        val ev = plan.eventNow(now)
        val busy = ev != null && eventKey(ev) != skippedEvent
        val queue = plan.queue(order)
        val done = plan.items.filter { it.done }
        val next = plan.eventNext(now)
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            if (ev != null && !busy) TextButton(onClick = actions.onShowEvent) { Text("Сейчас ${ev.title}, ${left(ev)}", textAlign = TextAlign.Center) }
            else if (next != null) Text("${next.title} через ${durText(((next.start - now) / 60_000).toInt().coerceAtLeast(1))}", color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Surface(shape = RoundedCornerShape(28.dp), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                val i = queue.firstOrNull()
                if (ev != null && busy) {
                    BigHead("Сейчас ${left(ev)}", ev.title) { SphereDot(ev.sphere ?: "", ev.sub, 12.dp) }
                    if (ev.location.isNotBlank()) Text(ev.location, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 16.dp))
                    BigActions {
                        FilledTonalButton(onClick = { actions.onEvent(ev) }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Подробнее") }
                        if (i != null) OutlinedButton(onClick = { actions.onSkipEvent(ev) }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Показать дело") }
                    }
                } else if (i == null) {
                    Text(if (done.isNotEmpty()) "На сегодня всё сделано ✓" else "На сегодня пока ничего не взято", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    val t = i.task
                    val step = i.step ?: t.step
                    val over = if (isOverdue(t)) " · ${ruDate(t.due!!)}" else ""
                    BigHead((if (step != null) t.title else t.label) + (if (i.step == null && t.steps.isNotEmpty()) " · ${t.stepsDone} из ${t.steps.size}" else "") + over, step?.title ?: t.title) { SphereDot(t.sphere, t.sub, 12.dp) }
                    BigActions {
                        Button(onClick = { actions.onOk(i) }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Готово") }
                        FilledTonalButton(onClick = actions.onTimer, modifier = Modifier.heightIn(min = 52.dp)) { Text(if (timerEnd > now) timerText(timerEnd, now) else "Начать на 15 минут") }
                        if (queue.size > 1) OutlinedButton(onClick = actions.onOther, modifier = Modifier.heightIn(min = 52.dp)) { Text("Другое дело") }
                        if (i.step == null && t.repeat == null && t.series == null) OutlinedButton(onClick = { actions.onBreakdown(t) }, modifier = Modifier.heightIn(min = 52.dp)) { Text("✨ Разбить на шаги") }
                    }
                    if (i.step == null && t.repeat == null && t.series == null) FocusSteps(t, actions.onSteps)
                }
            }
        }
        QueueBlock("Потом", if (busy) queue else queue.drop(1), actions)
        QueueBlock("Сделано", done, actions)
    }
}

@Composable
private fun BigHead(over: String, title: String, dot: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        dot(); Spacer(Modifier.width(10.dp))
        Text(over, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp, bottom = 18.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BigActions(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun FocusSteps(t: Task, onSteps: (Task, List<Step>, String, String?) -> Boolean) {
    val c = MaterialTheme.colorScheme
    var adding by remember(t.id) { mutableStateOf("") }
    val cur = t.steps.indexOfFirst { !it.done }
    Column(Modifier.padding(top = 14.dp)) {
        t.steps.forEachIndexed { i, s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (i == cur) sphereTint(t.sphere, t.sub, 0.14f) else Color.Transparent).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckCircle(SphereColors.of(t.sphere, t.sub), s.done, s.title, size = 18.dp) {
                    val list = t.steps.mapIndexed { j, x -> if (j == i) x.copy(status = if (x.done) "open" else "done") else x }
                    onSteps(t, list, "task.step_done", if (s.done) "Шаг снова не сделан" else "Шаг сделан")
                }
                Text(
                    s.title, fontWeight = if (i == cur) FontWeight.SemiBold else null, color = if (s.done) c.onSurfaceVariant else c.onSurface,
                    textDecoration = if (s.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f).padding(end = 12.dp, top = 6.dp, bottom = 6.dp)
                )
            }
        }
        TextField(
            value = adding, onValueChange = { adding = it.replace("\n", " ") }, singleLine = true, placeholder = { Text("+ шаг") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { val v = adding.trim(); if (v.isNotEmpty() && onSteps(t, t.steps + Step(0, v), "task.step_add", null)) adding = "" }),
            colors = plainField()
        )
    }
}

@Composable
private fun QueueBlock(name: String, list: List<PlanItem>, actions: FocusActions) {
    if (list.isEmpty()) return
    val c = MaterialTheme.colorScheme
    SectionTitle(name, list.size)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        list.forEachIndexed { n, i ->
            val step = i.step ?: if (i.done) null else i.task.step
            Surface(onClick = { actions.onItem(i) }, shape = segmentShape(n, list.size), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.heightIn(min = 60.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CheckCircle(SphereColors.of(i.task.sphere, i.task.sub), i.done, i.title) { actions.onItemDone(i) }
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(step?.title ?: i.task.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, color = if (i.done) c.onSurfaceVariant else c.onSurface, textDecoration = if (i.done) TextDecoration.LineThrough else null)
                        Text(if (step != null) i.task.title else i.task.label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    i.time?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = c.primary) }
                }
            }
        }
    }
}
