package ru.harness.dela

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import ru.harness.dela.widget.RefreshWorker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Запись чатом (решение владельца 2026-12-18, app/PRODUCT.md в harness-app): что
// написал — сообщением, что записалось — карточкой дела или идеи, в ней правятся
// сфера, «дело ↔ идея», срок, текст и отмена.
//
// Одна запись чата: текст владельца и итог разбора.
//   state: sending — ушла на сервер; pending — без сети, в очереди телефона;
//          done — разобрана (kind и поля ниже); question — сервер переспросил (note).
//   kind:  task, idea — карточка с правкой; event, done, move, duplicate — только итог (note).
data class ChatEntry(
    val id: String,
    val at: Long,
    val text: String,
    val state: String,
    val kind: String? = null,
    val itemId: Int? = null,
    val title: String? = null,
    val sphere: String? = null,
    val sub: String? = null,
    val label: String? = null,
    val due: String? = null,
    val time: String? = null,
    val note: String? = null,
    val fallback: Boolean = false,
    val cancelled: Boolean = false,
    // Что видела модель (JSON с сервера: model, prompt, reply) — только для кнопки «к».
    val ctx: String? = null
) {
    val editable: Boolean get() = state == "done" && (kind == "task" || kind == "idea") && itemId != null

    fun json(): JSONObject = JSONObject().apply {
        put("id", id); put("at", at); put("text", text); put("state", state)
        kind?.let { put("kind", it) }; itemId?.let { put("itemId", it) }; title?.let { put("title", it) }
        sphere?.let { put("sphere", it) }; sub?.let { put("sub", it) }; label?.let { put("label", it) }
        due?.let { put("due", it) }; time?.let { put("time", it) }; note?.let { put("note", it) }
        put("fallback", fallback); put("cancelled", cancelled)
        ctx?.let { put("ctx", it) }
    }

    fun withTask(t: Task) = copy(
        state = "done", kind = "task", itemId = t.id, title = t.title, sphere = t.sphere, sub = t.sub,
        label = t.label, due = t.due, time = t.time, note = null, cancelled = t.status == "deleted"
    )

    fun withIdea(i: Idea, cancelled: Boolean = false) = copy(
        state = "done", kind = "idea", itemId = i.id, title = i.text, sphere = i.sphere, sub = null,
        label = i.label, due = null, time = null, note = null, cancelled = cancelled, fallback = false
    )

    // Контекст — не больше 8 тыс. знаков на запрос: чат за день переписывается целиком при каждой
    // правке. С кругами верхний prompt — копия последнего круга, его не храним.
    fun withResult(r: CaptureResult): ChatEntry = withResultOnly(r).copy(ctx = r.context?.let { c ->
        runCatching {
            JSONObject(c).apply {
                val rounds = optJSONArray("rounds")
                if (rounds != null && rounds.length() > 0) {
                    remove("prompt")
                    if (has("system")) put("system", optString("system").take(8000))
                    for (i in 0 until rounds.length()) rounds.getJSONObject(i).let { it.put("prompt", it.optString("prompt").take(6000)) }
                } else put("prompt", optString("prompt").take(8000))
            }.toString()
        }.getOrNull()
    })

    private fun withResultOnly(r: CaptureResult): ChatEntry = when {
        r.kind == "unclear" -> copy(state = "question", note = r.question)
        r.kind == "task" && r.task != null -> withTask(r.task).copy(fallback = r.fallback)
        r.kind == "idea" && r.idea != null -> withIdea(r.idea)
        // «Готово», перенос, заметка: id дела — чтобы следующая просьба знала, о каком речь.
        else -> copy(state = "done", kind = r.kind, note = r.summary, itemId = r.taskId)
    }

    companion object {
        fun from(o: JSONObject) = ChatEntry(
            id = o.optString("id"), at = o.optLong("at"), text = o.optString("text"), state = o.optString("state"),
            kind = o.optStringOrNull("kind"), itemId = if (o.has("itemId")) o.optInt("itemId") else null,
            title = o.optStringOrNull("title"), sphere = o.optStringOrNull("sphere"), sub = o.optStringOrNull("sub"),
            label = o.optStringOrNull("label"), due = o.optStringOrNull("due"), time = o.optStringOrNull("time"),
            note = o.optStringOrNull("note"), fallback = o.optBoolean("fallback"), cancelled = o.optBoolean("cancelled"),
            ctx = o.optStringOrNull("ctx")
        )
    }
}

