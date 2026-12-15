package ru.harness.dela

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import ru.harness.dela.widget.RefreshWorker
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

fun delaColors(): ColorScheme = lightColorScheme(
    primary = Color(0xFF1F6F5C),
    secondary = Color(0xFF4F6358),
    background = Color(0xFFF7F5F0),
    surface = Color(0xFFFFFFFF),
    error = Color(0xFFB3261E)
)

class MainActivity : ComponentActivity() {
    // Каждый возврат в приложение — свежие данные.
    private val resumes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = delaColors()) {
                AppRoot(resumes.intValue)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes.intValue += 1
        Usage.log(this, "app.open")
    }

    override fun onPause() {
        super.onPause()
        Usage.flush(this)
    }
}

@Composable
fun AppRoot(resumeTick: Int) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(if (Prefs.configured(context)) 0 else 2) }
    var feedbackOpen by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val screen = listOf("now", "ideas", "settings")[tab]

    LaunchedEffect(tab) { Usage.log(context, "screen.$screen") }

    AppFrame(tab = tab, onTab = { tab = it }, onFeedback = { feedbackOpen = true }, snackbar = snackbar) {
        when (tab) {
            0 -> NowScreen(resumeTick, snackbar)
            1 -> IdeasScreen(resumeTick, snackbar)
            else -> SettingsScreen(onSaved = { tab = 0 })
        }
    }

    if (feedbackOpen) FeedbackDialog(screen, snackbar) { feedbackOpen = false }
}

// Рамка приложения: заголовок, «Неудобно?», вкладки. Без данных — для скриншотов.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppFrame(tab: Int, onTab: (Int) -> Unit, onFeedback: () -> Unit, snackbar: SnackbarHostState, content: @Composable () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(listOf("Сейчас", "Идеи", "Настройки")[tab]) },
                actions = { TextButton(onClick = onFeedback) { Text("Неудобно?") } }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { onTab(0) }, icon = { Icon(Icons.Filled.Home, null) }, label = { Text("Сейчас") })
                NavigationBarItem(selected = tab == 1, onClick = { onTab(1) }, icon = { Icon(Icons.Filled.Star, null) }, label = { Text("Идеи") })
                NavigationBarItem(selected = tab == 2, onClick = { onTab(2) }, icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Настройки") })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            content()
        }
    }
}

// --- «Сейчас» -----------------------------------------------------------------

