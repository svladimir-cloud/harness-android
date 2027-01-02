@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package ru.harness.dela

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import ru.harness.dela.widget.RefreshWorker

class MainActivity : ComponentActivity() {
    // Каждый возврат в приложение — свежие данные.
    private val resumes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SphereColors.load(this)
        setContent {
            DelaTheme {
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

// Вкладки: 0 — «Сейчас», 1 — «Запись» (чат), 2 — «Идеи», 3 — «Настройки», 4 — «День» (в меню — вторым).
@Composable
fun AppRoot(resumeTick: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(if (Prefs.configured(context)) 0 else 3) }
    var feedbackOpen by remember { mutableStateOf(false) }
    // Запись на «Сейчас» и «Идеях» видна после возврата на них.
    var reloadTick by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val capture = remember { CaptureController() }
    val actions = remember { ChatActions(context) }
    val screen = listOf("now", "chat", "ideas", "settings", "day")[tab]
    var labels by remember { mutableStateOf(sphereLabels(Api(context))) }

    LaunchedEffect(tab) { Usage.log(context, "screen.$screen") }
    LaunchedEffect(resumeTick) {
        ChatLog.load(context)
        runCatching { Api(context).spheres() }
        labels = sphereLabels(Api(context))
    }
    // После первой настройки сфер ещё нет — подтянуть при смене вкладки.
    var prevTab by remember { mutableIntStateOf(tab) }
    LaunchedEffect(tab) {
        // Ушли с «Записи» — перечитать «Сейчас» и «Идеи» (не при первом показе).
        if (prevTab == 1 && tab != 1) reloadTick += 1
        prevTab = tab
        if (labels.isEmpty()) {
            runCatching { Api(context).spheres() }
            labels = sphereLabels(Api(context))
        }
    }
    val listen = rememberVoiceInput(capture, "app")
    // Таймер «Одного дела» — на любой вкладке. Приложение было закрыто и время давно вышло — молча.
    LaunchedEffect(FocusState.timerEnd) {
        val end = FocusState.timerEnd
        if (end <= 0) return@LaunchedEffect
        kotlinx.coroutines.delay((end - System.currentTimeMillis()).coerceAtLeast(0))
        val late = System.currentTimeMillis() - end
        Usage.log(context, "day.timer_end")
        if (late < 120_000) scope.launch { snackbar.showSnackbar("15 минут прошло") }
        FocusState.timerEnd = 0
    }

    AppFrame(
        tab = tab, onTab = { tab = it }, snackbar = snackbar,
        fab = {
            if (tab == 0 || tab == 2 || tab == 4) CaptureFab {
                // С «Идей» — запись идеей, с «Сейчас» — пусть решит сервер.
                if (capture.text.isBlank() && capture.question == null) capture.idea = tab == 2
                Usage.log(context, "capture.open", "source" to "app")
                tab = 1
                capture.focusTick += 1
            }
        }
    ) {
        val onFeedback = { feedbackOpen = true }
        when (tab) {
            0 -> NowScreen(resumeTick + reloadTick, snackbar, labels, onFeedback)
            1 -> ChatScreen(
                ChatLog.entries, capture, Prefs.recentSpheres(context), labels, onFeedback,
                onSend = { scope.launch { capture.send(context, "app") } },
                onAction = { e, a -> scope.launch { actions.apply(e, a)?.let { snackbar.showSnackbar(it) } } },
                onMic = listen
            )
            2 -> IdeasScreen(resumeTick + reloadTick, snackbar, onFeedback)
            4 -> NowScreen(resumeTick + reloadTick, snackbar, labels, onFeedback, dayMode = true)
            else -> SettingsScreen(onSaved = { tab = 0 }, onFeedback = onFeedback)
        }
    }

    if (feedbackOpen) FeedbackDialog(screen, snackbar) { feedbackOpen = false }
}

// Вкладка «Запись»: чат на весь экран. Без сети и Prefs — для скриншотов.
@Composable
fun ChatScreen(
    entries: List<ChatEntry>, ctl: CaptureController, recent: List<String>, labels: List<String>, onFeedback: (() -> Unit)?,
    onSend: () -> Unit, onAction: (ChatEntry, ChatActions.Action) -> Unit, onMic: (() -> Unit)?,
    openEditor: Pair<String, CardEditor>? = null,
    openContext: String? = null
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        ScreenHeader("Запись", fullDate(java.time.LocalDate.now().toString()), onFeedback)
        ChatContent(
            entries, ctl, recent, labels, onSend, onAction,
            modifier = Modifier.weight(1f).imePadding().padding(bottom = 16.dp),
            onMic = onMic, openEditor = openEditor, openContext = openContext
        )
    }
}

// --- «Сейчас» -----------------------------------------------------------------

@Composable
fun NowScreen(resumeTick: Int, snackbar: SnackbarHostState, labels: List<String>, onFeedback: () -> Unit, dayMode: Boolean = false) {
    val context = LocalContext.current
    val api = remember { Api(context) }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(Prefs.cachedNow(context)?.let { runCatching { NowData.parse(it) }.getOrNull() }) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(Outbox.pendingCaptures(context)) }
    var open by remember { mutableStateOf<Pair<Task, String>?>(null) }
    // «Разбить на шаги» из «Одного дела»: лист открывается и сразу спрашивает модель.
    var askAfterOpen by remember { mutableStateOf<Int?>(null) }
    // «День»: выбранный день и его календарь (события, повторения, сделанное).
    var day by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var cal by remember { mutableStateOf<DayCal?>(null) }
    var calError by remember { mutableStateOf<String?>(null) }
    var calLoading by remember { mutableStateOf(false) }
    // Запросы дней — общие: вкладка, возврат в приложение и подгрузка соседей ждут один и тот же
    // запрос, а не пропускают его; отмена ждущего (сменили день) запрос не отменяет.
    // Ошибка — внутри Result: упавший async иначе отменил бы весь scope экрана.
    val dayReq = remember { mutableMapOf<String, kotlinx.coroutines.Deferred<Result<DayCal>>>() }
    fun dayRequest(d: String): kotlinx.coroutines.Deferred<Result<DayCal>> =
        dayReq.getOrPut(d) { scope.async { try { runCatching { api.day(d) } } finally { dayReq.remove(d) } } }

