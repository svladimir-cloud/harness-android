@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ru.harness.dela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.ZoneOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow

// Экран «Сейчас» (как в вебе): сверху плитки «Сегодня» и «Просроченное», ниже — все дела
// плитками по сферам; нажатие на плитку раскрывает её дела. Данные и действия
// снаружи — экран можно снять на скриншот.

class NowActions(
    val onRefresh: () -> Unit = {},
    val onTile: (Boolean) -> Unit = {},
    val onDone: (Task) -> Unit = {},
    // дело, группа, куда («today», «tomorrow», «week», «none»), новая дата
    val onMove: (Task, String, String, String?) -> Unit = { _, _, _, _ -> },
    val onSphere: (Task, String) -> Unit = { _, _ -> },
    val onDelete: (Task) -> Unit = {},
    val onOpen: (Task, String) -> Unit = { _, _ -> },
    val onEvent: (Event) -> Unit = {},
    // «Сделано: N» под заголовком — список сделанного.
    val onShowDone: () -> Unit = {},
    // Новый порядок плиток «По сферам» после «Раньше» / «Позже».
    val onReorder: (List<String>) -> Unit = {}
)

// Порядок сфер постоянный, как в вебе: свой (долгое нажатие на плитку), затем список сфер
// сервера, затем остальные — не по числу дел, чтобы плитки не прыгали.
fun orderSpheres(own: List<String>, labels: List<String>, present: Collection<String>): List<String> =
    (own + labels + present).distinct().filter { it in present }

// Сфера на шаг раньше (by = -1) или позже (+1) среди видимых плиток.
fun moveSphere(full: List<String>, sphere: String, by: Int): List<String> {
    val i = full.indexOf(sphere)
    val j = i + by
    if (i < 0 || j !in full.indices) return full
    return full.toMutableList().also { it.removeAt(i); it.add(j, sphere) }
}

fun tomorrow(): String = LocalDate.now().plusDays(1).toString()