@Composable
fun NowScreen(resumeTick: Int, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val api = remember { Api(context) }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(Prefs.cachedNow(context)?.let { runCatching { NowData.parse(it) }.getOrNull() }) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var labels by remember { mutableStateOf(sphereLabels(api)) }

    var pending by remember { mutableStateOf(Outbox.pendingCaptures(context)) }

    fun reload() {
        pending = Outbox.pendingCaptures(context)
        if (Outbox.all(context).isNotEmpty()) SyncWorker.kick(context)
        scope.launch {
            loading = true
            val started = System.currentTimeMillis()
            try {
                data = api.now()
                pending = Outbox.pendingCaptures(context)
                error = null
                Usage.log(context, "now.loaded", "ms" to (System.currentTimeMillis() - started))
                if (labels.isEmpty()) labels = runCatching { api.spheres(); sphereLabels(api) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                // Без сети — последний сохранённый список (с правками из очереди).
                Prefs.cachedNow(context)?.let { c -> runCatching { NowData.parse(c) }.getOrNull()?.let { data = it } }
                error = if (Outbox.isOffline(e)) "Нет сети — показан сохранённый список, записи отправлю позже" else (e.message ?: "Не получилось обновить")
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(resumeTick) {
        runCatching { api.spheres() }
        labels = sphereLabels(api)
        reload()
    }

    // Действие с делом → сервер; без сети — в очередь и сразу на экран и в виджет.
    fun act(name: String, t: Task, body: JSONObject, undoBody: JSONObject?, message: String?) {
        scope.launch {
            try {
                api.patchRaw(t.id, body)
                Usage.log(context, name, "source" to "app")
                reload()
                RefreshWorker.refreshNow(context)
                if (message != null) {
                    val r = snackbar.showSnackbar(message, actionLabel = if (undoBody != null) "Отменить" else null, duration = SnackbarDuration.Short)
                    if (r == SnackbarResult.ActionPerformed && undoBody != null) {
                        try {
                            api.patchRaw(t.id, undoBody)
                        } catch (e: Exception) {
                            if (Outbox.isOffline(e)) Outbox.addPatch(context, t.id, undoBody) else throw e
                        }
                        Usage.log(context, "$name.undo")
                        reload()
                        RefreshWorker.refreshNow(context)
                    }
                }
            } catch (e: Exception) {
                if (!Outbox.isOffline(e)) {
                    snackbar.showSnackbar(e.message ?: "Не получилось")
                    return@launch
                }
                val before = Prefs.cachedNow(context)
                val opId = Outbox.addPatch(context, t.id, body)
                before?.let { c ->
                    val edited = LocalEdit.apply(c, t.id, body)
                    Prefs.cacheNow(context, edited)
                    data = NowData.parse(edited)
                }
                RefreshWorker.refreshWidget(context)
                Usage.log(context, name, "source" to "app", "queued" to true)
                val r = snackbar.showSnackbar("${message ?: "Сохранено"} · отправлю, когда появится сеть", actionLabel = "Отменить", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) {
                    if (Outbox.remove(context, opId) && before != null) {
                        Prefs.cacheNow(context, before)
                        data = NowData.parse(before)
                        RefreshWorker.refreshWidget(context)
                    } else if (undoBody != null) Outbox.addPatch(context, t.id, undoBody)
                    Usage.log(context, "$name.undo")
                }
            }
        }
    }

    NowContent(
        data = data,
        loading = loading,
        error = error,
        labels = labels,
        pending = pending,
        capture = { InlineCapture(onDone = { reload() }, snackbar = snackbar, labels = labels) },
        actions = NowActions(
            onRefresh = { reload(); Usage.log(context, "now.refresh") },
            onSomedayToggle = { open -> Usage.log(context, "now.someday_toggle", "open" to open) },
            onDone = { t -> act("task.done", t, JSONObject().put("status", "done"), JSONObject().put("status", "open"), "Готово: ${t.title}") },
            onMove = { t, group, to, due ->
                Usage.log(context, "task.move_to", "to" to to, "group" to group)
                act("task.move", t, JSONObject().put("due", due ?: JSONObject.NULL).put("time", JSONObject.NULL), null, "Перенесено: ${due?.let { ruDate(it) } ?: "без срока"}")
            },
            onSphere = { t, label -> act("task.sphere_fix", t, JSONObject().put("sphere", label), null, null) },
            onDelete = { t -> act("task.delete", t, JSONObject().put("status", "deleted"), JSONObject().put("status", "open"), "Удалено: ${t.title}") }
        )
    )
}

// Действия экрана «Сейчас» — снаружи, чтобы сам экран можно было показать на
// тестовых данных (скриншоты в CI).
class NowActions(
    val onRefresh: () -> Unit = {},
    val onSomedayToggle: (Boolean) -> Unit = {},
    val onDone: (Task) -> Unit = {},
    val onMove: (Task, String, String, String?) -> Unit = { _, _, _, _ -> },
    val onSphere: (Task, String) -> Unit = { _, _ -> },
    val onDelete: (Task) -> Unit = {}
)

@Composable
fun NowContent(
    data: NowData?,
    loading: Boolean,
    error: String?,
    labels: List<String>,
    capture: @Composable () -> Unit,
    actions: NowActions,
    pending: List<String> = emptyList(),
    initialShowSomeday: Boolean = false,
    initialExpanded: Int? = null
) {
    var showSomeday by remember { mutableStateOf(initialShowSomeday) }
    var expanded by remember { mutableStateOf(initialExpanded) }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { capture() }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (data != null) "${fullDate(data.today)} · сделано: ${data.doneToday}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                if (loading) CircularProgressIndicator(modifier = Modifier.padding(8.dp).width(18.dp).height(18.dp), strokeWidth = 2.dp)
                else IconButton(onClick = actions.onRefresh) { Icon(Icons.Filled.Refresh, "Обновить") }
            }
            error?.let { Text("⚠ $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
        }
        if (pending.isNotEmpty()) {
            item(key = "h-pending") {
                Text(
                    "⏳ ЖДУТ ОТПРАВКИ  ${pending.size}",
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
                )
            }
            items(pending.size, key = { "p-$it" }) { i ->
                Text(pending[i], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(start = 52.dp, end = 16.dp, top = 6.dp, bottom = 6.dp))
            }
        }
        if (data != null) {
            if (data.events.isNotEmpty()) item { EventsStrip(data.events) }
            for (g in data.groups) {
                if (g.items.isEmpty()) continue
                val collapsed = g.key == "someday" && !showSomeday
                item(key = "h-${g.key}") {
                    GroupHeader(g, collapsed = if (g.key == "someday") collapsed else null) {
                        showSomeday = !showSomeday
                        actions.onSomedayToggle(showSomeday)
                    }
                }
                if (!collapsed) items(g.items, key = { "t-${it.id}" }) { t ->
                    TaskRow(
                        t = t,
                        group = g.key,
                        expanded = expanded == t.id,
                        labels = labels,
                        onToggle = { expanded = if (expanded == t.id) null else t.id },
                        onDone = { actions.onDone(t) },
                        onMove = { to, due -> expanded = null; actions.onMove(t, g.key, to, due) },
                        onSphere = { label -> expanded = null; actions.onSphere(t, label) },
                        onDelete = { expanded = null; actions.onDelete(t) }
                    )
                }
            }
            if (data.groups.all { it.items.isEmpty() }) item {
                Text("Открытых дел нет ✓", modifier = Modifier.padding(24.dp), style = MaterialTheme.typography.titleMedium)
            }
        } else if (!loading && error == null) item {
            Text("Нет данных", modifier = Modifier.padding(24.dp))
        }
    }
}

fun sphereLabels(api: Api): List<String> {
    val o = api.cachedSpheres() ?: return emptyList()
    val arr = o.optJSONArray("labels") ?: JSONArray()
    return (0 until arr.length()).map { arr.getString(it) }
}

@Composable
fun InlineCapture(
    onDone: () -> Unit,
    snackbar: SnackbarHostState,
    labels: List<String> = emptyList(),
    initialText: String = "",
    initialChoice: CaptureChoice = CaptureChoice()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initialText) }
    var choice by remember { mutableStateOf(initialChoice) }
    var busy by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf<String?>(null) }
    var clarify by remember { mutableStateOf<String?>(null) }

    fun send() {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        busy = true
        val started = System.currentTimeMillis()
        // Ключ и время записи — до первой попытки: без сети запись уйдёт позже с ними же.
        val key = Outbox.newKey()
        val writtenAt = java.time.Instant.now().toString()
        scope.launch {
            try {
                val sentChoice = choice
                val r = Api(context).capture(t, clarify, sphere = sentChoice.sphere, key = key, writtenAt = writtenAt, asKind = sentChoice.asKind)
                Usage.log(context, "capture.sent", "source" to "app", "idea" to sentChoice.idea, "sphere_set" to (sentChoice.sphere != null), "kind" to r.kind, "ms" to (System.currentTimeMillis() - started), "fallback" to r.fallback, "clarified" to (clarify != null))
                text = ""
                if (r.kind == "unclear") {
                    question = r.question
                    clarify = r.clarify
                } else {
                    question = null
                    clarify = null
                    choice = CaptureChoice()
                    onDone()
                    RefreshWorker.refreshNow(context)
                    snackbar.showSnackbar(r.summary + if (r.fallback) " (не разобрано — поправьте сферу)" else "")
                }
            } catch (e: Exception) {
                if (Outbox.isOffline(e)) {
                    Outbox.addCapture(context, clarify?.let { "$it\nУточнение: $t" } ?: t, key, writtenAt, choice)
                    Usage.log(context, "capture.queued", "source" to "app")
                    choice = CaptureChoice()
                    text = ""
                    question = null
                    clarify = null
                    onDone()
                    snackbar.showSnackbar("⏳ Сохранено на телефоне — отправлю, когда появится сеть")
                } else {
                    Usage.log(context, "capture.error", "source" to "app")
                    snackbar.showSnackbar(e.message ?: "Не удалось отправить")
                }
            } finally {
                busy = false
            }
        }
    }

    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        question?.let { Text("❓ $it", modifier = Modifier.padding(bottom = 4.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (question != null) "Ответ" else "Записать дело или идею…") },
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() })
            )
            Spacer(Modifier.width(8.dp))
            if (busy) CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp), strokeWidth = 2.dp)
            else Button(onClick = { send() }, enabled = text.isNotBlank(), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("→") }
        }
        // Пока поле пустое — экран не загромождаем; начали писать — 💡 и сферы.
        if (text.isNotBlank() && question == null) {
            Spacer(Modifier.height(6.dp))
            CaptureOptions(choice, labels) { choice = it }
            CaptureHint(choice)
        }
    }
}