    suspend fun loadDay() {
        if (!dayMode) return
        val d = day
        calLoading = true
        val ok = try {
            val r = dayRequest(d).await().getOrThrow()
            if (d == day) { cal = r; calError = if (r.loaded) null else "Календарь ещё не загружен на сервере — видны только дела" }
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (d == day) calError = when {
                !Outbox.isOffline(e) -> e.message ?: "Календарь не загрузился"
                cal != null -> "Нет сети — показан сохранённый календарь"
                else -> "Нет сети — календарь не обновился"
            }
            false
        } finally {
            if (d == day) calLoading = false
        }
        // Соседние дни — заранее, в кэш, в фоне (не задерживая «Сейчас»).
        if (ok) for (n in listOf(1L, -1L)) {
            val nd = java.time.LocalDate.parse(d).plusDays(n).toString()
            if (api.cachedDay(nd) == null) dayRequest(nd)
        }
    }

    // План дня: день на экране, в «Одном деле» — всегда сегодня. Меняется только с сетью (время
    // подбирает сервер); отметки дел и шагов — обычным путём, с очередью.
    var plan by remember { mutableStateOf<DayPlan?>(null) }
    var planError by remember { mutableStateOf<String?>(null) }
    // Сообщение об ошибке — и в открытом листе: снизу экрана его за листом не видно.
    var planNote by remember { mutableStateOf<String?>(null) }
    var planWrites by remember { mutableIntStateOf(0) }
    val planBusy = planWrites > 0
    // Ответ на загрузку, начатую до правки, саму правку не затирает.
    var planGen by remember { mutableIntStateOf(0) }
    // Правки дел, которые сейчас уходят на сервер: ответ о плане мог посчитаться до них.
    val inflight = remember { mutableListOf<Pair<Int, JSONObject>>() }
    // Правки плана — по очереди; «Отменить» — только у последней.
    val planLock = remember { kotlinx.coroutines.sync.Mutex() }
    var planSnack by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var planAt by remember { mutableStateOf(0L) }
    fun planText(e: Exception) = when {
        e is ApiException && e.status == 404 -> "План дня: нужно обновить сервер"
        Outbox.isOffline(e) -> "Нет сети — план можно менять только с сетью"
        else -> e.message?.replaceFirstChar { it.uppercase() } ?: "План не загрузился"
    }
    fun showPlan(p: DayPlan) {
        if (p.date != day) return
        plan = inflight.fold(p) { a, (id, body) -> a.edited(id, body) }
        planAt = System.currentTimeMillis()
    }
    suspend fun loadPlan() {
        if (!dayMode) return
        val d = day
        val gen = planGen
        try {
            val p = api.plan(d)
            if (gen == planGen) { showPlan(p); if (d == day) planError = null }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Без сети о ней говорит строка календаря; здесь — только отказ сервера.
            if (d == day) planError = if (Outbox.isOffline(e)) null else planText(e)
        }
    }
    fun planAct(name: String, bodies: List<JSONObject>, message: (DayPlan) -> String) {
        val d = day
        planWrites++
        planNote = null
        planSnack?.cancel()
        scope.launch {
            var before: DayPlan? = null
            var after: DayPlan? = null
            var failed: Exception? = null
            planLock.lock()
            try {
                planGen++
                // Для отмены нужен день, каким он был на сервере сейчас, а не в кэше телефона.
                before = plan?.takeIf { it.date == d && System.currentTimeMillis() - planAt < 30_000 } ?: api.plan(d)
                for (b in bodies) { after = api.planPost(b.put("date", d)); showPlan(after) }
                FocusState.order = emptyList()
                Usage.log(context, name)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = e
            } finally {
                planGen++
                planWrites--
                planLock.unlock()
            }
            failed?.let { planNote = planText(it); loadPlan() }
            // Началась следующая правка — сообщение и отмена будут у неё.
            if (planWrites > 0) return@launch
            val text = failed?.let { planText(it) } ?: message(after ?: return@launch)
            planSnack?.cancel()
            planSnack = scope.launch {
                val undo = before?.snapshot()?.takeIf { failed == null }
                val r = snackbar.showSnackbar(text, actionLabel = if (undo != null) "Отменить" else null, duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed && undo != null) scope.launch {
                    planLock.lock()
                    try {
                        planGen++
                        showPlan(api.planPut(undo))
                        Usage.log(context, "$name.undo")
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        scope.launch { snackbar.showSnackbar(planText(e)) }
                    } finally {
                        planGen++
                        planLock.unlock()
                    }
                }
            }
        }
    }
    fun planBody(task: Int, step: Int?): JSONObject = JSONObject().put("task", task).put("step", step ?: JSONObject.NULL)
    fun planSaid(task: Int, step: Int?): (DayPlan) -> String = { p -> p.find(task, step)?.let { "${it.title} — ${it.time ?: "без времени"}" } ?: "Готово" }

    // quiet — обновить в фоне, без индикатора (после действия список уже поправлен на месте).
    suspend fun load(quiet: Boolean = false) {
        // Календарь и план — одновременно: план не ждёт календаря.
        kotlinx.coroutines.coroutineScope { launch { loadPlan() }; loadDay() }
        if (!quiet) loading = true
        val started = System.currentTimeMillis()
        try {
            data = api.now()
            // Свежий /now уже в кэше — виджет перерисовываем сразу, а не ждём фоновое обновление
            // (его система откладывает в режиме экономии на часы).
            RefreshWorker.refreshWidget(context)
            pending = Outbox.pendingCaptures(context)
            error = null
            Usage.log(context, "now.loaded", "ms" to (System.currentTimeMillis() - started))
        } catch (e: Exception) {
            // Без сети — последний сохранённый список (с правками из очереди).
            Prefs.cachedNow(context)?.let { c -> runCatching { NowData.parse(c) }.getOrNull()?.let { data = it } }
            error = if (Outbox.isOffline(e)) "Нет сети — показан сохранённый список, записи отправлю позже" else (e.message ?: "Не получилось обновить")
        } finally {
            loading = false
        }
    }

