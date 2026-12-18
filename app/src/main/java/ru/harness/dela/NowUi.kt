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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate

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
    val onOpen: (Task, String) -> Unit = { _, _ -> }
)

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
    onGroup: (String, Boolean) -> Unit = { _, _ -> }
) {
    var selected by remember { mutableStateOf(initialSphere) }
    var opened by remember { mutableStateOf(openGroups) }
    val c = MaterialTheme.colorScheme
    PullToRefreshBox(isRefreshing = loading, onRefresh = actions.onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item(key = "header") {
                ScreenHeader("Сейчас", data?.today?.let { fullDate(it) } ?: "", onFeedback) { if (data != null) DaySummary(data) }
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
            val all = data.groups.flatMap { g -> g.items.map { g.key to it } }
            val todayStr = data.today
            val lists = listOf(
                Triple("today", "Сегодня", all.filter { it.second.due == todayStr }.sortedBy { it.second.time ?: "99" }),
                Triple("overdue", "Просроченное", all.filter { isOverdue(it.second) }.sortedWith(compareBy({ it.second.due }, { it.second.time ?: "99" })))
            ).filter { it.third.isNotEmpty() }
            if (lists.isNotEmpty()) {
                item(key = "lists") {
                    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for ((key, name, list) in lists) {
                            val on = key in opened
                            SphereTile(name, list.size, list.first().second.title, on, Modifier.weight(1f), accent = if (key == "today") c.primary else c.error) {
                                opened = if (on) opened - key else opened + key
                                onGroup(key, !on)
                            }
                        }
                        if (lists.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                for ((key, name, list) in lists) if (key in opened) {
                    item(key = "h-$key") { SectionTitle(name, list.size) }
                    itemsIndexed(list, key = { _, p -> "$key-${p.second.id}" }) { i, (g, t) -> NowCard(actions, g, t, i, list.size, peekId, peek) }
                }
            }

            // По сферам — все открытые дела, срочные тоже: каждая сфера видна. Больше дел — выше.
            val bySphere = all.groupBy { it.second.sphere }.mapValues { (_, l) -> l.sortedWith(compareBy({ it.second.due ?: "9" }, { it.second.time ?: "99" })) }
                .entries.sortedByDescending { it.value.size }.associate { it.key to it.value }
            if (bySphere.isNotEmpty()) {
                item(key = "h-spheres") { SectionTitle("По сферам", all.size) }
                tilesInRows(bySphere.keys.toList()) { sphere ->
                    val list = bySphere.getValue(sphere)
                    SphereTile(sphere, list.size, list.first().second.title, selected == sphere, Modifier.weight(1f)) {
                        selected = if (selected == sphere) null else sphere
                        actions.onTile(selected != null)
                    }
                }
                selected?.let { s ->
                    val list = bySphere[s].orEmpty()
                    if (list.isNotEmpty()) {
                        item(key = "h-sel") { SectionTitle(s, list.size) }
                        itemsIndexed(list, key = { _, p -> "s-${p.second.id}" }) { i, (key, t) -> NowCard(actions, key, t, i, list.size, peekId, peek, showSphere = false, tint = true) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowCard(
    actions: NowActions, key: String, t: Task, i: Int, n: Int, peekId: Int?, peek: Dp,
    outer: Dp = 16.dp, showSphere: Boolean = true, tint: Boolean = false
) {
    TaskCard(
        t, key, segmentShape(i, n, outer = outer),
        onOpen = { actions.onOpen(t, key) }, onDone = { actions.onDone(t) },
        onLater = { actions.onMove(t, key, "tomorrow", tomorrow()) },
        container = if (tint) sphereTint(t.sphere, null, 0.10f) else cardColor(),
        showSphere = showSphere, peek = if (t.id == peekId) peek else 0.dp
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

// Все действия с делом — листом снизу (нажатие на карточку).
@Composable
fun TaskSheetContent(
    t: Task, group: String, recent: List<String>, all: List<String>,
    onDone: () -> Unit, onMove: (String, String?) -> Unit, onSphere: (String) -> Unit, onDelete: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val today = LocalDate.now()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SphereDot(t.sphere, t.sub, 12.dp)
            Spacer(Modifier.width(8.dp))
            Text(listOfNotNull(t.label, t.due?.let { ruDate(it) }, t.time).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Text(t.title, style = MaterialTheme.typography.headlineSmallEmphasized)
        if (t.notes.isNotBlank()) Text(t.notes, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        if (t.attachments > 0) Text("Вложений: ${t.attachments}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))

        SectionTitle("Когда")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(
                Triple("Сегодня", "today", today.toString()),
                Triple("Завтра", "tomorrow", today.plusDays(1).toString()),
                Triple("Через неделю", "week", today.plusDays(7).toString()),
                Triple("Без срока", "none", null)
            )
            for ((label, to, due) in options) {
                val current = due == t.due
                FilledTonalButton(onClick = { onMove(to, due) }, enabled = !current, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
            }
        }

        SectionTitle("Сфера")
        val selected = if (t.label in all) t.label else t.sphere
        SpherePicker(selected, recent, all, allowAuto = false) { it?.let { l -> if (l != selected) onSphere(l) } }

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onDelete, colors = ButtonDefaults.outlinedButtonColors(contentColor = c.error), modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Удалить")
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = onDone, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Сделано", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
