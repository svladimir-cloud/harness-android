package ru.harness.dela

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Модели — ровно то, что отдаёт infra/tasks-api/api.mjs.

// Шаг большого дела (шаги идут по очереди: текущий — первый несделанный). id 0 — ещё не сохранён.
data class Step(
    val id: Int,
    val title: String,
    val status: String = "open",
    val due: String? = null,
    val time: String? = null,
    val remindAt: String? = null,
    val waitUntil: String? = null
) {
    val done: Boolean get() = status == "done"

    fun toJson(): JSONObject = JSONObject().apply {
        if (id > 0) put("id", id)
        put("title", title).put("status", status)
        put("due", due ?: JSONObject.NULL).put("time", time ?: JSONObject.NULL)
        put("remindAt", remindAt ?: JSONObject.NULL).put("waitUntil", waitUntil ?: JSONObject.NULL)
    }

    companion object {
        fun from(o: JSONObject) = Step(
            o.optInt("id"), o.optString("title"), o.optString("status", "open"),
            o.optStringOrNull("due"), o.optStringOrNull("time"), o.optStringOrNull("remindAt"), o.optStringOrNull("waitUntil")
        )
    }
}

// Тело PATCH со всем списком шагов (сервер: steps — весь список).
fun stepsBody(steps: List<Step>): JSONObject = JSONObject().put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })

data class Task(
    val id: Int,
    val title: String,
    val sphere: String,
    val sub: String?,
    val label: String,
    val due: String?,
    val time: String?,
    val notes: String,
    val status: String,
    val fromWife: Boolean,
    val attachments: Int,
    // Повтор серии (day, week, 2week, month, year); null — разовое дело.
    val repeat: String? = null,
    // Номер серии повтора: у всех повторений одной серии он общий.
    val series: Int? = null,
    // Когда сделано (ISO-время сервера) — у сделанных дел.
    val doneAt: String? = null,
    // Шаги, текущий шаг (первый несделанный) и «жду до» (если дело ждёт).
    val steps: List<Step> = emptyList(),
    val step: Step? = null,
    val stepsDone: Int = 0,
    val waitUntil: String? = null,
    // Мероприятие, к которому прикреплено дело (срок — его день); null — не прикреплено.
    val event: EventRef? = null
) {
    // Текущий шаг (первый несделанный) отмечен сделанным — новый список шагов.
    fun withCurrentStepDone(): List<Step> {
        val i = steps.indexOfFirst { !it.done }
        return steps.mapIndexed { j, s -> if (j == i) s.copy(status = "done") else s }
    }

    // Запись, которую сервер не разобрал сам (дело с пометкой в заметке).
    val unsorted: Boolean get() = notes.startsWith("Не разобрано автоматически")

    companion object {
        fun from(o: JSONObject) = Task(
            id = o.getInt("id"),
            title = o.optString("title"),
            sphere = o.optString("sphere"),
            sub = o.optStringOrNull("sub"),
            label = o.optString("label"),
            due = o.optStringOrNull("due"),
            time = o.optStringOrNull("time"),
            notes = o.optString("notes"),
            status = o.optString("status"),
            fromWife = o.optStringOrNull("from") == "wife",
            attachments = o.optInt("attachments"),
            repeat = o.optStringOrNull("repeat"),
            series = if (o.isNull("series")) null else o.optInt("series").takeIf { it > 0 },
            doneAt = o.optStringOrNull("doneAt"),
            steps = (o.optJSONArray("steps") ?: JSONArray()).map { Step.from(it) },
            step = o.optJSONObject("step")?.let { Step.from(it) },
            stepsDone = o.optInt("stepsDone"),
            waitUntil = o.optStringOrNull("waitUntil"),
            event = o.optJSONObject("event")?.let { EventRef.from(it) }
        )
    }
}

data class Group(val key: String, val title: String, val items: List<Task>)