// Чат за сегодня — на телефоне (обычные настройки, без секретов). Один список на
// приложение, окно быстрой записи и фоновую отправку очереди: экраны видят
// изменения сразу (состояние Compose), изменения — только с главного потока.
object ChatLog {
    private const val KEY = "chat"
    val entries = mutableStateListOf<ChatEntry>()
    private var loaded = false
    private val main = Handler(Looper.getMainLooper())

    private fun today(at: Long) = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()

    // Записи только за сегодня: вчерашние отбрасываются при каждом чтении.
    fun load(context: Context) {
        val arr = runCatching { JSONArray(Prefs.plain(context).getString(KEY, "[]")) }.getOrDefault(JSONArray())
        // «Разбираю…» дольше двух минут — приложение закрылось, ответ потерян.
        val stale = System.currentTimeMillis() - 120_000
        val list = (0 until arr.length()).map { ChatEntry.from(arr.getJSONObject(it)) }.filter { today(it.at) }
            .map {
                if (it.state != "sending" || it.at >= stale) it
                // Ещё в очереди телефона — уйдёт сама; нет — ответ потерян.
                else if (Outbox.has(context, it.id)) it.copy(state = "pending").also { SyncWorker.kick(context) }
                else it.copy(state = "lost")
            }
        onMain {
            loaded = true
            if (list != entries.toList()) { entries.clear(); entries.addAll(list) }
        }
    }

    fun ensure(context: Context) { if (!loaded) load(context) }

    private fun save(context: Context) {
        val arr = JSONArray()
        entries.forEach { arr.put(it.json()) }
        Prefs.plain(context).edit().putString(KEY, arr.toString()).apply()
    }

    fun add(context: Context, e: ChatEntry) = onMain {
        ensure(context)
        entries.removeAll { !today(it.at) }
        entries.add(e)
        save(context)
    }

    fun update(context: Context, id: String, f: (ChatEntry) -> ChatEntry) = onMain {
        ensure(context)
        val i = entries.indexOfFirst { it.id == id }
        if (i >= 0) { entries[i] = f(entries[i]); save(context) }
    }

    fun remove(context: Context, id: String) = onMain {
        entries.removeAll { it.id == id }
        save(context)
    }

    fun get(id: String): ChatEntry? = entries.firstOrNull { it.id == id }

    // Дела из чата выше, свежее первым (не больше 5) — серверу для «последнего дела».
    fun recentTaskIds(): List<Int> = entries.asReversed()
        .filter { it.state == "done" && !it.cancelled && it.itemId != null && it.kind in setOf("task", "done", "move", "note", "edit", "duplicate") }
        .mapNotNull { it.itemId }.distinct().take(5)

    private fun onMain(f: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) f() else main.post(f)
    }
}

// Правки из карточки. Дела — те же PATCH, что у «Сейчас» (без сети — в очередь);
// идеи и «дело ↔ идея» — только с сетью. Ошибка — текстом для показа.
class ChatActions(private val context: Context) {
    private val api = Api(context)
    // Карточки, правка которых ещё идёт: повторное нажатие не создаёт второе дело или идею.
    private val busy = mutableSetOf<String>()

    sealed interface Action {
        data class Sphere(val label: String) : Action
        data class Due(val due: String?) : Action
        data class Text(val text: String) : Action
        data object ToggleKind : Action
        data object Cancel : Action
        data object Restore : Action
    }

    private fun name(a: Action) = when (a) {
        is Action.Sphere -> "sphere"; is Action.Due -> "due"; is Action.Text -> "text"
        Action.ToggleKind -> "kind"; Action.Cancel -> "cancel"; Action.Restore -> "restore"
    }

