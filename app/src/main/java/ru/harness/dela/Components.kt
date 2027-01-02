@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ru.harness.dela

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

// Общие части экранов в стиле M3 Expressive («плитки сфер»).

// Карточка чуть светлее фона в светлой теме и чуть светлее — в тёмной.
@Composable
fun cardColor(): Color {
    val c = MaterialTheme.colorScheme
    return if (c.surface.luminance() > 0.5f) c.surfaceContainerLowest else c.surfaceContainerHigh
}

@Composable
fun DelaNavBar(tab: Int, onTab: (Int) -> Unit) {
    ShortNavigationBar {
        // Без подписей — только значки (просьба владельца 2026-12-19); название — для TalkBack.
        ShortNavigationBarItem(selected = tab == 0, onClick = { onTab(0) }, icon = { Icon(Icons.Filled.Home, "Сейчас") }, label = null)
        ShortNavigationBarItem(selected = tab == 4, onClick = { onTab(4) }, icon = { Icon(Icons.Filled.DateRange, "День") }, label = null)
        ShortNavigationBarItem(selected = tab == 5, onClick = { onTab(5) }, icon = { Icon(Icons.Filled.PlayArrow, "Одно дело") }, label = null)
        ShortNavigationBarItem(selected = tab == 1, onClick = { onTab(1) }, icon = { Icon(Icons.Filled.Edit, "Запись") }, label = null)
        ShortNavigationBarItem(selected = tab == 2, onClick = { onTab(2) }, icon = { Icon(Icons.Filled.Star, "Идеи") }, label = null)
        ShortNavigationBarItem(selected = tab == 3, onClick = { onTab(3) }, icon = { Icon(Icons.Filled.Settings, "Настройки") }, label = null)
    }
}

// Рамка приложения: снизу вкладки, главное действие — одна кнопка «Записать».
// Без данных — для скриншотов.
@Composable
fun AppFrame(tab: Int, onTab: (Int) -> Unit, snackbar: SnackbarHostState, fab: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = { DelaNavBar(tab, onTab) },
        floatingActionButton = fab,
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface
    ) { p -> Box(Modifier.padding(p).consumeWindowInsets(p).fillMaxSize()) { content() } }
}

@Composable
fun CaptureFab(onClick: () -> Unit) {
    MediumExtendedFloatingActionButton(text = { Text("Записать") }, icon = { Icon(Icons.Filled.Edit, null) }, onClick = onClick)
}

@Composable
fun SphereDot(sphere: String, sub: String? = null, size: Dp = 10.dp) {
    Box(Modifier.size(size).background(SphereColors.of(sphere, sub), CircleShape))
}

// Круг «сделано»: обводка цветом сферы, зона нажатия 48 dp.
@Composable
fun DoneCircle(color: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = "Отметить сделанным" },
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(24.dp).border(2.5.dp, color, CircleShape)) }
}

fun isOverdue(t: Task): Boolean = t.due != null && t.due < LocalDate.now().toString()

fun taskMeta(t: Task, group: String, showSphere: Boolean = true): String = listOfNotNull(
    if (showSphere) t.label else null,
    // У просроченного время — здесь, рядом с датой (крупно справа — только сегодня и вперёд).
    t.due?.let { if (it == LocalDate.now().toString()) null else ruDate(it) + (if (isOverdue(t) && t.time != null) ", ${t.time}" else "") },
    if (t.attachments > 0) "${t.attachments} влож." else null,
    t.waitUntil?.let { "⏳ жду до ${ruDate(it)}" },
    if (t.unsorted) "не разобрано — проверьте сферу" else null,
    (taskTags(t) - tagsIn(t.title).toSet()).takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" }
).joinToString(" · ")

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, shape: Shape) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> c.primary to c.onPrimary
        SwipeToDismissBoxValue.EndToStart -> c.tertiaryContainer to c.onTertiaryContainer
        else -> Color.Transparent to Color.Transparent
    }
    Row(
        Modifier.fillMaxSize().clip(shape).background(bg).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (direction == SwipeToDismissBoxValue.EndToStart) Arrangement.End else Arrangement.Start
    ) {
        if (direction == SwipeToDismissBoxValue.StartToEnd) {
            Icon(Icons.Filled.Check, null, tint = fg)
            Spacer(Modifier.width(8.dp))
            Text("Готово", color = fg, style = MaterialTheme.typography.labelLarge)
        } else if (direction == SwipeToDismissBoxValue.EndToStart) {
            Text("Завтра", color = fg, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.DateRange, null, tint = fg)
        }
    }
}