data class Event(
    val title: String, val start: Long, val end: Long, val allDay: Boolean, val sphere: String?, val sub: String?,
    val location: String = "", val description: String = "", val label: String? = null,
    val id: String? = null,
    // Можно править (основной календарь); заметки — если описание без оформления.
    val editable: Boolean = false, val notesEditable: Boolean = false,
    // Повтор словами («каждую неделю: вт, чт»); null — разовое.
    val repeat: String? = null,
    // Прикреплённые открытые дела.
    val tasks: List<EventTask> = emptyList()
) {
    companion object {
        fun from(e: JSONObject) = Event(e.optString("title"), e.optLong("start"), e.optLong("end"), e.optBoolean("allDay"), e.optStringOrNull("sphere"), e.optStringOrNull("sub"),
            e.optString("location"), e.optString("description"), e.optStringOrNull("label"),
            e.optStringOrNull("id"), e.optBoolean("editable"), e.optBoolean("notesEditable"), e.optStringOrNull("repeat"),
            (e.optJSONArray("tasks") ?: JSONArray()).map { EventTask(it.getInt("id"), it.optString("title"), it.optString("sphere"), it.optStringOrNull("sub")) })
    }
}

data class EventTask(val id: Int, val title: String, val sphere: String, val sub: String?)

data class EventRef(val id: String, val title: String?, val start: Long?, val allDay: Boolean) {
    companion object {
        fun from(o: JSONObject) = EventRef(o.optString("id"), o.optStringOrNull("title"), if (o.isNull("start")) null else o.optLong("start"), o.optBoolean("allDay"))
    }
}

// Будущее повторение серии, ещё не ставшее делом (для «Дня»).
data class RepeatV(val title: String, val sphere: String, val sub: String?, val time: String?, val taskId: Int?)

// Один день календаря: события, будущие повторения и сделанное (GET /calendar?days=1).
data class DayCal(val events: List<Event>, val repeats: List<RepeatV>, val done: List<Task>, val loaded: Boolean) {
    companion object {
        fun parse(o: JSONObject) = DayCal(
            (o.optJSONArray("events") ?: JSONArray()).map { Event.from(it) },
            (o.optJSONArray("repeats") ?: JSONArray()).map { r ->
                RepeatV(r.optString("title"), r.optString("sphere"), r.optStringOrNull("sub"), r.optStringOrNull("time"), if (r.isNull("taskId")) null else r.optInt("taskId"))
            },
            (o.optJSONArray("done") ?: JSONArray()).map { Task.from(it) },
            !o.isNull("updatedAt") && o.has("updatedAt")
        )
    }
}

data class NowData(val today: String, val groups: List<Group>, val events: List<Event>, val doneToday: Int) {
    companion object {
        fun parse(json: String): NowData {
            val o = JSONObject(json)
            val groups = o.getJSONArray("groups").map { g ->
                Group(g.getString("key"), g.getString("title"), g.getJSONArray("items").map { Task.from(it) })
            }
            val events = (o.optJSONArray("events") ?: JSONArray()).map { Event.from(it) }
            return NowData(o.optString("today"), groups, events, o.optInt("doneToday"))
        }
    }
}

data class Idea(val id: Int, val text: String, val sphere: String, val tag: String?, val label: String) {
    companion object {
        fun from(i: JSONObject) = Idea(i.getInt("id"), i.optString("text"), i.optString("sphere"), i.optStringOrNull("tag"), i.optString("label"))
    }
}

// Ответ быстрого ввода: что записалось (дело или идея — целиком, для карточки чата), или вопрос.
data class CaptureResult(
    val kind: String, val summary: String, val question: String?, val clarify: String?, val taskId: Int?, val fallback: Boolean,
    val task: Task? = null, val idea: Idea? = null,
    // Что ушло модели и что она ответила (JSON: model, prompt, reply) — кнопка «к» в чате.
    val context: String? = null
)

class ApiException(message: String, val status: Int = 0) : Exception(message)

class Api(private val context: Context) {

    private fun request(method: String, path: String, body: JSONObject? = null): JSONObject {
        val base = Prefs.serverUrl(context)
        val token = Prefs.token(context)
        if (base.isBlank() || token.isBlank()) throw ApiException("Не настроен сервер: откройте «Настройки»")
        // Свой сервер по mTLS (Tls.kt): свой HTTP поверх TLS с именем «dela» (MtlsHttp.kt).
        val factory = if (base.startsWith("https://", ignoreCase = true)) Tls.socketFactory(context) else null
        if (factory != null) {
            val r = MtlsHttp.request(
                base, factory, method, "/api/app$path",
                mapOf("Authorization" to "Bearer $token", "Accept" to "application/json"),
                body?.toString()?.toByteArray(Charsets.UTF_8)
            )
            val json = runCatching { if (r.body.isBlank()) JSONObject() else JSONObject(r.body) }.getOrElse { JSONObject() }
            if (r.code !in 200..299) throw ApiException(json.optString("error", "Сервер ответил ${r.code}"), r.code)
            return json
        }
        val conn = (URL("$base/api/app$path").openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connectTimeout = 10_000
            readTimeout = 45_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (code !in 200..299) throw ApiException(json.optString("error", "Сервер ответил $code"), code)
            return json
        } finally {
            conn.disconnect()
        }
    }