    fun reload(quiet: Boolean = false) {
        pending = Outbox.pendingCaptures(context)
        if (Outbox.all(context).isNotEmpty()) SyncWorker.kick(context)
        scope.launch { load(quiet) }
    }

    // Смотрели «сегодня», и наступил новый день — переходим на него, иначе дела брались бы на вчера.
    var knownToday by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    fun rollDay() {
        val t = java.time.LocalDate.now().toString()
        if (t == knownToday) return
        if (day == knownToday) day = t
        knownToday = t
    }
    // Возврат в приложение: сохранённый список уже на экране — обновляем без индикатора.
    LaunchedEffect(resumeTick) { rollDay(); reload(quiet = data != null) }

    // Действие с делом → сервер; без сети — в очередь и сразу на экран и в виджет.
    // after — сообщение по ответу сервера и свежему списку (null — обычное message).
    fun act(name: String, t: Task, body: JSONObject, undoBody: JSONObject?, message: String?, onSettled: (() -> Unit)? = null, after: ((Task, NowData?) -> String?)? = null) {
        // Сразу на экран и в виджет (правка сохранённого списка, как без сети), сервер — следом.
        // «Это и следующие» / «все повторения» на месте не посчитать — их ждём от сервера.
        plan = plan?.edited(t.id, body)
        val sending = t.id to body
        inflight += sending
        val original = Prefs.cachedNow(context)
        if (original != null && !body.has("scope")) {
            val edited = LocalEdit.apply(original, t.id, body)
            Prefs.cacheNow(context, edited)
            data = NowData.parse(edited)
            RefreshWorker.refreshWidget(context)
        }
        scope.launch {
            var patched = false
            // onSettled — ровно один раз, иначе повторный вызов снял бы метку у более новой правки.
            var settled = false
            fun settle() { if (!settled) { settled = true; onSettled?.invoke() } }
            try {
                val res = api.patchRaw(t.id, body)
                patched = true
                inflight -= sending
                planGen++
                if (body.has("steps")) {
                    Outbox.dropSteps(context, t.id)
                    // Шаги с номерами сервера — сразу в кэш: если загрузка списка сорвётся, следующая
                    // правка не отправит шаги без номера ещё раз.
                    Prefs.cachedNow(context)?.let { c -> Prefs.cacheNow(context, LocalEdit.apply(c, t.id, stepsBody(res.steps))) }
                }
                Usage.log(context, name, "source" to "app")
                pending = Outbox.pendingCaptures(context)
                if (Outbox.all(context).isNotEmpty()) SyncWorker.kick(context)
                load(quiet = true)
                settle()
                RefreshWorker.refreshNow(context)
                val message = after?.invoke(res, data) ?: message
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
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Экран закрыли (другая вкладка) — правка уже ушла или уйдёт; список не откатываем.
                inflight -= sending
                settle()
                throw e
            } catch (e: Exception) {
                settle()
                inflight -= sending
                planGen++
                if (patched) {
                    // Сервер правку принял, не удалось потом (отмена и т. п.) — только свежий список.
                    reload(quiet = true)
                    snackbar.showSnackbar(e.message ?: "Не получилось")
                    return@launch
                }
                if (!Outbox.isOffline(e)) {
                    // Сервер отказал — вернуть список как был и сверить с сервером.
                    original?.let { Prefs.cacheNow(context, it); data = NowData.parse(it); RefreshWorker.refreshWidget(context) }
                    reload(quiet = true)
                    snackbar.showSnackbar(e.message ?: "Не получилось")
                    return@launch
                }
                val before = original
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
                        undoBody?.let { plan = plan?.edited(t.id, it) }
                        RefreshWorker.refreshWidget(context)
                        // Шаги: отменённый список мог заменить прежний неотправленный — вернуть прежний.
                        if (body.has("steps") && undoBody != null) Outbox.addPatch(context, t.id, undoBody)
                    } else if (undoBody != null) Outbox.addPatch(context, t.id, undoBody)
                    Usage.log(context, "$name.undo")
                }
            }
        }
    }

    // Шаги — весь список (сервер: PATCH {steps}); отмена возвращает прежний список.
    // Последний шаг сделан — предложить закрыть дело, само дело не закрывается.
    // Пока список шагов дела уходит на сервер, следующая правка ждёт: иначе шаг без номера ушёл бы
    // дважды, а списки могли бы прийти не по порядку. Без сети очередь сама оставляет последний список.
    var stepsBusy by remember { mutableStateOf(setOf<Int>()) }
    // «Разбить на шаги»: предложение модели для открытого дела (номер дела → состояние).
    var breakdown by remember { mutableStateOf<Pair<Int, Breakdown>?>(null) }
    // Номер запроса: ответ на старый запрос (лист закрыли и открыли снова) не показывается.
    var breakdownGen by remember { mutableIntStateOf(0) }
    fun askBreakdown(t: Task) {
        val gen = ++breakdownGen
        breakdown = t.id to Breakdown(loading = true)
        Usage.log(context, "task.breakdown")
        scope.launch {
            val b = try {
                val list = api.breakdown(t.id)
                if (list.isEmpty()) Breakdown(error = "Модель ничего не предложила — напишите шаги сами") else Breakdown(steps = list)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                val offline = Outbox.isOffline(e) && !(e is ApiException && e.status > 0)
                Breakdown(error = if (offline) "Нет сети — предложить шаги можно только с сетью" else (e.message?.replaceFirstChar { it.uppercase() } ?: "Не получилось"))
            }
            if (breakdownGen == gen && breakdown?.first == t.id) breakdown = t.id to b
        }
    }
    fun saveSteps(t: Task, list: List<Step>, name: String, msg: String?): Boolean {
        if (t.id in stepsBusy) { scope.launch { snackbar.showSnackbar("Секунду — сохраняю шаги") }; return false }
        // В очереди уже лежит список шагов этого дела (был без сети) — новый тоже в очередь: она
        // оставит последний, и шаги дела уходят на сервер одним путём, без задвоений.
        if (Outbox.hasSteps(context, t.id)) {
            Outbox.addPatch(context, t.id, stepsBody(list))
            plan = plan?.edited(t.id, stepsBody(list))
            Prefs.cachedNow(context)?.let { c -> LocalEdit.apply(c, t.id, stepsBody(list)).also { Prefs.cacheNow(context, it); data = NowData.parse(it) } }
            RefreshWorker.refreshWidget(context)
            Usage.log(context, name, "source" to "app", "queued" to true)
            scope.launch { snackbar.showSnackbar("${msg ?: "Сохранено"} · отправлю вместе с прежними правками") }
            return true
        }
        val allDone = name == "task.step_done" && list.isNotEmpty() && list.none { !it.done } && t.steps.any { !it.done }
        stepsBusy = stepsBusy + t.id
        act(name, t, stepsBody(list), stepsBody(t.steps), if (allDone) null else msg,
            after = { _, _ ->
                // Закрыть дело предлагаем, когда сервер принял последний шаг.
                if (allDone) scope.launch {
                    val r = snackbar.showSnackbar("Все шаги сделаны: ${t.title}", actionLabel = "Закрыть дело", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) act("task.done", t, JSONObject().put("status", "done"), JSONObject().put("status", "open"), "Готово: ${t.title}")
                }
                null
            },
            onSettled = { stepsBusy = stepsBusy - t.id })
        return true
    }

    // Повторяющееся дело: сначала спросить, к чему применить (как в Google Календаре).
    var openEvent by remember { mutableStateOf<Event?>(null) }
    // Мероприятие: правка (только основной календарь), дела к нему. Ответ сервера — в лист сразу,
    // затем свежий список и день.
    fun eventChanged(ev: Event) { if (openEvent?.id == ev.id) openEvent = ev; reload(true); scope.launch { loadDay() } }
    fun eventEdit(e: Event, body: Map<String, Any>, msg: String) {
        val id = e.id ?: return
        if (body.isEmpty()) { scope.launch { snackbar.showSnackbar(msg) }; return }
        scope.launch {
            try {
                val r = api.editEvent(id, JSONObject(body))
                Usage.log(context, "event.edit", "fields" to body.keys.filter { it != "notesBase" }.sorted().joinToString(","))
                eventChanged(r.copy(tasks = if (r.tasks.isEmpty()) e.tasks else r.tasks))
                snackbar.showSnackbar(msg)
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) {
                snackbar.showSnackbar(if (Outbox.isOffline(x)) "Нет сети — мероприятие не изменено" else (x.message ?: "Не получилось").replaceFirstChar { it.uppercase() })
            }
        }
    }
    fun eventAttach(e: Event, t: Task) {
        val id = e.id ?: return
        scope.launch {
            try {
                api.attach(t.id, id); Usage.log(context, "task.attach", "via" to "sheet")
                eventChanged(e.copy(tasks = e.tasks + EventTask(t.id, t.title, t.sphere, t.sub)))
                val r = snackbar.showSnackbar("К мероприятию: ${t.title}", actionLabel = "Отменить", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) runCatching {
                    api.patchRaw(t.id, JSONObject().put("event", JSONObject.NULL).put("due", t.due ?: JSONObject.NULL).put("time", t.time ?: JSONObject.NULL))
                    eventChanged(e)
                }.onFailure { snackbar.showSnackbar("Не получилось отменить") }
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) {
                snackbar.showSnackbar(if (Outbox.isOffline(x)) "Нет сети — дело не прикреплено" else (x.message ?: "Не получилось").replaceFirstChar { it.uppercase() })
            }
        }
    }
    fun eventDetach(e: Event, t: EventTask) {
        val id = e.id ?: return
        scope.launch {
            try {
                api.attach(t.id, null); Usage.log(context, "task.detach")
                eventChanged(e.copy(tasks = e.tasks.filter { it.id != t.id }))
                val r = snackbar.showSnackbar("Дело откреплено", actionLabel = "Отменить", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) runCatching { api.attach(t.id, id); eventChanged(e) }.onFailure { snackbar.showSnackbar("Не получилось отменить") }
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) {
                snackbar.showSnackbar(if (Outbox.isOffline(x)) "Нет сети — дело не откреплено" else (x.message ?: "Не получилось").replaceFirstChar { it.uppercase() })
            }
        }
    }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var scopeAsk by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
    fun withScope(t: Task, kind: String, ask: Boolean, go: (String) -> Unit) {
        if (t.repeat != null && ask) scopeAsk = kind to go else go("one")
    }
    fun moveTo(t: Task, due: String?, time: String?) {
        val where = "${due?.let { ruDate(it) } ?: "без срока"}${time?.let { ", $it" } ?: ""}"
        val body = JSONObject().put("due", due ?: JSONObject.NULL).put("time", time ?: JSONObject.NULL)
        withScope(t, "move", due != null) { s ->
            if (s == "following") act("task.move", t, body.put("scope", s), null, "Перенесено это и следующие: $where")
            else act("task.move", t, body, JSONObject().put("due", t.due ?: JSONObject.NULL).put("time", t.time ?: JSONObject.NULL), "Перенесено: $where")
        }
    }

    // «Сделано»: список сделанного (GET /tasks?status=done), как в вебе.
    var doneOpen by remember { mutableStateOf(false) }
    var doneList by remember { mutableStateOf<List<Task>?>(null) }
    var doneError by remember { mutableStateOf<String?>(null) }
    suspend fun loadDone() {
        try { doneList = api.doneTasks(); doneError = null }
        catch (e: Exception) { doneError = if (Outbox.isOffline(e)) "Нет сети — список сделанного не загрузился" else (e.message ?: "Не загрузилось") }
    }
    // Свой порядок сфер на «Сейчас» — в обычных настройках телефона, экран получает его снаружи.
    val groupPrefs = remember { Prefs.plain(context) }
    fun ownOrder(): List<String> = runCatching { JSONArray(groupPrefs.getString("sphere_order", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    var sphereOrder by remember { mutableStateOf(ownOrder()) }

    val actions = NowActions(
        onRefresh = { reload(); Usage.log(context, "now.refresh") },
        onTile = { opened -> Usage.log(context, "now.tile", "open" to opened) },
        // У повтора следующее дело обычно через неделю или месяц, вне «Сегодня» — говорим, где оно.
        onDone = { t ->
            // У дела с шагами кружок отмечает текущий шаг.
            val step = t.step
            if (step != null) {
                val list = t.withCurrentStepDone()
                saveSteps(t, list, "task.step_done", list.firstOrNull { !it.done }?.let { "Шаг сделан. Дальше: ${it.title}" } ?: "Шаг сделан")
            } else act("task.done", t, JSONObject().put("status", "done"), JSONObject().put("status", "open"), "Готово: ${t.title}") { _, d ->
                t.series?.let { s -> d?.let { nextInSeries(it, s, t.id) } }?.let { n -> "Готово. Следующее — ${ruDate(n.due!!)}, в «${n.label}»" }
            }
        },
        onMove = { t, group, to, due ->
            Usage.log(context, "task.move_to", "to" to to, "group" to group)
            // Отмена переноса возвращает прежние дату и время.
            moveTo(t, due, null)
        },
        onSphere = { t, label ->
            Prefs.rememberSphere(context, label)
            act("task.sphere_fix", t, JSONObject().put("sphere", label), null, "Сфера: $label")
        },
        onDelete = { t ->
            withScope(t, "delete", true) { s ->
                if (s == "one") act("task.delete", t, JSONObject().put("status", "deleted"), JSONObject().put("status", "open"), "Удалено: ${t.title}")
                else act("task.delete", t, JSONObject().put("status", "deleted").put("scope", s), null,
                    if (s == "all") "Удалены все повторения: ${t.title}" else "Удалено это и следующие: ${t.title}")
            }
        },
        onOpen = { t, group -> open = t to group; Usage.log(context, "task.open", "group" to group) },
        onEvent = { e -> openEvent = e; Usage.log(context, "event.open") },
        onShowDone = {
            doneOpen = true; doneList = null; doneError = null
            scope.launch { loadDone() }
            Usage.log(context, "done.list")
        },
        onReorder = { visible ->
            // Остальное — по-прежнему порядком сервера.
            val o = (visible + sphereOrder).distinct()
            groupPrefs.edit().putString("sphere_order", JSONArray(o).toString()).apply()
            sphereOrder = o
            Usage.log(context, "tasks.reorder")
        }
    )

    // Сохранённый день — сразу, свежий — когда придёт.
    LaunchedEffect(day) { if (dayMode) { cal = api.cachedDay(day); calError = null; plan = api.cachedPlan(day); planAt = 0; planError = null; planNote = null; launch { loadPlan() }; loadDay() } }
    if (dayMode) {
        val todayStr = java.time.LocalDate.now().toString()
        // Линия «сейчас» сдвигается раз в минуту и на открытом экране.
        var nowMin by remember { mutableIntStateOf(java.time.LocalTime.now().let { it.hour * 60 + it.minute }) }
        LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); rollDay(); nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute } } }
        var pickOpen by remember { mutableStateOf(false) }
        var itemKey by remember { mutableStateOf<String?>(null) }
        // Дело из плана — свежее: шаги и отметки те же, что в списке дел.
        fun live(t: Task): Task = data?.groups?.flatMap { it.items }?.find { it.id == t.id } ?: t
        fun planDone(i: PlanItem) {
            val s = i.step
            val t = live(i.task)
            Usage.log(context, "day.done", "step" to (s != null))
            if (s != null && i.task.status != "done") {
                saveSteps(t, t.steps.map { if (it.id == s.id) it.copy(status = if (it.done) "open" else "done") else it }, "task.step_done", if (s.done) "Шаг снова не сделан" else "Шаг сделан")
            } else if (i.task.status == "done") act("task.reopen", t, JSONObject().put("status", "open"), JSONObject().put("status", "done"), "Вернул в дела: ${t.title}")
            else actions.onDone(t.copy(step = null))
        }
        val shownPlan = plan?.takeIf { it.date == day }
        if (FocusState.open) {
            // Раз в секунду: отсчёт и «ещё 25 мин». Наступил новый день — план уже за него.
            var now by remember { mutableStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    now = System.currentTimeMillis()
                    java.time.LocalDate.now().toString().let { if (day != it) day = it }
                    kotlinx.coroutines.delay(1000)
                }
            }
            FocusContent(
                shownPlan, planError ?: calError, now, FocusState.timerEnd, FocusState.order, FocusState.skippedEvent,
                FocusActions(
                    onDay = { FocusState.open = false }, onPick = { planNote = null; pickOpen = true; Usage.log(context, "day.pick") },
                    // «Готово» — текущий шаг, а у дела без шагов — само дело.
                    onOk = { i -> FocusState.timerEnd = 0; if (i.step == null && live(i.task).step != null) actions.onDone(live(i.task)) else planDone(i) },
                    // В строке виден текущий шаг — кружок отмечает его, как на «Сейчас».
                    onItemDone = { i -> if (!i.done && i.step == null && live(i.task).step != null) actions.onDone(live(i.task)) else planDone(i) }, onItem = { planNote = null; itemKey = it.key },
                    onTimer = { FocusState.timerEnd = if (FocusState.timerEnd > System.currentTimeMillis()) 0 else System.currentTimeMillis() + FOCUS_MS; Usage.log(context, "day.timer", "on" to (FocusState.timerEnd > 0)) },
                    onOther = { shownPlan?.queue(FocusState.order)?.map { it.key }?.let { l -> if (l.isNotEmpty()) FocusState.order = l.drop(1) + l.first() }; FocusState.timerEnd = 0; Usage.log(context, "day.other") },
                    onBreakdown = { t -> open = live(t) to "day"; askAfterOpen = t.id },
                    onSteps = { t, list, name, msg -> saveSteps(live(t), list, name, msg) },
                    onSkipEvent = { e -> FocusState.skippedEvent = eventKey(e); Usage.log(context, "day.event_skip") },
                    onShowEvent = { FocusState.skippedEvent = null },
                    onEvent = { e -> openEvent = e; Usage.log(context, "event.open") }
                ),
                onFeedback
            )
        } else DayContent(
            plan = shownPlan,
            onPick = { planNote = null; pickOpen = true; Usage.log(context, "day.pick") },
            onLeft = { shownPlan?.left?.let { l -> planAct("day.plan_left", l.map { planBody(it.task.id, it.step?.id) }) { "Взято на сегодня" } } },
            onFocus = { FocusState.open = true; day = todayStr; Usage.log(context, "day.focus") },
            onPlanItem = { planNote = null; itemKey = it.key }, onPlanDone = { planDone(it) },
            onPlanMove = { i, m -> planAct("day.plan_move", listOf(planBody(i.task.id, i.step?.id).put("time", planTime(m))), planSaid(i.task.id, i.step?.id)) },
            day = day, today = todayStr,
            tasks = data?.groups?.flatMap { it.items }?.filter { it.due == day }.orEmpty(),
            cal = cal, error = planError ?: calError ?: error, nowMinutes = nowMin, refreshing = calLoading,
            onShift = { n -> day = java.time.LocalDate.parse(day).plusDays(n.toLong()).toString(); Usage.log(context, "day.shift", "by" to n) },
            onToday = { day = todayStr; Usage.log(context, "day.today") },
            onTask = { t -> open = t to "day"; Usage.log(context, "task.open", "group" to "day") },
            onDone = { t -> actions.onDone(t) },
            onEvent = { e -> openEvent = e; Usage.log(context, "event.open") },
            onFeedback = onFeedback
        )
        if (pickOpen) ModalBottomSheet(
            onDismissRequest = { pickOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                PickContent(data?.groups?.flatMap { it.items }.orEmpty(), shownPlan, planBusy, { t, s ->
                    planAct("day.plan", listOf(planBody(t.id, s?.id)), planSaid(t.id, s?.id))
                }, planNote ?: if (shownPlan == null) planError else null)
            }
        }
        val item = itemKey?.let { k -> shownPlan?.items?.find { it.key == k } }
        if (itemKey != null && item == null) LaunchedEffect(itemKey) { itemKey = null }
        if (item != null) ModalBottomSheet(onDismissRequest = { itemKey = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                val said = planSaid(item.task.id, item.step?.id)
                PlanItemSheet(
                    item, planBusy, error = planNote,
                    onTime = { v -> planAct("day.plan_time", listOf(planBody(item.task.id, item.step?.id).put("time", v ?: JSONObject.NULL)), said) },
                    onLen = { n -> planAct("day.plan_len", listOf(planBody(item.task.id, item.step?.id).put("len", n))) { "${item.title} — ${durText(n)}" } },
                    onRemove = { itemKey = null; planAct("day.plan_remove", listOf(planBody(item.task.id, item.step?.id).put("remove", true))) { "Убрано из дня: ${item.title}" } },
                    onDone = { itemKey = null; planDone(item) },
                    onOpen = if (item.task.status == "done") null else ({ itemKey = null; open = live(item.task) to "day"; Usage.log(context, "task.open", "group" to "plan") })
                )
            }
        }
    } else NowContent(
        data = data, loading = loading, error = error, actions = actions, onFeedback = onFeedback, pending = pending,
        openGroups = remember { groupPrefs.getStringSet("open_groups", null)?.toSet() ?: setOf("today") },
        onGroup = { key, isOpen ->
            val cur = groupPrefs.getStringSet("open_groups", null)?.toSet() ?: setOf("today")
            groupPrefs.edit().putStringSet("open_groups", if (isOpen) cur + key else cur - key).apply()
            Usage.log(context, "group.toggle", "group" to key, "open" to isOpen)
        },
        sphereOrder = sphereOrder, labels = labels
    )

    if (doneOpen) {
        ModalBottomSheet(
            onDismissRequest = { doneOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                DoneSheetContent(doneList, doneError, data?.today ?: java.time.LocalDate.now().toString()) { t ->
                    doneOpen = false
                    act("task.reopen", t, JSONObject().put("status", "open"), JSONObject().put("status", "done"), "Вернул в дела: ${t.title}")
                }
            }
        }
    }

    openEvent?.let { e ->
        ModalBottomSheet(
            onDismissRequest = { openEvent = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                val openTasks = data?.groups?.flatMap { it.items }.orEmpty()
                EventSheetContent(
                    e, { u -> uriHandler.openUri(u) }, Prefs.recentSpheres(context), labels,
                    candidates = openTasks.filter { it.series == null && it.event == null && e.tasks.none { x -> x.id == it.id } }.distinctBy { it.id },
                    onEdit = { body, msg -> eventEdit(e, body, msg) },
                    onAttach = { t -> eventAttach(e, t) },
                    onDetach = { t -> eventDetach(e, t) },
                    onOpenTask = { id -> openTasks.find { it.id == id }?.let { t -> openEvent = null; open = t to "event" } ?: scope.launch { snackbar.showSnackbar("Дело не в списке — обновите") } }
                )
            }
        }
    }

    scopeAsk?.let { (kind, go) -> ScopeDialog(kind) { s -> scopeAsk = null; s?.let(go) } }

    open?.let { (snap, group) ->
        // Лист показывает свежее дело из списка: после правки шагов он обновляется на месте.
        // Дела в списке больше нет (закрыто, удалено) — лист закрывается.
        val live = data?.groups?.flatMap { it.items }?.find { it.id == snap.id }
        if (live == null && data != null) LaunchedEffect(snap.id) { open = null }
        // Другое дело или лист закрыт любым путём — предложение модели не переносится.
        LaunchedEffect(snap.id) {
            breakdown = null; breakdownGen++
            if (askAfterOpen == snap.id) askBreakdown(live ?: snap)
            askAfterOpen = null
        }
        val t = live ?: snap
        ModalBottomSheet(
            onDismissRequest = { open = null; breakdown = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                TaskSheetContent(
                    t, group, Prefs.recentSpheres(context), labels,
                    onDone = { open = null; actions.onDone(t.copy(step = null)) },
                    onSteps = { list, name, msg -> saveSteps(t, list, name, msg) },
                    breakdown = breakdown?.takeIf { it.first == t.id }?.second,
                    onBreakdown = { askBreakdown(t) },
                    onBreakdownClose = { breakdown = null; breakdownGen++ },
                    onPlan = if (!dayMode || t.waitUntil != null || plan?.find(t.id) != null) null else ({
                        open = null
                        planAct("day.plan", listOf(planBody(t.id, null)), planSaid(t.id, null))
                    }),
                    onMove = { to, due -> open = null; actions.onMove(t, group, to, due) },
                    onSphere = { l -> open = null; actions.onSphere(t, l) },
                    onDelete = { open = null; actions.onDelete(t) },
                    same = data?.let { d -> repeatsOf(d.groups.flatMap { it.items }).second[t.id] } ?: 0,
                    onDateTime = { due, time ->
                        open = null
                        moveTo(t, due, time)
                    },
                    onText = { title, notes ->
                        open = null
                        val body = JSONObject(); val undo = JSONObject()
                        title?.let { body.put("title", it); undo.put("title", t.title) }
                        notes?.let { body.put("notes", it); undo.put("notes", t.notes) }
                        if (body.length() > 0) act("task.text", t, body, undo, if (title != null) "Текст сохранён" else "Заметка сохранена")
                    },
                    onRepeat = { rule ->
                        open = null
                        act("task.repeat", t, JSONObject().put("repeat", rule ?: JSONObject.NULL), JSONObject().put("repeat", t.repeat ?: JSONObject.NULL),
                            rule?.let { "Повтор: ${repeatLabel(it)}" } ?: "Больше не повторяется") { res, _ ->
                            // Сервер без серий молча пропускает поле — говорим честно.
                            if (rule != null && res.repeat != rule) "Повтор не сохранился: сервер его ещё не умеет — нужно обновить сервер" else null
                        }
                    },
                    onToIdea = {
                        open = null
                        scope.launch {
                            try {
                                val idea = api.createIdea(t.title, t.sphere)
                                api.setStatus(t.id, "deleted")
                                Usage.log(context, "task.to_idea")
                                reload(); RefreshWorker.refreshNow(context)
                                val r = snackbar.showSnackbar("Теперь это идея", actionLabel = "Отменить", duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) {
                                    api.setStatus(t.id, "open"); api.patchIdea(idea.id, JSONObject().put("status", "deleted"))
                                    reload(); RefreshWorker.refreshNow(context)
                                }
                            } catch (e: Exception) {
                                snackbar.showSnackbar(if (Outbox.isOffline(e)) "Нет сети — попробуйте позже" else (e.message ?: "Не получилось"))
                            }
                        }
                    }
                )
            }
        }
    }
}