@Composable
fun EventsStrip(events: List<Event>) {
    val fmt = remember { SimpleDateFormat("HH:mm", Locale("ru")) }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(events) { e ->
            AssistChip(
                onClick = {},
                label = { Text((if (e.allDay) "весь день" else fmt.format(Date(e.start))) + " " + e.title, maxLines = 1) },
                leadingIcon = { Box(Modifier.width(8.dp).height(8.dp).background(e.sphere?.let { SphereColors.of(it, e.sub) } ?: Color.Gray, RoundedCornerShape(4.dp))) }
            )
        }
    }
}

@Composable
fun GroupHeader(g: Group, collapsed: Boolean?, onToggle: () -> Unit) {
    val color = when (g.key) {
        "overdue" -> MaterialTheme.colorScheme.error
        "wife" -> Color(0xFFB0457B)
        else -> MaterialTheme.colorScheme.secondary
    }
    Row(
        modifier = Modifier.fillMaxWidth().then(if (collapsed != null) Modifier.clickable { onToggle() } else Modifier).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(g.title.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
        Text("  ${g.items.size}", style = MaterialTheme.typography.labelMedium, color = color)
        if (collapsed != null) Text(if (collapsed) "  ▸ показать" else "  ▾ скрыть", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRow(
    t: Task,
    group: String,
    expanded: Boolean,
    labels: List<String>,
    onToggle: () -> Unit,
    onDone: () -> Unit,
    onMove: (String, String?) -> Unit,
    onSphere: (String) -> Unit,
    onDelete: () -> Unit
) {
    var sphereMenu by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().clickable { onToggle() }.padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = t.status == "done", onCheckedChange = { onDone() })
            Box(Modifier.width(4.dp).height(28.dp).background(SphereColors.of(t.sphere, t.sub), RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(t.title, style = MaterialTheme.typography.bodyLarge, textDecoration = if (t.status == "done") TextDecoration.LineThrough else null)
                val meta = listOfNotNull(
                    t.label,
                    t.due?.let { if (group == "today") null else ruDate(it) },
                    t.time,
                    if (t.attachments > 0) "📎${t.attachments}" else null,
                    if (t.unsorted) "⚠ не разобрано — проверьте сферу" else null
                ).joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        if (expanded) {
            if (t.notes.isNotBlank()) Text(t.notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 52.dp, bottom = 6.dp))
            val today = LocalDate.now()
            FlowRow(
                modifier = Modifier.padding(start = 44.dp, end = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(onClick = { onMove("today", today.toString()) }, label = { Text("Сегодня") })
                AssistChip(onClick = { onMove("tomorrow", today.plusDays(1).toString()) }, label = { Text("Завтра") })
                AssistChip(onClick = { onMove("week", today.plusDays(7).toString()) }, label = { Text("+неделя") })
                AssistChip(onClick = { onMove("none", null) }, label = { Text("Без срока") })
                Box {
                    AssistChip(onClick = { sphereMenu = true }, label = { Text("Сфера") })
                    DropdownMenu(expanded = sphereMenu, onDismissRequest = { sphereMenu = false }) {
                        for (l in labels) DropdownMenuItem(text = { Text(l) }, onClick = { sphereMenu = false; onSphere(l) })
                    }
                }
                AssistChip(onClick = onDelete, label = { Text("Удалить") })
            }
        }
        HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = Color(0x14000000))
    }
}

// «пн, 14 декабря» — для строки над списком.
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

// --- Идеи -----------------------------------------------------------------------

@Composable
fun IdeasScreen(resumeTick: Int, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val api = remember { Api(context) }
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Idea>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            try {
                list = api.ideas()
                error = null
            } catch (e: Exception) {
                if (Outbox.isOffline(e)) {
                    list = api.cachedIdeas()
                    error = "Нет сети — показан сохранённый список"
                } else error = e.message
            }
        }
    }
    LaunchedEffect(resumeTick) { reload() }

    IdeasContent(
        list = list,
        query = query,
        onQuery = { query = it },
        error = error,
        onArchive = { idea ->
            scope.launch {
                try {
                    api.archiveIdea(idea.id)
                    Usage.log(context, "idea.archive")
                    reload()
                } catch (e: Exception) {
                    snackbar.showSnackbar(e.message ?: "Не получилось")
                }
            }
        }
    )
}

@Composable
fun IdeasContent(list: List<Idea>, query: String, onQuery: (String) -> Unit, error: String?, onArchive: (Idea) -> Unit) {
    val shown = if (query.isBlank()) list else list.filter { it.text.contains(query, ignoreCase = true) || it.label.contains(query, ignoreCase = true) }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Поиск по идеям") }, singleLine = true)
            error?.let { Text("⚠ $it", color = MaterialTheme.colorScheme.error) }
        }
        val bySphere = shown.groupBy { it.sphere }
        for ((sphere, ideas) in bySphere) {
            item(key = "s-$sphere") { Text(sphere.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp)) }
            items(ideas, key = { "i-${it.id}" }) { idea ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(4.dp).height(24.dp).background(SphereColors.of(idea.sphere, null), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(idea.text)
                        idea.tag?.let { Text("#$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                    }
                    TextButton(onClick = { onArchive(idea) }) { Text("В архив") }
                }
            }
        }
        if (shown.isEmpty() && error == null) item { Text("Идей нет. Запишите на экране «Сейчас»: «идея: …»", color = MaterialTheme.colorScheme.secondary) }
    }
}