    suspend fun nowRaw(): String = withContext(Dispatchers.IO) {
        request("GET", "/now").toString().also { Prefs.cacheNow(context, it) }
    }

    suspend fun now(): NowData = NowData.parse(nowRaw())

    // День календаря: с сервера — и в кэш телефона (последние DAY_CACHE дней), чтобы при
    // переключении дней и без сети сразу показывать сохранённое.
    suspend fun day(ymd: String): DayCal = withContext(Dispatchers.IO) {
        val o = request("GET", "/calendar?from=$ymd&days=1")
        cacheDay(ymd, o.toString())
        DayCal.parse(o)
    }

    fun cachedDay(ymd: String): DayCal? =
        Prefs.plain(context).getString("day:$ymd", null)?.let { runCatching { DayCal.parse(JSONObject(it)) }.getOrNull() }

    private fun cacheDay(ymd: String, json: String) = synchronized(dayLock) {
        val p = Prefs.plain(context)
        val keys = dayCacheKeys(p.getString("day_keys", "") ?: "", ymd)
        val e = p.edit().putString("day:$ymd", json).putString("day_keys", keys.kept.joinToString(","))
        keys.dropped.forEach { e.remove("day:$it") }
        e.apply()
    }

    // План на день: с сервера — и в кэш телефона (последние DAY_CACHE дней), как календарь.
    suspend fun plan(ymd: String): DayPlan = planRequest("GET", "/plan?date=$ymd", null)
    suspend fun planPost(body: JSONObject): DayPlan = planRequest("POST", "/plan", body)
    suspend fun planPut(body: JSONObject): DayPlan = planRequest("PUT", "/plan", body)

    private suspend fun planRequest(method: String, path: String, body: JSONObject?): DayPlan = withContext(Dispatchers.IO) {
        val o = request(method, path, body)
        val ymd = o.optString("date")
        synchronized(dayLock) {
            val p = Prefs.plain(context)
            val keys = dayCacheKeys(p.getString("plan_keys", "") ?: "", ymd)
            val e = p.edit().putString("plan:$ymd", o.toString()).putString("plan_keys", keys.kept.joinToString(","))
            keys.dropped.forEach { e.remove("plan:$it") }
            e.apply()
        }
        withQueued(DayPlan.parse(o))
    }

    fun cachedPlan(ymd: String): DayPlan? = Prefs.plain(context).getString("plan:$ymd", null)
        ?.let { runCatching { DayPlan.parse(JSONObject(it)) }.getOrNull() }?.let { withQueued(it) }

    // Отметки, которые ещё ждут отправки: сервер о них не знает, на экране они уже есть.
    private fun withQueued(p: DayPlan): DayPlan = Outbox.all(context).filter { it.type == "patch" }
        .fold(p) { a, i -> runCatching { a.edited(i.taskId, JSONObject(i.body)) }.getOrDefault(a) }

    // Сделанные дела (GET /tasks?status=done, как в вебе): последние 60, свежие сверху.
    suspend fun doneTasks(): List<Task> = withContext(Dispatchers.IO) {
        lastDone((request("GET", "/tasks?status=done").optJSONArray("items") ?: JSONArray()).map { Task.from(it) })
    }