@Composable
fun NowContent(
    data: NowData?,
    loading: Boolean,
    error: String?,
    actions: NowActions,
    onFeedback: (() -> Unit)?,
    pending: List<String> = emptyList(),
    initialSphere: String? = null,
    peekId: Int? = null,
    peek: Dp = 120.dp,
    // Раскрытые списки сверху («today», «overdue») — хранит MainActivity, как веб в localStorage.
    openGroups: Set<String> = setOf("today"),
    onGroup: (String, Boolean) -> Unit = { _, _ -> },
    // Свой порядок сфер и список сфер сервера (labels) — снаружи, экран без Prefs.
    sphereOrder: List<String> = emptyList(),
    labels: List<String> = emptyList()
) {
    var menuFor by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(initialSphere) }
    var opened by remember { mutableStateOf(openGroups) }
    val c = MaterialTheme.colorScheme
    PullToRefreshBox(isRefreshing = loading, onRefresh = actions.onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item(key = "header") {
                ScreenHeader("Сейчас", data?.today?.let { fullDate(it) } ?: "", onFeedback) { if (data != null) DaySummary(data, actions.onEvent, actions.onShowDone) }
            }
            error?.let { item(key = "error") { StatusBanner(it) } }
            pendingItems(pending)
            if (data == null) {
                if (!loading && error == null) item { StatusBanner("Нет данных — потяните список вниз, чтобы обновить") }
                return@LazyColumn
            }
            if (data.groups.all { it.items.isEmpty() }) {
                item(key = "empty") {
                    EmptyState(
                        Icons.Filled.Check, "Открытых дел нет",
                        (if (data.doneToday > 0) "Сегодня сделано: ${data.doneToday}. " else "") + "Новое дело — кнопкой «Записать» внизу."
                    )
                }
                return@LazyColumn
            }

            // Сверху — две плитки-списка, как в вебе: «Сегодня» (раскрыта сама) и «Просроченное».
            // Каждая раскрывается отдельно; пустые не показываются.
            val (hidden, repeated) = repeatsOf(data.groups.flatMap { it.items })
            val all = data.groups.flatMap { g -> g.items.filter { it.id !in hidden }.map { g.key to it } }
            val todayStr = data.today
            val lists = listOf(
                Triple("today", "Сегодня", all.filter { it.second.due == todayStr }.sortedBy { it.second.time ?: "99" }),
                Triple("overdue", "Просроченное", all.filter { isOverdue(it.second) }.sortedWith(compareBy({ it.second.due }, { it.second.time ?: "99" }))),
                // Ждут (шаг «жду до» позже сегодня) — свёрнуто, чтобы не мешали до своего дня.
                Triple("waiting", "Жду", all.filter { it.second.waitUntil != null }.sortedBy { it.second.waitUntil })
            ).filter { it.third.isNotEmpty() }
            if (lists.isNotEmpty()) {
                lists.chunked(2).forEachIndexed { row, pair ->
                    item(key = "lists-$row") {
                        Row(Modifier.fillMaxWidth().padding(top = if (row == 0) 20.dp else 0.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for ((key, name, list) in pair) {
                                val on = key in opened
                                val first = list.first().second
                                SphereTile(name, list.size, first.step?.title ?: first.title, on, Modifier.weight(1f),
                                    accent = when (key) { "today" -> c.primary; "overdue" -> c.error; else -> c.outline }) {
                                    opened = if (on) opened - key else opened + key
                                    onGroup(key, !on)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                for ((key, name, list) in lists) if (key in opened) {
                    item(key = "h-$key") { SectionTitle(name, list.size) }
                    itemsIndexed(list, key = { _, p -> "$key-${p.second.id}" }) { i, (g, t) -> NowCard(actions, g, t, i, list.size, peekId, peek, same = repeated[t.id] ?: 0) }
                }
            }

            // По сферам — все открытые дела, срочные тоже: каждая сфера видна. Порядок постоянный.
            val grouped = all.groupBy { it.second.sphere }.mapValues { (_, l) -> l.sortedWith(compareBy({ it.second.due ?: "9" }, { it.second.time ?: "99" })) }
            val order = orderSpheres(sphereOrder, labels, grouped.keys)
            val bySphere = order.associateWith { grouped.getValue(it) }
            if (bySphere.isNotEmpty()) {
                item(key = "h-spheres") { SectionTitle("По сферам", all.size) }
                tilesInRows(bySphere.keys.toList()) { sphere ->
                    val list = bySphere.getValue(sphere)
                    Box(Modifier.weight(1f)) {
                        SphereTile(sphere, list.size, list.first().second.title, selected == sphere, Modifier.fillMaxWidth(), onLongClick = { menuFor = sphere }) {
                            selected = if (selected == sphere) null else sphere
                            actions.onTile(selected != null)
                        }
                        // Долгое нажатие — переставить плитку (в вебе — перетаскиванием заголовка).
                        DropdownMenu(expanded = menuFor == sphere, onDismissRequest = { menuFor = null }) {
                            val i = order.indexOf(sphere)
                            if (i > 0) DropdownMenuItem(text = { Text("← Раньше") }, onClick = { menuFor = null; actions.onReorder(moveSphere(order, sphere, -1)) })
                            if (i < order.size - 1) DropdownMenuItem(text = { Text("Позже →") }, onClick = { menuFor = null; actions.onReorder(moveSphere(order, sphere, 1)) })
                        }
                    }
                }
                selected?.let { s ->
                    val list = bySphere[s].orEmpty()
                    if (list.isNotEmpty()) {
                        item(key = "h-sel") { SectionTitle(s, list.size) }
                        itemsIndexed(list, key = { _, p -> "s-${p.second.id}" }) { i, (key, t) -> NowCard(actions, key, t, i, list.size, peekId, peek, showSphere = false, tint = true, same = repeated[t.id] ?: 0) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowCard(
    actions: NowActions, key: String, t: Task, i: Int, n: Int, peekId: Int?, peek: Dp,
    outer: Dp = 16.dp, showSphere: Boolean = true, tint: Boolean = false, same: Int = 0
) {
    TaskCard(
        t, key, segmentShape(i, n, outer = outer),
        onOpen = { actions.onOpen(t, key) }, onDone = { actions.onDone(t) },
        onLater = { actions.onMove(t, key, "tomorrow", tomorrow()) },
        container = if (tint) sphereTint(t.sphere, null, 0.10f) else cardColor(),
        showSphere = showSphere, peek = if (t.id == peekId) peek else 0.dp, same = same
    )
}

// Плитки по две в ряд.
fun <T> LazyListScope.tilesInRows(list: List<T>, cell: @Composable RowScope.(T) -> Unit) {
    list.chunked(2).forEachIndexed { i, pair ->
        item(key = "tiles-$i") {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (x in pair) cell(x)
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun LazyListScope.pendingItems(pending: List<String>) {
    if (pending.isEmpty()) return
    item(key = "h-pending") { SectionTitle("Ждут отправки", pending.size) }
    itemsIndexed(pending, key = { i, _ -> "p-$i" }) { i, p ->
        Surface(shape = segmentShape(i, pending.size), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Text(p, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
        }
    }
}

// Лист дела — как карточка дела в вебе (вариант А, выбор владельца 2026-12-18): текст и
// заметка правятся прямо в листе, срок и время — строками (календарь, часы) и быстрыми
// кнопками, сфера, «В идеи», удалить, «Сделано».
@Composable
fun TaskSheetContent(
    t: Task, group: String, recent: List<String>, all: List<String>,
    onDone: () -> Unit, onMove: (String, String?) -> Unit, onSphere: (String) -> Unit, onDelete: () -> Unit,
    same: Int = 0,
    onDateTime: (String?, String?) -> Unit = { _, _ -> },
    onText: (String?, String?) -> Unit = { _, _ -> },
    onToIdea: () -> Unit = {},
    initialTitle: String? = null,
    onRepeat: (String?) -> Unit = {},
    // Новый список шагов, имя события статистики, сообщение.
    onSteps: (List<Step>, String, String?) -> Boolean = { _, _, _ -> true },
    // «Разбить на шаги»: состояние предложения модели и действия (сеть — снаружи).
    breakdown: Breakdown? = null,
    onBreakdown: () -> Unit = {},
    onBreakdownClose: () -> Unit = {},
    // Взять в план дня; null — уже взято или нельзя (дело ждёт).
    onPlan: (() -> Unit)? = null
) {
    val c = MaterialTheme.colorScheme
    val today = LocalDate.now()
    var title by remember(t.id, t.title) { mutableStateOf(initialTitle ?: t.title) }
    var notes by remember(t.id, t.notes) { mutableStateOf(t.notes) }
    var picker by remember { mutableStateOf<String?>(null) }
    val changed = title.trim() != t.title || notes.trim() != t.notes.trim()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SphereDot(t.sphere, t.sub, 12.dp)
            Spacer(Modifier.width(8.dp))
            Text(listOfNotNull(t.label, t.repeat?.let { "↻ ${repeatLabel(it)}" }, t.event?.title?.let { "📅 $it" }, if (isOverdue(t)) "просрочено" else null).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge, color = if (isOverdue(t)) c.error else c.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        TextField(
            value = title, onValueChange = { title = it.replace("\n", " ") },
            textStyle = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
        TextField(
            value = notes, onValueChange = { notes = it }, placeholder = { Text("Заметка") },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp), minLines = 2,
            shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = cardColor(), unfocusedContainerColor = cardColor(),
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
            )
        )
        if (t.attachments > 0) Text("Вложений: ${t.attachments} (видны в Telegram)", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        if (changed) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { title = t.title; notes = t.notes }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Отмена") }
            TextButton(
                onClick = { onText(title.trim().takeIf { it.isNotEmpty() && it != t.title }, notes.trim().takeIf { it != t.notes.trim() }) },
                enabled = title.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Сохранить") }
        }

        Spacer(Modifier.height(12.dp))
        PropRow("Срок", t.due?.let { ruDate(it) } ?: "без срока", 0, 3, onClick = { picker = "date" }, onClear = t.due?.let { { onMove("none", null) } })
        Spacer(Modifier.height(2.dp))
        PropRow("Время", t.time ?: "без времени", 1, 3, onClick = { picker = "time" }, onClear = t.time?.let { { onDateTime(t.due, null) } })
        Spacer(Modifier.height(2.dp))
        Box {
            PropRow("Повтор", t.repeat?.let { repeatLabel(it).replaceFirstChar { c -> c.uppercase() } } ?: "не повторять", 2, 3, onClick = { picker = "repeat" }, onClear = t.repeat?.let { { onRepeat(null) } })
            DropdownMenu(expanded = picker == "repeat", onDismissRequest = { picker = null }) {
                for ((v, l) in REPEATS) DropdownMenuItem(text = { Text(l) }, onClick = { picker = null; if (v != t.repeat) onRepeat(v) })
            }
        }
        if (t.repeat == null && same > 1) Text(
            "Открыто $same ${if (same % 10 in 2..4 && (same % 100 < 12 || same % 100 > 14)) "одинаковых дела" else "одинаковых дел"} — выберите повтор, и они станут одной серией: в списках останутся пропущенные и ближайшее.",
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 8.dp)
        )
        // Повторяющиеся дела пока без шагов (как на сервере).
        if (t.repeat == null && t.series == null) {
            StepsSection(t, onSteps)
            BreakdownBlock(breakdown, onBreakdown, onBreakdownClose) { add -> if (add.isEmpty()) onBreakdownClose() else if (onSteps(t.steps + add.map { Step(0, it) }, "task.breakdown_save", "Шагов добавлено: ${add.size}")) onBreakdownClose() }
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(
                Triple("Сегодня", "today", today.toString()),
                Triple("Завтра", "tomorrow", today.plusDays(1).toString()),
                Triple("Через неделю", "week", today.plusDays(7).toString())
            )
            for ((label, to, due) in options) {
                FilledTonalButton(onClick = { onMove(to, due) }, enabled = due != t.due, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
            }
            if (onPlan != null) OutlinedButton(onClick = onPlan, modifier = Modifier.heightIn(min = 48.dp)) { Text("☀ В план дня") }
        }

        SectionTitle("Сфера")
        val selected = if (t.label in all) t.label else t.sphere
        SpherePicker(selected, recent, all, allowAuto = false) { it?.let { l -> if (l != selected) onSphere(l) } }

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onToIdea, modifier = Modifier.heightIn(min = 48.dp)) { Text("💡 В идеи") }
            Spacer(Modifier.width(8.dp))
            OutlinedIconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Delete, "Удалить", tint = c.error) }
            Spacer(Modifier.weight(1f))
            Button(onClick = onDone, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Сделано", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    when (picker) {
        "date" -> {
            val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(t.due ?: today.toString()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            DatePickerDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        picker = null
                        state.selectedDateMillis?.let { ms -> onDateTime(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString(), t.time) }
                    }) { Text("Поставить") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Отмена") } }
            ) { DatePicker(state) }
        }
        "time" -> {
            val (h, m) = (t.time ?: "09:00").split(":").map { it.toInt() }
            val state = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
            AlertDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        picker = null
                        onDateTime(t.due ?: today.toString(), "%02d:%02d".format(state.hour, state.minute))
                    }) { Text("Поставить") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Отмена") } },
                text = { TimePicker(state) }
            )
        }
    }
}

// Шаги дела (как в вебе): по очереди; отметка, правка, удаление, добавление; у текущего шага —
// «Жду до» (до этого дня дело не в «Сегодня» и не в просроченном) и напоминание в Telegram.
@Composable
fun StepsSection(t: Task, onSteps: (List<Step>, String, String?) -> Boolean) {
    val c = MaterialTheme.colorScheme
    val color = SphereColors.of(t.sphere, t.sub)
    // Правка текста — по месту в списке; список изменился (убрали шаг, пришёл свежий) — правка сброшена.
    var editing by remember(t.id, t.steps) { mutableStateOf<Int?>(null) }
    var draft by remember(t.id) { mutableStateOf("") }
    var adding by remember(t.id) { mutableStateOf("") }
    var picker by remember(t.id) { mutableStateOf<String?>(null) }
    var remindDay by remember(t.id) { mutableStateOf<String?>(null) }
    val cur = t.step
    fun save(list: List<Step>, name: String, msg: String?) = onSteps(list, name, msg)
    SectionTitle(if (t.steps.isEmpty()) "Шаги" else "Шаги · ${t.stepsDone} из ${t.steps.size}")
    val curIdx = t.steps.indexOfFirst { !it.done }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        t.steps.forEachIndexed { i, s ->
            val isCur = i == curIdx
            Surface(shape = segmentShape(i, t.steps.size), color = if (isCur) sphereTint(t.sphere, t.sub, 0.14f) else cardColor(), modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.heightIn(min = 52.dp).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Checkbox) {
                                val list = t.steps.mapIndexed { j, x -> if (j == i) x.copy(status = if (x.done) "open" else "done") else x }
                                val left = list.count { !it.done }
                                save(list, "task.step_done", when {
                                    s.done -> "Шаг снова не сделан"
                                    left == 0 -> null
                                    else -> list.firstOrNull { !it.done }?.let { "Шаг сделан. Дальше: ${it.title}" } ?: "Шаг сделан"
                                })
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.size(20.dp).border(2.dp, color, CircleShape).then(if (s.done) Modifier.background(color, CircleShape) else Modifier))
                        }
                        if (editing == i) {
                            TextField(
                                value = draft, onValueChange = { draft = it.replace("\n", " ") }, singleLine = true,
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    val v = draft.trim(); editing = null
                                    if (v.isNotEmpty() && v != s.title) save(t.steps.mapIndexed { j, x -> if (j == i) x.copy(title = v) else x }, "task.step_title", "Шаг сохранён")
                                }),
                                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                            )
                        } else Text(
                            s.title, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (s.done) TextDecoration.LineThrough else null,
                            color = if (s.done) c.onSurfaceVariant else c.onSurface,
                            modifier = Modifier.weight(1f).clickable { editing = i; draft = s.title }.padding(vertical = 10.dp)
                        )
                        IconButton(onClick = { save(t.steps.filterIndexed { j, _ -> j != i }, "task.step_del", "Шаг убран") }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, "Убрать шаг", Modifier.size(18.dp), tint = c.onSurfaceVariant)
                        }
                    }
                    if (isCur) {
                        StepProp("⏳ Жду до", s.waitUntil?.let { ruDate(it) } ?: "не жду", onClick = { picker = "wait" },
                            onClear = s.waitUntil?.let { { save(t.steps.mapIndexed { j, x -> if (j == i) x.copy(waitUntil = null) else x }, "task.step_wait", "Больше не ждём") } })
                        StepProp("🔔 Напомнить", s.remindAt?.let { r -> "${ruDate(r.substringBefore("T"))}, ${r.substringAfter("T")}" } ?: "нет", onClick = { picker = "remindDay" },
                            onClear = s.remindAt?.let { { save(t.steps.mapIndexed { j, x -> if (j == i) x.copy(remindAt = null) else x }, "task.step_remind", "Без напоминания") } })
                    }
                }
            }
        }
        TextField(
            value = adding, onValueChange = { adding = it.replace("\n", " ") }, singleLine = true,
            placeholder = { Text(if (t.steps.isEmpty()) "+ Разбить на шаги: первый шаг" else "+ Следующий шаг") },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                val v = adding.trim()
                // Поле очищается, только если шаг принят (пока прошлый сохраняется — текст остаётся).
                if (v.isNotEmpty() && save(t.steps + Step(0, v), "task.step_add", null)) adding = ""
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = cardColor(), unfocusedContainerColor = cardColor(),
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
    val today = LocalDate.now()
    fun setCur(f: (Step) -> Step, name: String, msg: String) {
        val idx = t.steps.indexOfFirst { !it.done }; if (idx < 0) return
        save(t.steps.mapIndexed { j, x -> if (j == idx) f(x) else x }, name, msg)
    }
    when (picker) {
        "wait", "remindDay" -> {
            val start = (if (picker == "wait") cur?.waitUntil else cur?.remindAt?.substringBefore("T")) ?: today.plusDays(1).toString()
            // «Жду до» — только будущие дни (сегодня и раньше ничего бы не изменили); напоминание — с сегодня.
            val first = if (picker == "wait") today.plusDays(1) else today
            val state = rememberDatePickerState(
                initialSelectedDateMillis = maxOf(LocalDate.parse(start), first).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                selectableDates = object : androidx.compose.material3.SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(first)
                }
            )
            DatePickerDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        val d = state.selectedDateMillis?.let { ms -> Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                        if (d == null) { picker = null; return@TextButton }
                        if (picker == "wait") { picker = null; setCur({ it.copy(waitUntil = d) }, "task.step_wait", "Жду до ${ruDate(d)}") }
                        else { remindDay = d; picker = "remindTime" }
                    }) { Text(if (picker == "wait") "Поставить" else "Дальше") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Отмена") } }
            ) { DatePicker(state) }
        }
        "remindTime" -> {
            val hm = (cur?.remindAt?.substringAfter("T") ?: "10:00").split(":")
            val h = hm.getOrNull(0)?.toIntOrNull() ?: 10
            val m = hm.getOrNull(1)?.toIntOrNull() ?: 0
            val state = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
            AlertDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        picker = null
                        val d = remindDay ?: today.toString()
                        setCur({ it.copy(remindAt = "${d}T%02d:%02d".format(state.hour, state.minute)) }, "task.step_remind", "Напомню о шаге")
                    }) { Text("Поставить") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Отмена") } },
                text = { TimePicker(state) }
            )
        }
    }
}