// --- Настройки и жалоба ---------------------------------------------------------------

@Composable
fun SettingsScreen(onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(Prefs.serverUrl(context)) }
    var token by remember { mutableStateOf(Prefs.token(context)) }
    var certPassword by remember { mutableStateOf("") }
    var certBytes by remember { mutableStateOf<ByteArray?>(null) }
    var certName by remember { mutableStateOf(Tls.subject(context)) }
    var status by remember { mutableStateOf<String?>(null) }
    // Токен — из текстового файла (dela-token.txt с сервера): 64 знака руками не набрать.
    val pickToken = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val t = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
                ?.lineSequence()?.map { it.trim().removePrefix("APP_TOKEN=") }?.firstOrNull { it.isNotEmpty() }
            if (t != null && t.length >= 32 && t.none { it.isWhitespace() }) {
                token = t
                status = "Токен загружен из файла"
            } else status = "В файле нет токена"
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            certBytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            status = if (certBytes == null) "Не удалось прочитать файл" else "Файл выбран — введите пароль и нажмите «Сохранить»"
        }
    }

    SettingsContent(
        url = url, onUrl = { url = it },
        token = token, onToken = { token = it }, onPickToken = { pickToken.launch(arrayOf("text/plain", "*/*")) },
        certName = certName, certPicked = certBytes != null,
        certPassword = certPassword, onCertPassword = { certPassword = it },
        onPickCert = { pick.launch(arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")) },
        status = status,
        version = BuildInfo.version(context),
        onSave = save@{
            val bytes = certBytes
            if (bytes != null) {
                val err = Tls.import(context, bytes, certPassword)
                if (err != null) {
                    status = err
                    Usage.log(context, "settings.cert", "ok" to false)
                    return@save
                }
                certBytes = null
                certPassword = ""
                certName = Tls.subject(context)
                Usage.log(context, "settings.cert", "ok" to true)
            }
            Prefs.save(context, url, token)
            scope.launch {
                status = try {
                    Api(context).now()
                    Api(context).spheres()
                    RefreshWorker.refreshNow(context)
                    Usage.log(context, "settings.saved", "ok" to true)
                    onSaved()
                    "Подключено ✓"
                } catch (e: Exception) {
                    Usage.log(context, "settings.saved", "ok" to false)
                    "Не подключилось: ${e.message}"
                }
            }
        }
    )
}

@Composable
fun SettingsContent(
    url: String, onUrl: (String) -> Unit,
    token: String, onToken: (String) -> Unit, onPickToken: () -> Unit,
    certName: String?, certPicked: Boolean,
    certPassword: String, onCertPassword: (String) -> Unit,
    onPickCert: () -> Unit,
    status: String?,
    version: String,
    onSave: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Сервер", style = MaterialTheme.typography.titleMedium) }
        item { OutlinedTextField(value = url, onValueChange = onUrl, label = { Text("Адрес: https://IP-сервера") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item {
            OutlinedTextField(
                value = token, onValueChange = onToken, label = { Text("Токен приложения") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
            )
        }
        item { OutlinedButton(onClick = onPickToken) { Text("Токен из файла") } }
        item { Text("Сертификат телефона", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        item {
            Text(
                when {
                    certPicked -> "Выбран новый файл"
                    certName != null -> "Загружен ✓ ($certName)"
                    else -> "Не загружен. Нужен файл phone.p12 с сервера и его пароль."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (certName == null && !certPicked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )
        }
        item { OutlinedButton(onClick = onPickCert) { Text(if (certName != null) "Заменить файл" else "Выбрать файл") } }
        if (certPicked) item {
            OutlinedTextField(value = certPassword, onValueChange = onCertPassword, label = { Text("Пароль сертификата") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        }
        item { Button(onClick = onSave, modifier = Modifier.padding(top = 8.dp)) { Text("Сохранить и проверить") } }
        status?.let { item { Text(it) } }
        item { HorizontalDivider() }
        item { Text("Версия $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
    }
}

@Composable
fun FeedbackDialog(screen: String, snackbar: SnackbarHostState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Что неудобно?") },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("Одной строкой, как есть") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                val t = text.trim()
                onClose()
                scope.launch {
                    try {
                        Api(context).feedback(t, screen)
                        Usage.log(context, "feedback.sent", "screen" to screen)
                        snackbar.showSnackbar("Спасибо, учту")
                    } catch (e: Exception) {
                        if (Outbox.isOffline(e)) {
                            Outbox.addFeedback(context, t, screen)
                            Usage.log(context, "feedback.queued", "screen" to screen)
                            snackbar.showSnackbar("Сохранил — отправлю, когда появится сеть")
                        } else snackbar.showSnackbar(e.message ?: "Не отправилось")
                    }
                }
            }) { Text("Отправить") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } }
    )
}
