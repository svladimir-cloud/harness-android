@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ru.harness.dela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LargeExtendedFloatingActionButton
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

// Новый вид в стиле M3 Expressive. Три варианта главного экрана (A, B, C) и
// окна записи — на выбор владельцу; после выбора останется один.
// Экраны без сети и Prefs: данные и действия снаружи (скриншоты в CI).

// --- Общее ------------------------------------------------------------------------

@Composable
fun cardColor(): Color {
    val c = MaterialTheme.colorScheme
    return if (c.surface.luminance() > 0.5f) c.surfaceContainerLowest else c.surfaceContainerHigh
}

@Composable
fun DelaNavBar(tab: Int, onTab: (Int) -> Unit) {
    ShortNavigationBar {
        ShortNavigationBarItem(selected = tab == 0, onClick = { onTab(0) }, icon = { Icon(Icons.Filled.Home, null) }, label = { Text("Сейчас") })
        ShortNavigationBarItem(selected = tab == 1, onClick = { onTab(1) }, icon = { Icon(Icons.Filled.Star, null) }, label = { Text("Идеи") })
        ShortNavigationBarItem(selected = tab == 2, onClick = { onTab(2) }, icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Настройки") })
    }
}

// Рамка: снизу вкладки, главное действие — одна кнопка «Записать».
@Composable
fun NewFrame(tab: Int, onTab: (Int) -> Unit, snackbar: SnackbarHostState, fab: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = { DelaNavBar(tab, onTab) },
        floatingActionButton = fab,
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface
    ) { p -> Box(Modifier.padding(p).fillMaxSize()) { content() } }
}