// Дело карточкой: смахнуть вправо — готово, влево — на завтра (с отменой);
// нажать — все действия. peek — сдвиг для скриншота смахивания.
@Composable
fun TaskCard(
    t: Task, group: String, shape: Shape,
    onOpen: () -> Unit, onDone: () -> Unit, onLater: () -> Unit,
    container: Color = cardColor(), showSphere: Boolean = true, peek: Dp = 0.dp, same: Int = 0
) {
    val body: @Composable () -> Unit = {
        Surface(onClick = onOpen, shape = shape, color = container, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 64.dp).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                DoneCircle(SphereColors.of(t.sphere, t.sub), onDone)
                Column(Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 4.dp)) {
                    // ↻ — настоящий повтор (серия), ×N — просто N одинаковых открытых дел.
                    // Дело с шагами: крупно — текущий шаг, мелко — само дело и «1 из 3».
                    val step = t.step
                    if (step != null) {
                        Text(step.title, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text("${t.title} · ${t.stepsDone} из ${t.steps.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else
                    Text(if (t.repeat != null) "↻ ${t.title}" else if (same > 1) "×$same ${t.title}" else t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val meta = taskMeta(t, group, showSphere)
                    if (meta.isNotEmpty()) Text(
                        meta, style = MaterialTheme.typography.bodyMedium,
                        color = if (isOverdue(t)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                t.time?.takeIf { !isOverdue(t) }?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
    if (peek != 0.dp) {
        Box {
            Box(Modifier.matchParentSize()) {
                SwipeBackground(if (peek > 0.dp) SwipeToDismissBoxValue.StartToEnd else SwipeToDismissBoxValue.EndToStart, shape)
            }
            Box(Modifier.offset(x = peek)) { body() }
        }
        return
    }
    val scope = rememberCoroutineScope()
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        backgroundContent = { SwipeBackground(state.dismissDirection, shape) },
        onDismiss = { v ->
            if (v == SwipeToDismissBoxValue.StartToEnd) onDone() else if (v == SwipeToDismissBoxValue.EndToStart) onLater()
            // Карточка вернётся на место, если дело восстановят «Отменить».
            scope.launch { state.reset() }
        }
    ) { body() }
}

@Composable
fun SectionTitle(text: String, count: Int? = null, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 28.dp, bottom = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = color)
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.background(color.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text("$count", style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
    }
}

@Composable
fun Pill(text: String, container: Color, content: Color, leading: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.heightIn(min = 36.dp).clip(CircleShape).background(container).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.let { it(); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun eventLine(e: Event): String =
    (if (e.allDay) "весь день" else SimpleDateFormat("HH:mm", Locale("ru")).format(Date(e.start))) + "  " + e.title

// Заголовок экрана: строка над ним (дата), крупное название, «Неудобно?».
@Composable
fun ScreenHeader(title: String, overline: String, onFeedback: (() -> Unit)?, below: @Composable ColumnScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 8.dp, start = 4.dp)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(overline, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            onFeedback?.let { TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text("Неудобно?", color = c.onSurfaceVariant) } }
        }
        Text(title, style = MaterialTheme.typography.displaySmallEmphasized, color = c.onSurface)
        below()
    }
}

// Сводка дня под заголовком: сделано и события календаря — плашками.
@Composable
fun DaySummary(data: NowData, onEvent: (Event) -> Unit = {}, onDone: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Spacer(Modifier.height(12.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Сделано: ${data.doneToday}", c.secondaryContainer, c.onSecondaryContainer, leading = { Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = c.onSecondaryContainer) }, onClick = onDone)
        for (e in data.events) {
            val dot: (@Composable () -> Unit)? = e.sphere?.let { s -> @Composable { SphereDot(s, e.sub) } }
            Pill(eventLine(e), c.surfaceContainerHigh, c.onSurface, leading = dot, onClick = { onEvent(e) })
        }
    }
}

@Composable
fun StatusBanner(text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
}

// Пустое состояние: что случилось и что делать дальше.
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(136.dp).background(c.primaryContainer, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(56.dp), tint = c.onPrimaryContainer)
        }
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// Плитка сферы: название, число, строка-подсказка. Выбранная — круглее и тоном.
@Composable
// accent — плитка не сферы, а списка («Сегодня», «Просроченное»): свой цвет точки и тона.
fun SphereTile(sphere: String, count: Int, next: String, selected: Boolean, modifier: Modifier, accent: Color? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (selected) 32.dp else 20.dp)
    Surface(
        shape = shape,
        color = when {
            accent != null -> lerp(c.surfaceContainerLow, accent, if (selected) 0.30f else 0.14f)
            selected -> c.secondaryContainer
            else -> sphereTint(sphere, null, 0.14f)
        },
        modifier = modifier.heightIn(min = 120.dp).clip(shape).combinedClickable(onLongClick = onLongClick, onClick = onClick)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (accent != null) Box(Modifier.size(12.dp).background(accent, CircleShape)) else SphereDot(sphere, size = 12.dp)
                Spacer(Modifier.width(8.dp))
                Text(sphere, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.KeyboardArrowUp, "Свернуть", Modifier.size(20.dp))
            }
            Text("$count", style = MaterialTheme.typography.headlineLargeEmphasized, modifier = Modifier.padding(top = 4.dp))
            Text(next, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// Последние три сферы видны сразу, остальные — за «Ещё».
fun shownSpheres(selected: String?, recent: List<String>, all: List<String>): List<String> {
    val base = (recent.filter { it in all || all.isEmpty() } + all).distinct().take(3)
    return if (selected != null && selected !in base) listOf(selected) + base.take(2) else base
}

@Composable
fun SpherePicker(selected: String?, recent: List<String>, all: List<String>, allowAuto: Boolean = true, initialMore: Boolean = false, onSelect: (String?) -> Unit) {
    var more by remember { mutableStateOf(initialMore) }
    val shown = shownSpheres(selected, recent, all)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowAuto) FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Авто") })
        for (l in shown) FilterChip(
            selected = selected == l, onClick = { onSelect(if (selected == l && allowAuto) null else l) },
            label = { Text(l) }, leadingIcon = { SphereDot(l) }
        )
        val others = all.filter { it !in shown }
        if (others.isNotEmpty()) FilterChip(
            selected = more, onClick = { more = !more }, label = { Text("Ещё") },
            trailingIcon = { Icon(if (more) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(FilterChipDefaults.IconSize)) }
        )
    }
    if (more) {
        val others = all.filter { it !in shown }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            FlowRow(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (l in others) FilterChip(selected = false, onClick = { more = false; onSelect(l) }, label = { Text(l) }, leadingIcon = { SphereDot(l) })
            }
        }
    }
}

// Лист снизу без системного окна — для окна записи и скриншотов.
@Composable
fun BottomSheetSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            // Нажатие внутри листа не должно доходить до затемнения, которое закрывает окно.
            modifier = modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }
        ) {
            Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 32.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape))
                }
                content()
            }
        }
    }
}

// «пн, 14 декабря» — для строки над заголовком.
fun fullDate(ymd: String): String = runCatching {
    val d = LocalDate.parse(ymd)
    val wd = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")[d.dayOfWeek.value - 1]
    val months = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
    "$wd, ${d.dayOfMonth} ${months[d.monthValue - 1]}"
}.getOrDefault(ymd)

fun ruDate(ymd: String): String = runCatching {
    val d = LocalDate.parse(ymd)
    val today = LocalDate.now()
    when (d) {
        today -> "сегодня"
        today.plusDays(1) -> "завтра"
        today.minusDays(1) -> "вчера"
        else -> {
            val wd = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")[d.dayOfWeek.value - 1]
            "$wd ${d.dayOfMonth}.${"%02d".format(d.monthValue)}"
        }
    }
}.getOrDefault(ymd)