    // «Разбить на шаги»: модель предлагает шаги (только по нажатию), ничего не записывает.
    suspend fun breakdown(id: Int): List<String> = withContext(Dispatchers.IO) {
        val a = request("POST", "/tasks/$id/breakdown", JSONObject()).optJSONArray("steps") ?: JSONArray()
        (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }

    suspend fun spheres(): JSONObject = withContext(Dispatchers.IO) {
        var o = request("GET", "/spheres")
        cacheSpheres(o)
        // Цвета, выбранные на телефоне до того, как сервер научился их хранить, —
        // на сервер, чтобы их видела и веб-версия.
        if (o.has("hex") && SphereColors.custom.isNotEmpty()) {
            for ((key, argb) in SphereColors.custom) {
                o = request("PUT", "/spheres/colors", JSONObject().put("key", key).put("hex", SphereColors.hex(argb)))
                SphereColors.set(context, key, null)
            }
            cacheSpheres(o)
        }
        o
    }

    /** Свой цвет сферы — на сервер (общий с вебом); hex = null — как в календаре. */
    suspend fun setSphereColor(key: String, argb: Long?): JSONObject = withContext(Dispatchers.IO) {
        request("PUT", "/spheres/colors", JSONObject().put("key", key).put("hex", argb?.let { SphereColors.hex(it) } ?: JSONObject.NULL))
            .also { cacheSpheres(it) }
    }

    private fun cacheSpheres(o: JSONObject) {
        Prefs.plain(context).edit().putString("spheres", o.toString()).apply()
        loadColors(o)
    }

    fun cachedSpheres(): JSONObject? = Prefs.plain(context).also { SphereColors.load(context) }.getString("spheres", null)?.let { s ->
        runCatching { JSONObject(s) }.getOrNull()?.also { loadColors(it) }
    }

    private fun loadColors(o: JSONObject) {
        SphereColors.loadServer(o)
        val c = o.optJSONObject("colors") ?: return
        SphereColors.colorIds = c.keys().asSequence().associateWith { c.getString(it) }
    }

    suspend fun setStatus(id: Int, status: String): Task = patch(id, JSONObject().put("status", status))

    // due: дата ГГГГ-ММ-ДД или null — без срока.
    suspend fun setDue(id: Int, due: String?): Task = patch(id, JSONObject().put("due", due ?: JSONObject.NULL).put("time", JSONObject.NULL))

    suspend fun setSphere(id: Int, label: String): Task = patch(id, JSONObject().put("sphere", label))

    suspend fun setTitle(id: Int, title: String): Task = patch(id, JSONObject().put("title", title))

    suspend fun patchRaw(id: Int, body: JSONObject): Task = patch(id, body)

    // Дело к мероприятию (срок — его день) или null — открепить.
    suspend fun attach(id: Int, eventId: String?): Task = patch(id, JSONObject().put("event", eventId ?: JSONObject.NULL))

    // Правка мероприятия основного календаря: только переданные поля.
    suspend fun editEvent(id: String, body: JSONObject): Event = withContext(Dispatchers.IO) {
        Event.from(request("PATCH", "/calendar/events/${java.net.URLEncoder.encode(id, "UTF-8").replace("+", "%20")}", body).getJSONObject("event"))
    }

    private suspend fun patch(id: Int, body: JSONObject): Task = withContext(Dispatchers.IO) {
        Task.from(request("PATCH", "/tasks/$id", body).getJSONObject("task"))
    }

    suspend fun capture(
        text: String,
        clarify: String? = null,
        sphere: String? = null,
        key: String? = null,
        writtenAt: String? = null,
        noQuestions: Boolean = false,
        asKind: String? = null,
        recent: List<Int> = emptyList()
    ): CaptureResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("text", text)
        // Дела, записанные в чате выше: «последнее дело», «к нему» — про них.
        if (recent.isNotEmpty()) body.put("recent", JSONArray(recent))
        if (asKind != null) body.put("as", asKind)
        if (key != null) body.put("key", key)
        if (writtenAt != null) body.put("writtenAt", writtenAt)
        if (noQuestions) body.put("noQuestions", true)
        if (clarify != null) body.put("clarify", clarify)
        if (sphere != null) body.put("sphere", sphere)
        val o = request("POST", "/capture", body)
        val kind = o.optString("kind")
        val summary = when (kind) {
            "task" -> o.getJSONObject("task").let { t -> "✓ ${t.optString("label")}: ${t.optString("title")}" + (t.optStringOrNull("due")?.let { ", до $it" } ?: "") }
            "idea" -> o.getJSONObject("idea").let { i -> "💡 ${i.optString("label")}: ${i.optString("text")}" }
            "event" -> "📅 ${o.optString("line")}"
            "done" -> "✅ Готово: ${o.getJSONObject("task").optString("title")}"
            "move" -> o.getJSONObject("task").let { t -> "↪ ${t.optString("title")}: ${t.optStringOrNull("due") ?: "без срока"}" }
            "duplicate" -> "Уже есть: ${o.getJSONObject("task").optString("title")}"
            // Заметка дописана к делу (сервер, шаг 16 в harness-app).
            "edit" -> o.getJSONObject("task").let { t -> "✎ Изменено: ${t.optString("title")} · ${t.optString("label")}" + (t.optStringOrNull("due")?.let { " · до $it" } ?: "") }
            "note" -> o.getJSONObject("task").let { t -> "📝 Заметка к «${t.optString("title")}»: ${t.optString("notes").lines().lastOrNull { it.isNotBlank() }.orEmpty()}" }
            // Ответ на вопрос о расписании или делах — ничего не записано (сервер, шаг 21 в harness-app).
            "answer" -> o.optString("text")
            else -> ""
        }
        CaptureResult(
            kind = kind,
            summary = summary,
            question = o.optStringOrNull("question"),
            clarify = o.optStringOrNull("clarify"),
            taskId = o.optJSONObject("task")?.optInt("id"),
            fallback = o.optBoolean("fallback"),
            task = o.optJSONObject("task")?.let { runCatching { Task.from(it) }.getOrNull() },
            idea = o.optJSONObject("idea")?.let { runCatching { Idea.from(it) }.getOrNull() },
            context = o.optJSONObject("context")?.toString()
        )
    }