@Composable
fun CaptureFab(onClick: () -> Unit, large: Boolean = false) {
    val text: @Composable () -> Unit = { Text("Записать") }
    val icon: @Composable () -> Unit = { Icon(Icons.Filled.Edit, null) }
    if (large) LargeExtendedFloatingActionButton(text = text, icon = icon, onClick = onClick)
    else MediumExtendedFloatingActionButton(text = text, icon = icon, onClick = onClick)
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

fun taskMeta(t: Task, group: String, showSphere: Boolean = true): String = listOfNotNull(
    if (showSphere) t.label else null,
    t.due?.let { if (group == "today" || it == LocalDate.now().toString()) null else ruDate(it) },
    if (t.attachments > 0) "${t.attachments} влож." else null,
    if (t.unsorted) "не разобрано — проверьте сферу" else null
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

// Дело карточкой: смахнуть вправо — готово, влево — на завтра; нажать — действия.
// peek — сдвиг для скриншота, чтобы показать смахивание.
@Composable
fun TaskCard(
    t: Task, group: String, shape: Shape,
    onOpen: () -> Unit, onDone: () -> Unit, onLater: () -> Unit,
    container: Color = cardColor(), showSphere: Boolean = true, peek: Dp = 0.dp
) {
    val body: @Composable () -> Unit = {
        Surface(onClick = onOpen, shape = shape, color = container, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 64.dp).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                DoneCircle(SphereColors.of(t.sphere, t.sub), onDone)
                Column(Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 4.dp)) {
                    Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val meta = taskMeta(t, group, showSphere)
                    if (meta.isNotEmpty()) Text(
                        meta, style = MaterialTheme.typography.bodyMedium,
                        color = if (group == "overdue") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                t.time?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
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
            scope.launch { state.reset() }
        }
    ) { body() }
}

@Composable
fun SectionTitle(text: String, count: Int, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 20.dp, bottom = 6.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = color)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.background(color.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
            Text("$count", style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

@Composable
fun groupColor(key: String): Color = when (key) {
    "overdue" -> MaterialTheme.colorScheme.error
    "wife" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun Pill(text: String, container: Color, content: Color, leading: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.heightIn(min = 36.dp).background(container, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.let { it(); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun eventLine(e: Event): String =
    (if (e.allDay) "весь день" else SimpleDateFormat("HH:mm", Locale("ru")).format(Date(e.start))) + "  " + e.title

// Заголовок экрана: дата, крупное «Сейчас», сводка дня одной строкой плашек.
@Composable
fun NowHeader(data: NowData?, onFeedback: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 8.dp, start = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(data?.today?.let { fullDate(it) } ?: "", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = onFeedback) { Text("Неудобно?", color = c.onSurfaceVariant) }
        }
        Text("Сейчас", style = MaterialTheme.typography.displaySmallEmphasized, color = c.onSurface)
        if (data != null) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Сделано: ${data.doneToday}", c.secondaryContainer, c.onSecondaryContainer, leading = { Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = c.onSecondaryContainer) })
                data.events.firstOrNull()?.let { e ->
                    Pill(eventLine(e), c.surfaceContainerHigh, c.onSurface, leading = { e.sphere?.let { SphereDot(it, e.sub) } })
                }
            }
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
fun EmptyNow(doneToday: Int) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(136.dp).background(c.primaryContainer, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, Modifier.size(56.dp), tint = c.onPrimaryContainer)
        }
        Spacer(Modifier.height(24.dp))
        Text("Открытых дел нет", style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            (if (doneToday > 0) "Сегодня сделано: $doneToday. " else "") + "Новое дело — кнопкой «Записать» внизу.",
            style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center
        )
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

private fun LazyListScope.taskGroup(
    key: String, title: String?, items: List<Task>, actions: NowActions, onOpen: (Task) -> Unit,
    color: @Composable () -> Color, showSphere: Boolean = true, peekId: Int? = null
) {
    if (title != null) item(key = "h-$key") { SectionTitle(title, items.size, color()) }
    itemsIndexed(items, key = { _, t -> "t-$key-${t.id}" }) { i, t ->
        TaskCard(
            t, key, segmentShape(i, items.size),
            onOpen = { onOpen(t) }, onDone = { actions.onDone(t) },
            onLater = { actions.onMove(t, key, "tomorrow", LocalDate.now().plusDays(1).toString()) },
            showSphere = showSphere, peek = if (t.id == peekId) 120.dp else 0.dp
        )
    }
}

@Composable
private fun CollapsedRow(title: String, count: Int, open: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (open) "Свернуть" else "Показать", Modifier.padding(start = 8.dp))
        }
    }
}

// --- Вариант A: «Списком» — группы по срочности, сегментированные карточки ---------

@Composable
fun NowA(
    data: NowData?, error: String?, actions: NowActions, onFeedback: () -> Unit,
    pending: List<String> = emptyList(), initialShowSomeday: Boolean = false, onOpen: (Task) -> Unit = {}, peekId: Int? = null
) {
    var showSomeday by remember { mutableStateOf(initialShowSomeday) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { NowHeader(data, onFeedback) }
        error?.let { item { StatusBanner(it) } }
        pendingItems(pending)
        if (data == null) return@LazyColumn
        if (data.groups.all { it.items.isEmpty() }) {
            item { EmptyNow(data.doneToday) }
            return@LazyColumn
        }
        for (g in data.groups) {
            if (g.items.isEmpty()) continue
            if (g.key == "someday") {
                item(key = "c-someday") {
                    CollapsedRow(g.title, g.items.size, showSomeday) { showSomeday = !showSomeday; actions.onSomedayToggle(showSomeday) }
                }
                if (!showSomeday) continue
            }
            taskGroup(g.key, if (g.key == "someday") null else g.title, g.items, actions, onOpen, { groupColor(g.key) }, peekId = peekId)
        }
    }
}

// --- Вариант B: «Плитки сфер» — срочное наверху, остальное плитками по сферам ------

private val urgentKeys = setOf("wife", "overdue", "today")

@Composable
fun NowB(
    data: NowData?, error: String?, actions: NowActions, onFeedback: () -> Unit,
    pending: List<String> = emptyList(), initialSphere: String? = null, onOpen: (Task) -> Unit = {}
) {
    var selected by remember { mutableStateOf(initialSphere) }
    val c = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { NowHeader(data, onFeedback) }
        error?.let { item { StatusBanner(it) } }
        pendingItems(pending)
        if (data == null) return@LazyColumn
        if (data.groups.all { it.items.isEmpty() }) {
            item { EmptyNow(data.doneToday) }
            return@LazyColumn
        }
        val allUrgent = data.groups.filter { it.key in urgentKeys }.flatMap { g -> g.items.map { g.key to it } }
        // Три первых, остальные — по «Ещё N»: плитки сфер видны без прокрутки.
        if (allUrgent.isNotEmpty()) item(key = "urgent") {
            var all by remember { mutableStateOf(false) }
            val urgent = if (all) allUrgent else allUrgent.take(3)
            Surface(color = c.primaryContainer, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(top = 16.dp, bottom = 8.dp, start = 8.dp, end = 8.dp)) {
                    Text("Сначала это", style = MaterialTheme.typography.titleLargeEmphasized, color = c.onPrimaryContainer, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
                    urgent.forEachIndexed { i, (key, t) ->
                        TaskCard(
                            t, key, segmentShape(i, urgent.size, outer = 20.dp),
                            onOpen = { onOpen(t) }, onDone = { actions.onDone(t) },
                            onLater = { actions.onMove(t, key, "tomorrow", LocalDate.now().plusDays(1).toString()) }
                        )
                        if (i < urgent.size - 1) Spacer(Modifier.height(2.dp))
                    }
                    if (allUrgent.size > 3) TextButton(onClick = { all = !all }, modifier = Modifier.padding(start = 4.dp).heightIn(min = 48.dp)) {
                        Text(if (all) "Свернуть" else "Ещё ${allUrgent.size - 3}", color = c.onPrimaryContainer)
                    }
                }
            }
        }
        // Остальное — по сферам: плитка = сфера, число дел и ближайшее.
        val rest = data.groups.filter { it.key !in urgentKeys }.flatMap { g -> g.items.map { g.key to it } }
        val bySphere = rest.groupBy { it.second.sphere }
        if (bySphere.isNotEmpty()) {
            item(key = "h-spheres") { SectionTitle("По сферам", rest.size) }
            items2(bySphere.keys.toList()) { sphere ->
                val list = bySphere.getValue(sphere)
                SphereTile(sphere, list.size, list.first().second.title, selected == sphere, Modifier.weight(1f)) {
                    selected = if (selected == sphere) null else sphere
                }
            }
            selected?.let { s ->
                val list = bySphere[s].orEmpty()
                item(key = "sel-$s") { Spacer(Modifier.height(10.dp)) }
                itemsIndexed(list, key = { _, p -> "s-${p.second.id}" }) { i, (key, t) ->
                    TaskCard(
                        t, key, segmentShape(i, list.size), onOpen = { onOpen(t) }, onDone = { actions.onDone(t) },
                        onLater = { actions.onMove(t, key, "tomorrow", LocalDate.now().plusDays(1).toString()) },
                        container = sphereTint(s, null, 0.10f), showSphere = false
                    )
                }
            }
        }
    }
}

// Плитки по две в ряд.
private fun <T> LazyListScope.items2(list: List<T>, cell: @Composable androidx.compose.foundation.layout.RowScope.(T) -> Unit) {
    list.chunked(2).forEachIndexed { i, pair ->
        item(key = "row2-$i") {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (x in pair) cell(x)
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SphereTile(sphere: String, count: Int, next: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (selected) 32.dp else 20.dp),
        color = if (selected) c.secondaryContainer else sphereTint(sphere, null, 0.14f),
        modifier = modifier.heightIn(min = 112.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SphereDot(sphere, size = 12.dp)
                Spacer(Modifier.width(8.dp))
                Text(sphere, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            Text("$count", style = MaterialTheme.typography.headlineLargeEmphasized, modifier = Modifier.padding(top = 4.dp))
            Text(next, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --- Вариант C: «Фокус» — одно главное дело крупно, фильтр по сферам ----------------

@Composable
fun NowC(
    data: NowData?, error: String?, actions: NowActions, onFeedback: () -> Unit, recent: List<String>,
    pending: List<String> = emptyList(), initialFilter: String? = null, onOpen: (Task) -> Unit = {}, onMoreSpheres: () -> Unit = {}
) {
    var filter by remember { mutableStateOf(initialFilter) }
    var showSomeday by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { NowHeader(data, onFeedback) }
        error?.let { item { StatusBanner(it) } }
        pendingItems(pending)
        if (data == null) return@LazyColumn
        if (data.groups.all { it.items.isEmpty() }) {
            item { EmptyNow(data.doneToday) }
            return@LazyColumn
        }
        val first = data.groups.filter { it.key in urgentKeys }.firstNotNullOfOrNull { g -> g.items.firstOrNull()?.let { g.key to it } }
        first?.let { (key, t) -> item(key = "hero") { HeroTask(t, key, actions) } }
        item(key = "filter") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                val opts = listOf<String?>(null) + recent.take(3)
                opts.forEachIndexed { i, s ->
                    ToggleButton(
                        checked = filter == s, onCheckedChange = { filter = s },
                        shapes = if (i == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedMiddleButtonShapes(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(s ?: "Все") }
                }
                ToggleButton(
                    checked = false, onCheckedChange = { onMoreSpheres() },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(), modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Ещё"); Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp)) }
            }
        }
        for (g in data.groups) {
            val items = g.items.filter { (filter == null || it.sphere == filter) && it.id != first?.second?.id }
            if (items.isEmpty()) continue
            if (g.key == "someday") {
                item(key = "c-someday") { CollapsedRow(g.title, items.size, showSomeday) { showSomeday = !showSomeday; actions.onSomedayToggle(showSomeday) } }
                if (!showSomeday) continue
            }
            taskGroup(g.key, if (g.key == "someday") null else g.title, items, actions, onOpen, { groupColor(g.key) })
        }
    }
}

@Composable
fun HeroTask(t: Task, group: String, actions: NowActions) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.primaryContainer, shape = RoundedCornerShape(32.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SphereDot(t.sphere, t.sub, 12.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    listOfNotNull(if (group == "overdue") "Просрочено" else if (group == "wife") "От жены" else "Сегодня", t.time).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge, color = c.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(t.title, style = MaterialTheme.typography.headlineSmallEmphasized, color = c.onPrimaryContainer)
            val meta = taskMeta(t, group, showSphere = !(group == "wife" && t.label == "От жены"))
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer.copy(alpha = 0.8f))
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { actions.onDone(t) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Сделано")
                }
                FilledTonalButton(onClick = { actions.onMove(t, group, "tomorrow", LocalDate.now().plusDays(1).toString()) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Завтра") }
            }
        }
    }
}

// --- Запись: общие части --------------------------------------------------------------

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

// Последние три сферы видны сразу, остальные — за «Ещё».
fun shownSpheres(selected: String?, recent: List<String>, all: List<String>): List<String> {
    val base = (recent + all).distinct().take(3)
    return if (selected != null && selected !in base) listOf(selected) + base.take(2) else base
}

@Composable
fun SpherePicker(selected: String?, recent: List<String>, all: List<String>, initialMore: Boolean = false, onSelect: (String?) -> Unit) {
    var more by remember { mutableStateOf(initialMore) }
    val shown = shownSpheres(selected, recent, all)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Авто") })
        for (l in shown) FilterChip(
            selected = selected == l, onClick = { onSelect(if (selected == l) null else l) },
            label = { Text(l) }, leadingIcon = { SphereDot(l) }
        )
        FilterChip(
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

fun captureHint(choice: CaptureChoice): String =
    "Запишу как: ${if (choice.idea) "идея" else "дело"} · ${choice.sphere ?: "сферу определю сам"}"

// Лист снизу (как в CaptureActivity: окно поверх затемнения).
@Composable
fun BottomSheetSurface(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 32.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape))
                }
                content()
            }
        }
    }
}

@Composable
private fun captureFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
)

class CaptureState(initial: String, choice: CaptureChoice) {
    var text by mutableStateOf(initial)
    var choice by mutableStateOf(choice)
}

// --- Запись A: «Лист» — поле, Дело/Идея, сферы чипами, большая кнопка ---------------

@Composable
fun CaptureA(
    initial: String, recent: List<String>, all: List<String>, onSend: (String, CaptureChoice) -> Unit, onClose: () -> Unit,
    initialChoice: CaptureChoice = CaptureChoice(), question: String? = null, initialMore: Boolean = false
) {
    val s = remember { CaptureState(initial, initialChoice) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BottomSheetSurface {
        Text(if (question != null) "Уточните" else "Новая запись", style = MaterialTheme.typography.titleLargeEmphasized)
        question?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(12.dp))
        TextField(
            value = s.text, onValueChange = { s.text = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text(if (question != null) "Ответ" else if (s.choice.idea) "Идея…" else "Что сделать?") },
            textStyle = MaterialTheme.typography.titleMedium, minLines = 2, maxLines = 6,
            shape = RoundedCornerShape(20.dp), colors = captureFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend(s.text, s.choice) })
        )
        if (question == null) {
            Spacer(Modifier.height(16.dp))
            KindToggle(s.choice.idea, { s.choice = s.choice.copy(idea = it) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            SpherePicker(s.choice.sphere, recent, all, initialMore) { s.choice = s.choice.copy(sphere = it) }
            Text(captureHint(s.choice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Закрыть") }
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSend(s.text, s.choice) }, enabled = s.text.isNotBlank(), modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Записать", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// --- Запись B: «Плитки» — крупный текст, сферы плитками 2×2 -------------------------

@Composable
fun CaptureB(
    initial: String, recent: List<String>, all: List<String>, onSend: (String, CaptureChoice) -> Unit, onClose: () -> Unit,
    initialChoice: CaptureChoice = CaptureChoice(), question: String? = null, initialMore: Boolean = false
) {
    val s = remember { CaptureState(initial, initialChoice) }
    var more by remember { mutableStateOf(initialMore) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val c = MaterialTheme.colorScheme
    BottomSheetSurface {
        KindToggle(s.choice.idea, { s.choice = s.choice.copy(idea = it) }, Modifier.fillMaxWidth())
        question?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
        TextField(
            value = s.text, onValueChange = { s.text = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).focusRequester(focus),
            placeholder = { Text(if (s.choice.idea) "Идея…" else "Что сделать?", style = MaterialTheme.typography.headlineSmall) },
            textStyle = MaterialTheme.typography.headlineSmall, minLines = 2, maxLines = 5,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend(s.text, s.choice) })
        )
        Text("Сфера", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        val shown = shownSpheres(s.choice.sphere, recent, all)
        val tiles: List<String?> = shown + listOf(null)
        tiles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (l in pair) {
                    val sel = l != null && s.choice.sphere == l
                    Surface(
                        onClick = { if (l == null) more = !more else s.choice = s.choice.copy(sphere = if (sel) null else l) },
                        shape = RoundedCornerShape(if (sel) 28.dp else 16.dp),
                        color = if (sel) c.secondaryContainer else if (l == null) c.surfaceContainerHighest else sphereTint(l, null, 0.14f),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (l != null) { SphereDot(l, size = 12.dp); Spacer(Modifier.width(10.dp)) }
                            Text(l ?: "Ещё сферы", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (sel) Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                            if (l == null) Icon(if (more) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        if (more) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (l in all.filter { it !in shown }) FilterChip(selected = false, onClick = { more = false; s.choice = s.choice.copy(sphere = l) }, label = { Text(l) }, leadingIcon = { SphereDot(l) })
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(captureHint(s.choice), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 4.dp))
            FilledIconButton(
                onClick = { onSend(s.text, s.choice) }, enabled = s.text.isNotBlank(),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.size(width = 80.dp, height = 64.dp)
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Записать") }
        }
    }
}

// --- Запись C: «Строка» — как сообщение: поле и кнопка, настройки свёрнуты ----------

@Composable
fun CaptureC(
    initial: String, recent: List<String>, all: List<String>, onSend: (String, CaptureChoice) -> Unit, onClose: () -> Unit,
    initialChoice: CaptureChoice = CaptureChoice(), question: String? = null, initialOptions: Boolean = false
) {
    val s = remember { CaptureState(initial, initialChoice) }
    var options by remember { mutableStateOf(initialOptions) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val c = MaterialTheme.colorScheme
    BottomSheetSurface {
        question?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp)) }
        if (options && question == null) {
            SpherePicker(s.choice.sphere, recent, all) { s.choice = s.choice.copy(sphere = it) }
            Spacer(Modifier.height(8.dp))
        }
        Surface(color = c.surfaceContainerHighest, shape = RoundedCornerShape(28.dp)) {
            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.Bottom) {
                IconToggleButton(checked = s.choice.idea, onCheckedChange = { s.choice = s.choice.copy(idea = it) }, modifier = Modifier.size(56.dp)) {
                    Icon(LightbulbIcon, if (s.choice.idea) "Идея — включено" else "Записать как идею", tint = if (s.choice.idea) c.tertiary else c.onSurfaceVariant)
                }
                TextField(
                    value = s.text, onValueChange = { s.text = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    placeholder = { Text(if (s.choice.idea) "Идея…" else "Записать дело…") },
                    textStyle = MaterialTheme.typography.bodyLarge, maxLines = 5,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend(s.text, s.choice) })
                )
                FilledIconButton(onClick = { onSend(s.text, s.choice) }, enabled = s.text.isNotBlank(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Записать")
                }
            }
        }
        if (question == null) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { options = !options }, modifier = Modifier.heightIn(min = 48.dp)) {
                s.choice.sphere?.let { SphereDot(it); Spacer(Modifier.width(8.dp)) }
                Text("Сфера: ${s.choice.sphere ?: "авто"}")
                Icon(if (options) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(if (s.choice.idea) "идея" else "дело", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        }
    }
}