// Предложение модели: загрузка, ошибка или список шагов, которые можно поправить.
data class Breakdown(val loading: Boolean = false, val steps: List<String> = emptyList(), val error: String? = null)

@Composable
fun BreakdownBlock(b: Breakdown?, onAsk: () -> Unit, onClose: () -> Unit, onSave: (List<String>) -> Unit) {
    val c = MaterialTheme.colorScheme
    if (b == null) {
        FilledTonalButton(onClick = onAsk, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text("✨ Разбить на шаги") }
        return
    }
    Surface(shape = RoundedCornerShape(20.dp), color = c.primaryContainer.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                b.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Думаю над шагами…", style = MaterialTheme.typography.bodyMedium)
                }
                b.error != null -> {
                    Text(b.error, style = MaterialTheme.typography.bodyMedium, color = c.error)
                    Row {
                        FilledTonalButton(onClick = onAsk, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ещё раз") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Закрыть") }
                    }
                }
                else -> {
                    var drafts by remember(b.steps) { mutableStateOf(b.steps) }
                    Text("Предложение — поправьте, лишнее сотрите:", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    drafts.forEachIndexed { i, v ->
                        TextField(
                            value = v, onValueChange = { nv -> drafts = drafts.toMutableList().also { it[i] = nv.replace("\n", " ") } },
                            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = cardColor(), unfocusedContainerColor = cardColor(),
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onSave(drafts.map { it.trim() }.filter { it.isNotEmpty() }) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Сохранить шаги") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Отмена") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepProp(label: String, value: String, onClick: () -> Unit, onClear: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 44.dp).padding(start = 48.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (onClear != null) IconButton(onClick = onClear, modifier = Modifier.size(44.dp)) { Icon(Icons.Filled.Close, "Убрать", Modifier.size(18.dp)) }
    }
}

// Повтор дела — как в вебе (сервер: day, week, 2week, month, year).
val REPEATS = listOf(null to "Не повторять", "day" to "Каждый день", "week" to "Каждую неделю", "2week" to "Каждые 2 недели", "month" to "Каждый месяц", "year" to "Каждый год")
fun repeatLabel(rule: String): String {
    val m = Regex("^(\\d+)?(day|week|month|year)$").find(rule) ?: return rule
    val n = m.groupValues[1].toIntOrNull() ?: 1
    val unit = m.groupValues[2]
    if (n == 1) return mapOf("day" to "каждый день", "week" to "каждую неделю", "month" to "каждый месяц", "year" to "каждый год").getValue(unit)
    fun f(a: String, b: String, c: String) = if (n % 10 == 1 && n % 100 != 11) a else if (n % 10 in 2..4 && (n % 100 < 12 || n % 100 > 14)) b else c
    val w = mapOf("day" to listOf("день", "дня", "дней"), "week" to listOf("неделю", "недели", "недель"), "month" to listOf("месяц", "месяца", "месяцев"), "year" to listOf("год", "года", "лет")).getValue(unit)
    return "${f("каждый", "каждые", "каждые")} $n ${f(w[0], w[1], w[2])}"
}

// Строка свойства в листе дела: подпись, значение (нажать — изменить) и ✕ — убрать.
@Composable
private fun PropRow(label: String, value: String, i: Int, n: Int, onClick: () -> Unit, onClear: (() -> Unit)?) {
    Surface(onClick = onClick, shape = segmentShape(i, n), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(80.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (onClear != null) IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, "Убрать", Modifier.size(20.dp)) }
        }
    }
}

