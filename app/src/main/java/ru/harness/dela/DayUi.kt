package ru.harness.dela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Вкладка «День» (просьба владельца 2026-12-19): один день календаря по часам, как столбец
// недели в вебе — события, дела со временем, будущие повторения, сделанное зачёркнутым.
// Сутки целиком, прокрутка внутри; открывается с начала рабочих часов. Без сети и Prefs —
// данные и действия снаружи (скриншоты).

private data class DayItem(val start: Int, val end: Int, val event: Event? = null, val task: Task? = null, val repeat: RepeatV? = null, val done: Task? = null, val plan: PlanItem? = null) {
    var lane = 0
    var lanes = 1
}

// Минуты от полуночи этого дня (событие может начаться вчера или закончиться завтра).
fun minutesOf(ms: Long, day: String): Int {
    val c = Calendar.getInstance().apply { time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day)!! }
    return ((ms - c.timeInMillis) / 60_000).toInt()
}

private fun hm(t: String?): Int? = t?.split(":")?.takeIf { it.size == 2 }?.let { (h, m) -> h.toIntOrNull()?.times(60)?.plus(m.toIntOrNull() ?: 0) }

private fun layoutLanes(items: List<DayItem>): List<DayItem> {
    val out = mutableListOf<DayItem>()
    var cluster = mutableListOf<DayItem>()
    var end = -1
    fun close() { val n = (cluster.maxOfOrNull { it.lane } ?: 0) + 1; cluster.forEach { it.lanes = n }; out += cluster; cluster = mutableListOf() }
    for (e in items.sortedBy { it.start }) {
        if (cluster.isNotEmpty() && e.start >= end) close()
        // Блок рисуется не короче ~25 мин (24 dp) — по этой высоте и считаем пересечения.
        val used = cluster.filter { maxOf(it.end, it.start + 25) > e.start }.map { it.lane }.toSet()
        var lane = 0; while (lane in used) lane++
        e.lane = lane; cluster += e; end = maxOf(end, e.end, e.start + 25)
    }
    if (cluster.isNotEmpty()) close()
    return out
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayContent(
    day: String,
    today: String,
    tasks: List<Task>,
    cal: DayCal?,
    error: String?,
    nowMinutes: Int?,
    onShift: (Int) -> Unit,
    onToday: () -> Unit,
    onTask: (Task) -> Unit,
    onDone: (Task) -> Unit,
    onEvent: (Event) -> Unit,
    onFeedback: (() -> Unit)?,
    hour: Dp = 60.dp,
    refreshing: Boolean = false,
    // План дня: блоки в календаре, несделанное раньше, «Взять дело», «Одно дело».
    plan: DayPlan? = null,
    onPick: (() -> Unit)? = null,
    onLeft: () -> Unit = {},
    onFocus: (() -> Unit)? = null,
    onPlanItem: (PlanItem) -> Unit = {},
    onPlanDone: (PlanItem) -> Unit = {},
    onPlanMove: (PlanItem, Int) -> Unit = { _, _ -> }
) {
    val c = MaterialTheme.colorScheme
    val events = cal?.events.orEmpty()
    val planned = plan?.items.orEmpty()
    // Дело уже стоит в плане — второй раз (по сроку) его не показываем.
    val inPlan = planned.filter { it.step == null }.map { it.task.id }.toSet()
    // Прикреплённые к мероприятию этого дня — значком «📎» на нём, не отдельно.
    val attached = events.flatMap { e -> e.tasks.map { it.id } }.toSet()
    val tasks = tasks.filter { it.id !in inPlan && it.id !in attached }
    val untimed = tasks.filter { hm(it.time) == null }
    val repeats = cal?.repeats.orEmpty()
    val done = cal?.done.orEmpty().filter { it.id !in inPlan }
    val items = layoutLanes(
        events.filter { !it.allDay }.map { e -> DayItem(minutesOf(e.start, day).coerceAtLeast(0), minutesOf(e.end, day).coerceAtMost(1440), event = e) } +
            tasks.mapNotNull { t -> hm(t.time)?.let { DayItem(it, it + 30, task = t) } } +
            repeats.mapNotNull { r -> hm(r.time)?.let { DayItem(it, it + 30, repeat = r) } } +
            done.mapNotNull { t -> hm(t.time)?.let { DayItem(it, it + 30, done = t) } } +
            planned.mapNotNull { p -> p.start?.let { DayItem(it, (it + p.len).coerceAtMost(1440), plan = p) } }
    )
    var drag = 0f
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp).pointerInput(day) {
            // Смахнуть влево — следующий день, вправо — предыдущий.
            detectHorizontalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (abs(drag) > 120) onShift(if (drag < 0) 1 else -1) }) { _, d -> drag += d }
        }
    ) {
        ScreenHeader("День", fullDate(day), onFeedback) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Предыдущий день") }
                TextButton(onClick = onToday, enabled = day != today) { Text("Сегодня") }
                FilledTonalIconButton(onClick = { onShift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Следующий день") }
                Spacer(Modifier.weight(1f))
                onFocus?.let { FilledTonalButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text("Одно дело") } }
            }
        }
        // Идёт обновление с сервера — тонкая полоса; на экране уже сохранённый день.
        if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        error?.let { StatusBanner(it) }
        if (plan != null && plan.left.isNotEmpty()) Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.tertiaryContainer).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Не сделано раньше: ${plan.left.size}", color = c.onTertiaryContainer, modifier = Modifier.weight(1f))
            TextButton(onClick = onLeft, modifier = Modifier.heightIn(min = 48.dp)) { Text("Взять") }
        }
        val planUntimed = planned.filter { it.time == null }
        // Без времени: события на весь день, дела, повторения, сделанное.
        val allDay = events.filter { it.allDay }
        val doneUntimed = done.filter { it.time == null }
        val repUntimed = repeats.filter { it.time == null }
        if (allDay.isNotEmpty() || untimed.isNotEmpty() || doneUntimed.isNotEmpty() || repUntimed.isNotEmpty() || planUntimed.isNotEmpty() || onPick != null) {
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                onPick?.let { Pill("+ Взять дело", c.primaryContainer, c.onPrimaryContainer, onClick = it) }
                planUntimed.forEach { p -> Box(Modifier.alpha(if (p.done) 0.55f else 1f)) { Pill((if (p.done) "✓ " else "") + p.title, c.secondaryContainer, c.onSecondaryContainer, leading = { SphereDot(p.task.sphere, p.task.sub) }, onClick = { onPlanItem(p) }) } }
                allDay.forEach { e -> Pill(clipMark(e) + e.title, sphereTint(e.sphere ?: "", e.sub, 0.45f), c.onSurface, onClick = { onEvent(e) }) }
                untimed.forEach { t -> Pill(t.title, c.surfaceContainerHigh, c.onSurface, leading = { SphereDot(t.sphere, t.sub) }, onClick = { onTask(t) }) }
                repUntimed.forEach { r -> Box(Modifier.alpha(0.6f)) { Pill("↻ ${r.title}", c.surfaceContainer, c.onSurfaceVariant, leading = { SphereDot(r.sphere, r.sub) }) } }
                doneUntimed.forEach { t -> Box(Modifier.alpha(0.55f)) { Pill("✓ ${t.title}", c.surfaceContainer, c.onSurfaceVariant) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        val hourPx = with(LocalDensity.current) { hour.toPx() }
        val startHour = minOf(8, (items.minOfOrNull { it.start } ?: 480) / 60)
        // Начальная прокрутка — сразу в состоянии: scrollTo до разметки упирается в 0.
        val scroll = remember(day, cal != null) { ScrollState(((startHour * hourPx) - 8).toInt().coerceAtLeast(0)) }
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(c.surfaceContainerLow).verticalScroll(scroll)
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(hour * 24 + 96.dp).padding(top = 8.dp)) {
                val gut = 40.dp
                val w = maxWidth - gut - 8.dp
                for (h in 0 until 24) {
                    Box(Modifier.offset(y = hour * h).fillMaxWidth().height(1.dp).padding(start = gut).background(c.outlineVariant.copy(alpha = 0.6f)))
                    if (h > 0) Text("$h", Modifier.offset(x = 4.dp, y = hour * h - 8.dp).width(28.dp), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                for (b in items) {
                    val x = gut + w * b.lane / b.lanes
                    val y = hour * b.start / 60
                    val ht = maxOf(hour * (b.end - b.start) / 60 - 2.dp, 24.dp)
                    val m = Modifier.offset(x = x, y = y + 1.dp).width(w / b.lanes - 3.dp).height(ht).clip(RoundedCornerShape(10.dp))
                    if (b.plan != null) {
                        PlanBlock(b.plan, b.start, b.end, hourPx, x, y + 1.dp, w / b.lanes - 3.dp, ht, { onPlanItem(b.plan) }, { onPlanDone(b.plan) }, { m2 -> onPlanMove(b.plan, m2) })
                        continue
                    }
                    when {
                        b.event != null -> EventBlock(b.event, day, m) { onEvent(b.event) }
                        b.task != null -> TaskBlock(b.task, m, onOpen = { onTask(b.task) }, onDone = { onDone(b.task) })
                        b.repeat != null -> Row(m.alpha(0.6f).border(1.dp, SphereColors.of(b.repeat.sphere, b.repeat.sub), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${b.repeat.time} ↻ ${b.repeat.title}", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        b.done != null -> Row(m.alpha(0.55f).background(c.surfaceContainerHigh).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${b.done.time} ✓ ${b.done.title}", style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.LineThrough), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                // Сейчас — красная линия поперёк дня.
                if (day == today && nowMinutes != null) {
                    Box(Modifier.offset(x = gut - 5.dp, y = hour * nowMinutes / 60 - 5.dp).size(10.dp).background(c.error, CircleShape))
                    Box(Modifier.offset(x = gut, y = hour * nowMinutes / 60 - 1.dp).width(w + 8.dp).height(2.dp).background(c.error))
                }
            }
        }
    }
}

// Число прикреплённых дел: «📎 » или «📎2 ».
fun clipMark(e: Event): String = when (e.tasks.size) { 0 -> ""; 1 -> "📎 "; else -> "📎${e.tasks.size} " }

@Composable
private fun EventBlock(e: Event, day: String, m: Modifier, onClick: () -> Unit) {
    val col = e.sphere?.let { SphereColors.of(it, e.sub) } ?: MaterialTheme.colorScheme.outline
    val f = SimpleDateFormat("HH:mm", Locale("ru"))
    Row(m.background(sphereTint(e.sphere ?: "", e.sub, 0.3f)).clickable(onClick = onClick)) {
        Box(Modifier.width(4.dp).fillMaxSize().background(col))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text("${f.format(Date(e.start))}–${f.format(Date(e.end))}" + clipMark(e).let { if (it.isEmpty()) "" else "  ${it.trim()}" }, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(e.title, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TaskBlock(t: Task, m: Modifier, onOpen: () -> Unit, onDone: () -> Unit) {
    val col = SphereColors.of(t.sphere, t.sub)
    Row(m.background(MaterialTheme.colorScheme.surface).border(1.5.dp, col, RoundedCornerShape(10.dp)).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
        // Круг «сделано» — отдельная зона нажатия.
        Box(Modifier.size(32.dp).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
            Box(Modifier.size(14.dp).border(2.dp, col, CircleShape))
        }
        Text("${t.time} ${t.title}", style = MaterialTheme.typography.labelMedium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
    }
}

// Пункт плана в календаре: нажать — время и длительность, придержать и тянуть — переставить
// (шаг 15 минут); круг — сделано. Пока тянут, видно новое время.
@Composable
private fun PlanBlock(p: PlanItem, start: Int, end: Int, hourPx: Float, x: Dp, y: Dp, w: Dp, h: Dp, onOpen: () -> Unit, onDone: () -> Unit, onMove: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val col = SphereColors.of(p.task.sphere, p.task.sub)
    var dy by remember(p) { mutableFloatStateOf(0f) }
    var drag by remember(p) { mutableStateOf(false) }
    fun target() = (((start + dy / hourPx * 60) / 15).roundToInt() * 15).coerceIn(0, maxOf(0, 1440 - p.len))
    val from = if (drag) target() else start
    val move by rememberUpdatedState(onMove)
    Box(
        Modifier.offset(x = x, y = y).offset { IntOffset(0, if (drag) dy.roundToInt() else 0) }.zIndex(if (drag) 2f else 1f).width(w).height(h)
            .alpha(if (p.done) 0.6f else 1f).clip(RoundedCornerShape(12.dp)).background(c.surface).border(2.dp, if (drag) c.primary else col, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .pointerInput(p) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dy = 0f; drag = true }, onDragCancel = { drag = false; dy = 0f },
                    onDragEnd = { val t = target(); drag = false; dy = 0f; if (t != start) move(t) }
                ) { change, d -> change.consume(); dy += d.y }
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(col, p.done, p.title, box = minOf(h, 40.dp), size = 16.dp, onClick = onDone)
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(p.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = if (p.done) TextDecoration.LineThrough else null)
                if (h >= 40.dp || drag) Text(
                    "${planTime(from)}–${planTime((from + end - start).coerceAtMost(1439))}" + (if (p.step != null) " · ${p.task.title}" else p.task.step?.let { " · ${it.title}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