    // null — получилось; иначе — что сказать владельцу.
    suspend fun apply(e: ChatEntry, a: Action): String? {
        val id = e.itemId ?: return null
        if (!busy.add(e.id)) return null
        Usage.log(context, "chat.card", "what" to name(a), "kind" to e.kind, "fallback" to e.fallback)
        return try {
            if (e.kind == "task") task(e, id, a) else idea(e, id, a)
            if (a is Action.Sphere) Prefs.rememberSphere(context, a.label)
            RefreshWorker.refreshNow(context)
            null
        } catch (ex: Exception) {
            if (Outbox.isOffline(ex)) {
                if (e.kind == "task" && a !is Action.ToggleKind) {
                    // Правка дела без сети — в очередь, карточка меняется сразу.
                    Outbox.addPatch(context, id, taskPatch(a))
                    ChatLog.update(context, e.id) { local(it, a) }
                    null
                } else "Нет сети — эту правку можно сделать, когда сеть появится"
            } else if (isLocked(context)) "Не удалось — разблокируйте телефон и попробуйте ещё раз"
            else ex.message ?: "Не удалось"
        } finally {
            busy.remove(e.id)
        }
    }

    private fun taskPatch(a: Action): JSONObject = when (a) {
        is Action.Sphere -> JSONObject().put("sphere", a.label)
        is Action.Due -> JSONObject().put("due", a.due ?: JSONObject.NULL).put("time", JSONObject.NULL)
        is Action.Text -> JSONObject().put("title", a.text)
        Action.Cancel -> JSONObject().put("status", "deleted")
        Action.Restore -> JSONObject().put("status", "open")
        Action.ToggleKind -> JSONObject()
    }

    private fun local(e: ChatEntry, a: Action): ChatEntry = when (a) {
        is Action.Sphere -> e.copy(label = a.label, sphere = a.label, sub = null)
        is Action.Due -> e.copy(due = a.due, time = null)
        is Action.Text -> e.copy(title = a.text)
        Action.Cancel -> e.copy(cancelled = true)
        Action.Restore -> e.copy(cancelled = false)
        Action.ToggleKind -> e
    }

    private suspend fun task(e: ChatEntry, id: Int, a: Action) {
        if (a == Action.ToggleKind) {
            // Дело → идея: новая идея с тем же текстом и сферой, дело — удалить.
            val idea = api.createIdea(e.title ?: e.text, e.sphere)
            // Идея уже есть — карточка сразу ею, иначе повторное нажатие создаст вторую.
            ChatLog.update(context, e.id) { it.withIdea(idea) }
            try { api.setStatus(id, "deleted") } catch (ex: Exception) {
                if (Outbox.isOffline(ex)) Outbox.addPatch(context, id, JSONObject().put("status", "deleted")) else throw ex
            }
            return
        }
        val t = api.patchRaw(id, taskPatch(a))
        ChatLog.update(context, e.id) { it.withTask(t) }
    }

    private suspend fun idea(e: ChatEntry, id: Int, a: Action) {
        if (a == Action.ToggleKind) {
            // Идея → дело: новое дело без срока, идея — отменить.
            // Сфера, не подпись: у идеи подпись бывает «Сфера · тег», сервер её не примет.
            val t = api.createTask(e.title ?: e.text, e.sphere)
            ChatLog.update(context, e.id) { it.withTask(t) }
            try { api.patchIdea(id, JSONObject().put("status", "deleted")) } catch (ex: Exception) {
                // Очереди для идей нет: дело записано, старую идею — убрать вручную.
                throw Exception("Дело записано, а идея осталась — уберите её в «Идеях»")
            }
            return
        }
        val body = when (a) {
            is Action.Sphere -> JSONObject().put("sphere", a.label)
            is Action.Text -> JSONObject().put("text", a.text)
            Action.Cancel -> JSONObject().put("status", "deleted")
            Action.Restore -> JSONObject().put("status", "open")
            else -> return
        }
        val i = api.patchIdea(id, body)
        ChatLog.update(context, e.id) { it.withIdea(i, cancelled = a == Action.Cancel) }
    }
}