// Лист идеи (как карточка идеи в вебе): текст правится, сфера, «В архив», «В дела».
@Composable
fun IdeaSheetContent(
    idea: Idea, recent: List<String>, all: List<String>,
    onText: (String) -> Unit, onSphere: (String) -> Unit, onArchive: () -> Unit, onToTask: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    var text by remember(idea.id, idea.text) { mutableStateOf(idea.text) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SphereDot(idea.sphere, size = 12.dp)
            Spacer(Modifier.width(8.dp))
            Text(listOf("💡 Идея", idea.label).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        TextField(
            value = text, onValueChange = { text = it }, textStyle = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
        )
        if (text.trim() != idea.text) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { text = idea.text }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Отмена") }
            TextButton(onClick = { onText(text.trim()) }, enabled = text.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Сохранить") }
        }
        SectionTitle("Сфера")
        val selected = if (idea.label in all) idea.label else idea.sphere
        SpherePicker(selected, recent, all, allowAuto = false) { it?.let { l -> if (l != selected) onSphere(l) } }
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onArchive, modifier = Modifier.heightIn(min = 48.dp)) { Text("В архив") }
            Spacer(Modifier.weight(1f))
            Button(onClick = onToTask, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("В дела", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// Повторы — открытые дела с одним и тем же текстом (как в вебе): в списках только просроченные
// и ближайшее следующее, со значком ↻; остальные — на своих датах, когда до них дойдёт.
// Ключ свёртки: у настоящего повтора — серия; у прочих — текст и сфера (как сервер собирает их в
// серию). Без сферы одинаковое дело из другой сферы прятало ближайшее повторение серии.
fun repKey(t: Task): String =
    t.series?.let { "s$it" } ?: "${t.sphere}|${t.sub ?: ""}|${t.title.lowercase().replace(Regex("[\\s.,;:!?«»\"'()-]+"), " ").trim()}"

// Ближайшее открытое повторение серии, кроме только что сделанного дела.
fun nextInSeries(d: NowData, series: Int, exceptId: Int): Task? =
    d.groups.flatMap { it.items }.filter { it.series == series && it.id != exceptId && it.due != null }.minByOrNull { it.due!! }

// Возвращает: какие скрыть и сколько одинаковых у каждого из группы.
fun repeatsOf(tasks: List<Task>): Pair<Set<Int>, Map<Int, Int>> {
    val groups = tasks.groupBy(::repKey).values.filter { it.size > 1 }
    val hide = mutableSetOf<Int>()
    for (g in groups) {
        var next = false
        for (t in g.sortedWith(compareBy({ it.due ?: "9" }, { it.time ?: "99" }))) {
            if (isOverdue(t)) continue
            if (next) hide += t.id else next = true
        }
    }
    return hide to groups.flatMap { g -> g.map { it.id to g.size } }.toMap()
}

// Повторяющееся дело (как в Google Календаре): к чему применить удаление или перенос.
// Ответ: "one", "following", "all" или null — отмена.
@Composable
fun ScopeDialog(kind: String, onPick: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onPick(null) },
        title = { Text(scopeTitle(kind)) },
        text = { ScopeChoice(kind, onPick) },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { onPick(null) }) { Text("Отмена") } }
    )
}