fun sphereLabels(api: Api): List<String> {
    val o = api.cachedSpheres() ?: return emptyList()
    val arr = o.optJSONArray("labels") ?: JSONArray()
    return (0 until arr.length()).map { arr.getString(it) }
}

// --- Идеи -----------------------------------------------------------------------

@Composable
fun IdeasScreen(resumeTick: Int, snackbar: SnackbarHostState, onFeedback: () -> Unit) {
    val context = LocalContext.current
    val api = remember { Api(context) }
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf(api.cachedIdeas()) }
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
    var openIdea by remember { mutableStateOf<Idea?>(null) }
    val labels = remember { sphereLabels(api) }

    // Правка идеи из листа: тот же запрос, что у карточки в «Записи».
    fun ideaAct(name: String, idea: Idea, body: JSONObject, message: String, undo: JSONObject? = null) {
        openIdea = null
        scope.launch {
            try {
                api.patchIdea(idea.id, body)
                Usage.log(context, name)
                reload()
                val r = snackbar.showSnackbar(message, actionLabel = if (undo != null) "Отменить" else null, duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed && undo != null) { api.patchIdea(idea.id, undo); reload() }
            } catch (e: Exception) {
                snackbar.showSnackbar(e.message ?: "Не получилось")
            }
        }
    }

    openIdea?.let { idea ->
        ModalBottomSheet(
            onDismissRequest = { openIdea = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                IdeaSheetContent(
                    idea, Prefs.recentSpheres(context), labels,
                    onText = { v -> ideaAct("idea.text", idea, JSONObject().put("text", v), "Текст сохранён", JSONObject().put("text", idea.text)) },
                    onSphere = { l -> Prefs.rememberSphere(context, l); ideaAct("idea.sphere", idea, JSONObject().put("sphere", l), "Сфера: $l") },
                    onArchive = { ideaAct("idea.archive", idea, JSONObject().put("status", "archived"), "В архиве: ${idea.text}", JSONObject().put("status", "open")) },
                    onToTask = {
                        openIdea = null
                        scope.launch {
                            try {
                                api.createTask(idea.text, idea.sphere)
                                api.patchIdea(idea.id, JSONObject().put("status", "deleted"))
                                Usage.log(context, "idea.to_task")
                                reload(); RefreshWorker.refreshNow(context)
                                snackbar.showSnackbar("Теперь это дело — срок поставьте в «Сейчас»")
                            } catch (e: Exception) {
                                snackbar.showSnackbar(e.message ?: "Не получилось")
                            }
                        }
                    }
                )
            }
        }
    }

    IdeasContent(
        onOpen = { openIdea = it; Usage.log(context, "idea.open") },
        list = list,
        query = query,
        onQuery = { query = it },
        error = error,
        onFeedback = onFeedback,
        onArchive = { idea ->
            scope.launch {
                try {
                    api.archiveIdea(idea.id)
                    Usage.log(context, "idea.archive")
                    reload()
                    snackbar.showSnackbar("В архиве: ${idea.text}")
                } catch (e: Exception) {
                    snackbar.showSnackbar(e.message ?: "Не получилось")
                }
            }
        }
    )
}