    // Идеи: с сервера, а без сети — последний сохранённый список.
    suspend fun ideas(): List<Idea> = withContext(Dispatchers.IO) {
        val items = request("GET", "/ideas").getJSONArray("items")
        Prefs.plain(context).edit().putString("ideas", items.toString()).apply()
        parseIdeas(items)
    }

    fun cachedIdeas(): List<Idea> = runCatching { parseIdeas(JSONArray(Prefs.plain(context).getString("ideas", "[]"))) }.getOrDefault(emptyList())

    private fun parseIdeas(items: JSONArray): List<Idea> =
        items.map { Idea.from(it) }

    suspend fun archiveIdea(id: Int) = withContext(Dispatchers.IO) {
        request("PATCH", "/ideas/$id", JSONObject().put("status", "archived"))
    }

    // Карточка чата: правка идеи (text, sphere, status: open/deleted) — сервер с шага 15.
    suspend fun patchIdea(id: Int, body: JSONObject): Idea = withContext(Dispatchers.IO) {
        Idea.from(request("PATCH", "/ideas/$id", body).getJSONObject("idea"))
    }

    suspend fun createIdea(text: String, sphere: String?): Idea = withContext(Dispatchers.IO) {
        Idea.from(request("POST", "/ideas", JSONObject().put("text", text).apply { sphere?.let { put("sphere", it) } }).getJSONObject("idea"))
    }

    suspend fun createTask(title: String, sphere: String?): Task = withContext(Dispatchers.IO) {
        Task.from(request("POST", "/tasks", JSONObject().put("title", title).apply { sphere?.let { put("sphere", it) } }).getJSONObject("task"))
    }

    suspend fun feedback(text: String, screen: String) = withContext(Dispatchers.IO) {
        request("POST", "/feedback", JSONObject().put("text", text).put("screen", screen).put("version", BuildInfo.version(context)))
    }

    fun postEvents(device: String, events: JSONArray) {
        request("POST", "/events", JSONObject().put("device", device).put("events", events))
    }
}

object BuildInfo {
    fun version(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    }.getOrDefault("")
}

fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotEmpty() }

fun <T> JSONArray.map(f: (JSONObject) -> T): List<T> = (0 until length()).map { f(getJSONObject(it)) }

fun lastDone(items: List<Task>, n: Int = 60): List<Task> = items.filter { it.doneAt != null }.sortedByDescending { it.doneAt }.take(n)

private val dayLock = Any()
const val DAY_CACHE = 7

data class DayKeys(val kept: List<String>, val dropped: List<String>)

/** Свежий день — в начало списка; хранится не больше [max] дней, остальные — на удаление. */
fun dayCacheKeys(stored: String, fresh: String, max: Int = DAY_CACHE): DayKeys {
    val all = (listOf(fresh) + stored.split(',').filter { it.isNotBlank() }).distinct()
    return DayKeys(all.take(max), all.drop(max))
}