fun scopeTitle(kind: String) = if (kind == "delete") "Удалить повторяющееся дело" else "Перенести повторяющееся дело"

@Composable
fun ScopeChoice(kind: String, onPick: (String?) -> Unit) {
    val opts = listOf("one" to "Только это", "following" to "Это и следующие") +
        if (kind == "delete") listOf("all" to "Все повторения") else emptyList()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEach { (v, l) ->
            OutlinedButton(onClick = { onPick(v) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(l, Modifier.fillMaxWidth()) }
        }
    }
}

// Карточка мероприятия: время, место и описание (там предмет, преподаватель, ссылки). Только просмотр.
// Лист мероприятия (как карточка в вебе): у основного календаря правятся название, место,
// заметки, дата, время и сфера; у календаря только для чтения — замок и те же строки без правки.
// Дела — прикрепить (срок — день мероприятия) и открепить. Сеть — снаружи.
@Composable
fun EventSheetContent(
    e: Event, onLink: (String) -> Unit,
    recent: List<String> = emptyList(), all: List<String> = emptyList(),
    candidates: List<Task> = emptyList(),
    onEdit: (Map<String, Any>, String) -> Unit = { _, _ -> },
    onAttach: (Task) -> Unit = {}, onDetach: (EventTask) -> Unit = {}, onOpenTask: (Int) -> Unit = {}
) {
    val c = MaterialTheme.colorScheme
    val ro = !e.editable
    val night = !e.allDay && java.time.Instant.ofEpochMilli(e.start).atZone(java.time.ZoneId.systemDefault()).toLocalDate() != java.time.Instant.ofEpochMilli(e.end - 1).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val zone = java.time.ZoneId.systemDefault()
    val startAt = java.time.Instant.ofEpochMilli(e.start).atZone(zone)
    val endAt = java.time.Instant.ofEpochMilli(e.end).atZone(zone)
    val ymd = startAt.toLocalDate().toString()
    var title by remember(e.id, e.title) { mutableStateOf(e.title) }
    var place by remember(e.id, e.location) { mutableStateOf(e.location) }
    var notes by remember(e.id, e.description) { mutableStateOf(e.description) }
    var picker by remember(e.id) { mutableStateOf<String?>(null) }
    var newStart by remember(e.id) { mutableStateOf<Int?>(null) }
    val changed = !ro && (title.trim() != e.title || place.trim() != e.location.trim() || (e.notesEditable && notes != e.description))
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = cardColor(), unfocusedContainerColor = cardColor(), disabledContainerColor = cardColor(),
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
        disabledTextColor = c.onSurface
    )
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            e.sphere?.let { SphereDot(it, e.sub); Spacer(Modifier.width(8.dp)) }
            Text("Мероприятие" + (e.label?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (ro) Icon(Icons.Filled.Lock, "Только для чтения", Modifier.size(18.dp), tint = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        TextField(
            value = title, onValueChange = { title = it.replace("\n", " ") }, readOnly = ro,
            textStyle = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedIndicatorColor = if (ro) Color.Transparent else c.primary)
        )
        Spacer(Modifier.height(8.dp))
        val n = 3 + (if (e.repeat != null) 1 else 0)
        var i = 0
        EventRow("Дата", ruDate(ymd), i++, n, if (ro) null else ({ picker = "date" }))
        Spacer(Modifier.height(2.dp))
        EventRow("Время", if (e.allDay) "весь день" else eventWhen(e), i++, n, if (ro || e.allDay || night) null else ({ picker = "start" }))
        Spacer(Modifier.height(2.dp))
        e.repeat?.let { EventRow("Повтор", it.replaceFirstChar { ch -> ch.uppercase() }, i++, n, null); Spacer(Modifier.height(2.dp)) }
        TextField(
            value = place, onValueChange = { place = it.replace("\n", " ") }, readOnly = ro, singleLine = true,
            placeholder = { if (!ro) Text("Место") }, leadingIcon = { Text("📍") },
            modifier = Modifier.fillMaxWidth(), shape = segmentShape(i, n), colors = fieldColors
        )
        TextField(
            value = notes, onValueChange = { notes = it }, readOnly = ro || !e.notesEditable, placeholder = { if (!ro && e.notesEditable) Text("Заметки: что взять, о чём спросить") },
            trailingIcon = if (!ro && !e.notesEditable) ({ Icon(Icons.Filled.Lock, "Описание с оформлением — правится в Google Календаре", Modifier.size(18.dp)) }) else null,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 2, shape = RoundedCornerShape(16.dp), colors = fieldColors
        )
        if (changed) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { title = e.title; place = e.location; notes = e.description }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Отмена") }
            TextButton(onClick = {
                val body = mutableMapOf<String, Any>()
                if (title.trim() != e.title) body["title"] = title.trim()
                if (place.trim() != e.location.trim()) body["location"] = place.trim()
                if (e.notesEditable && notes != e.description) { body["notes"] = notes; body["notesBase"] = e.description }
                onEdit(body, "Сохранено")
            }, enabled = title.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Сохранить") }
        }
        eventLinks(e).forEach { u ->
            OutlinedButton(onClick = { onLink(u) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
                Text("Открыть ${u.substringAfter("://").substringBefore('/')}", maxLines = 1)
            }
        }

        SectionTitle("Дела", e.tasks.size.takeIf { it > 0 })
        e.tasks.forEachIndexed { j, t ->
            Surface(onClick = { onOpenTask(t.id) }, shape = segmentShape(j, e.tasks.size + 1), color = cardColor(), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Row(Modifier.heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SphereDot(t.sphere, t.sub); Spacer(Modifier.width(12.dp))
                    Text(t.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDetach(t) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, "Открепить", Modifier.size(20.dp)) }
                }
            }
        }
        if (e.id != null) Surface(onClick = { picker = "attach" }, shape = segmentShape(e.tasks.size, e.tasks.size + 1), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("+ Прикрепить дело", style = MaterialTheme.typography.bodyLarge, color = c.primary)
            }
        }

        if (!ro) {
            SectionTitle("Сфера")
            SpherePicker(e.label, recent, all, allowAuto = false) { l -> l?.let { if (it != e.label) onEdit(mapOf("sphere" to it), "Сфера: $it") } }
        } else e.label?.let { Spacer(Modifier.height(12.dp)); EventRow("Сфера", it, 0, 1, null) }
    }

    when (picker) {
        "date" -> {
            val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(ymd).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            DatePickerDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        picker = null
                        state.selectedDateMillis?.let { ms -> val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString(); if (d != ymd) onEdit(mapOf("date" to d), "Перенесено: ${ruDate(d)}") }
                    }) { Text("Перенести") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Отмена") } }
            ) { DatePicker(state) }
        }
        "start", "end" -> key(picker) {
            // Начало и конец — по очереди, одним запросом: конец открывается на новом начале
            // плюс прежняя длительность.
            val which = picker
            val s0 = startAt.hour * 60 + startAt.minute
            val len = ((e.end - e.start) / 60000).toInt()
            val from = if (which == "start") s0 else newStart ?: s0
            val initial = if (which == "start") s0 else (from + len).coerceAtMost(23 * 60 + 59)
            val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
            val f = { m: Int -> "%02d:%02d".format(m / 60, m % 60) }
            AlertDialog(
                onDismissRequest = { picker = null; newStart = null },
                title = { Text(if (which == "start") "Начало" else "Конец") },
                confirmButton = {
                    TextButton(onClick = {
                        val m = state.hour * 60 + state.minute
                        if (which == "start") { newStart = m; picker = "end" }
                        else {
                            picker = null
                            val st = newStart; newStart = null
                            val body = mutableMapOf<String, Any>()
                            if (st != null && st != s0) body["time"] = f(st)
                            if (m <= from) { onEdit(emptyMap(), "Конец раньше начала"); return@TextButton }
                            if (m != from + len) body["end"] = f(m)
                            if (body.isNotEmpty()) onEdit(body, "${f(from)}–${f(m)}")
                        }
                    }) { Text(if (which == "start") "Дальше" else "Готово") }
                },
                dismissButton = { TextButton(onClick = { picker = null; newStart = null }) { Text("Отмена") } },
                text = { TimePicker(state) }
            )
        }
        "attach" -> {
            var q by remember { mutableStateOf("") }
            val list = candidates.filter { q.isBlank() || it.title.contains(q, ignoreCase = true) }.take(50)
            AlertDialog(
                onDismissRequest = { picker = null },
                title = { Text("Прикрепить дело") },
                text = {
                    Column {
                        TextField(value = q, onValueChange = { q = it }, placeholder = { Text("Поиск") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors, shape = RoundedCornerShape(16.dp))
                        Spacer(Modifier.height(8.dp))
                        if (list.isEmpty()) Text("Нет подходящих открытых дел", color = c.onSurfaceVariant)
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(list.size) { k ->
                                val t = list[k]
                                Surface(onClick = { picker = null; onAttach(t) }, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SphereDot(t.sphere, t.sub); Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(t.title, style = MaterialTheme.typography.bodyLarge)
                                            Text(listOfNotNull(t.label, t.due?.let { ruDate(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { picker = null }) { Text("Закрыть") } }
            )
        }
    }
}

// Строка мероприятия: подпись и значение; без действия — только для чтения.
@Composable
private fun EventRow(label: String, value: String, i: Int, n: Int, onClick: (() -> Unit)?) {
    val content: @Composable () -> Unit = {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(80.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
    if (onClick != null) Surface(onClick = onClick, shape = segmentShape(i, n), color = cardColor(), modifier = Modifier.fillMaxWidth()) { content() }
    else Surface(shape = segmentShape(i, n), color = cardColor(), modifier = Modifier.fillMaxWidth()) { content() }
}

fun eventWhen(e: Event): String {
    if (e.allDay) return "весь день"
    val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale("ru"))
    return "${f.format(java.util.Date(e.start))}–${f.format(java.util.Date(e.end))}"
}

fun eventLinks(e: Event): List<String> =
    Regex("""https?://[^\s<>"']+""").findAll(e.location + "\n" + e.description).map { it.value.trimEnd('.', ',', ')', ';') }.distinct().take(3).toList()