// Идеи: поиск, плитки сфер (фильтр), карточки по сферам.
@Composable
fun IdeasContent(
    list: List<Idea>, query: String, onQuery: (String) -> Unit, error: String?, onArchive: (Idea) -> Unit,
    onFeedback: (() -> Unit)? = null, initialSphere: String? = null, onOpen: (Idea) -> Unit = {}, initialTag: String? = null
) {
    var selected by remember { mutableStateOf(initialSphere) }
    var tagPicked by remember { mutableStateOf(initialTag) }
    val tagList = remember(list) { tagCounts(list, ::ideaTags) }
    val tag = tagPicked?.takeIf { t -> tagList.any { it.first == t } }
    // Метки больше нет ни у одной идеи — фильтр снимается, а не ждёт её возвращения.
    LaunchedEffect(tag, tagPicked) { if (tag == null && tagPicked != null) tagPicked = null }
    val qt = query.removePrefix("#")
    val searched = (if (query.isBlank()) list else list.filter { it.text.contains(query, ignoreCase = true) || it.label.contains(query, ignoreCase = true) || (qt.isNotBlank() && ideaTags(it).any { g -> g.contains(qt, ignoreCase = true) }) })
        .filter { tag == null || tag in ideaTags(it) }
    val bySphere = searched.groupBy { it.sphere }
    val tiles = query.isBlank() && tag == null && bySphere.size > 1
    // Фильтр по сфере — только пока видны плитки, которыми его можно снять.
    val active = selected?.takeIf { tiles && it in bySphere.keys }
    val shown = if (active == null) searched else searched.filter { it.sphere == active }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item(key = "header") {
            ScreenHeader("Идеи", if (list.isEmpty()) "Архив идей" else "${list.size} в архиве идей", onFeedback) {
                Spacer(Modifier.height(12.dp))
                TextField(
                    value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Поиск по идеям и #меткам") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                    )
                )
                TagBar(tagList, tag) { tagPicked = it }
            }
        }
        error?.let { item(key = "error") { StatusBanner(it) } }
        if (list.isEmpty()) {
            if (error == null) item(key = "empty") {
                EmptyState(LightbulbIcon, "Идей пока нет", "Нажмите «Записать» — здесь она сразу запишется как идея.")
            }
            return@LazyColumn
        }
        if (tiles) {
            item(key = "h-tiles") { SectionTitle("По сферам", null) }
            tilesInRows(bySphere.keys.toList()) { sphere ->
                val ideas = bySphere.getValue(sphere)
                SphereTile(sphere, ideas.size, ideas.first().text, active == sphere, Modifier.weight(1f)) {
                    selected = if (active == sphere) null else sphere
                }
            }
        }
        if (shown.isEmpty()) item(key = "nothing") { StatusBanner(if (query.isBlank()) "Ничего не нашлось" else "Ничего не нашлось по «$query»") }
        for ((sphere, ideas) in shown.groupBy { it.sphere }) {
            item(key = "s-$sphere") { SectionTitle(sphere, ideas.size) }
            itemsIndexed(ideas, key = { _, it -> "i-${it.id}" }) { i, idea ->
                Surface(onClick = { onOpen(idea) }, shape = segmentShape(i, ideas.size), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SphereDot(idea.sphere, size = 10.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                            Text(idea.text, style = MaterialTheme.typography.bodyLarge)
                            (ideaTags(idea) - tagsIn(idea.text).toSet()).takeIf { it.isNotEmpty() }?.let { tg -> Text(tg.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        TextButton(onClick = { onArchive(idea) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("В архив") }
                    }
                }
            }
        }
    }
}

// --- Настройки и жалоба ---------------------------------------------------------------

@Composable
fun SettingsScreen(onSaved: () -> Unit, onFeedback: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(Prefs.serverUrl(context)) }
    var token by remember { mutableStateOf(Prefs.token(context)) }
    var certPassword by remember { mutableStateOf("") }
    var certBytes by remember { mutableStateOf<ByteArray?>(null) }
    var certName by remember { mutableStateOf(Tls.subject(context)) }
    var status by remember { mutableStateOf<String?>(null) }
    var colorRows by remember { mutableStateOf(sphereColorRows(Api(context).cachedSpheres())) }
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
        onFeedback = onFeedback,
        colors = colorRows,
        onColor = { key, argb ->
            scope.launch {
                try {
                    Api(context).setSphereColor(key, argb)
                    status = null
                } catch (e: Exception) {
                    // Старый сервер без хранения цветов — пока только на телефоне.
                    if ((e as? ApiException)?.status == 404) SphereColors.set(context, key, argb)
                    else status = if (Outbox.isOffline(e)) "Нет сети — цвет не сохранён" else "Цвет не сохранён: ${e.message}"
                }
                colorRows = sphereColorRows(Api(context).cachedSpheres())
                Usage.log(context, "settings.color", "custom" to (argb != null).toString())
                RefreshWorker.refreshWidget(context)
            }
        },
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
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
            content()
        }
    }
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
    onSave: () -> Unit,
    onFeedback: (() -> Unit)? = null,
    colors: List<SphereColorRow> = emptyList(),
    onColor: (String, Long?) -> Unit = { _, _ -> },
    colorOpen: String? = null
) {
    val c = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Настройки", if (colors.isEmpty()) "Подключение к серверу" else "Цвета и подключение", onFeedback) }
        if (colors.isNotEmpty()) item {
            SettingsGroup("Цвета сфер") {
                Text("Нажмите на сферу и выберите цвет — он сразу появится в делах, плитках и виджете.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                SphereColorsList(colors, onColor, colorOpen)
            }
        }
        item {
            SettingsGroup("Сервер") {
                OutlinedTextField(value = url, onValueChange = onUrl, label = { Text("Адрес: https://IP-сервера") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = token, onValueChange = onToken, label = { Text("Токен приложения") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(onClick = onPickToken, modifier = Modifier.heightIn(min = 48.dp)) { Text("Токен из файла") }
            }
        }
        item {
            SettingsGroup("Сертификат телефона") {
                val ok = certName != null && !certPicked
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = if (ok) c.primaryContainer else if (certPicked) c.secondaryContainer else c.errorContainer, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (ok) Icons.Filled.Check else if (certPicked) Icons.Filled.Lock else Icons.Filled.Warning, null,
                            Modifier.padding(10.dp), tint = if (ok) c.onPrimaryContainer else if (certPicked) c.onSecondaryContainer else c.onErrorContainer
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        when {
                            certPicked -> "Выбран новый файл — введите его пароль"
                            certName != null -> "Загружен: $certName"
                            else -> "Не загружен. Нужен файл phone.p12 с сервера и его пароль."
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                FilledTonalButton(onClick = onPickCert, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (certName != null) "Заменить файл" else "Выбрать файл") }
                if (certPicked) OutlinedTextField(
                    value = certPassword, onValueChange = onCertPassword, label = { Text("Пароль сертификата") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp)) {
                Text("Сохранить и проверить", style = MaterialTheme.typography.titleMedium)
            }
        }
        status?.let { item { StatusBanner(it) } }
        item { Text("Версия $version", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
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
            OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("Одной строкой, как есть") }, minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Button(enabled = text.isNotBlank(), onClick = {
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
