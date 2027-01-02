package ru.harness.dela

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

// План на день (сервер: GET/POST/PUT /plan, infra/tasks-api в harness-app): дело целиком или
// отдельный шаг, время и длительность. Это «когда займусь», а не срок: срок дела не меняется.
data class PlanItem(val task: Task, val step: Step?, val time: String?, val len: Int, val done: Boolean) {
    val key: String get() = planKey(task.id, step?.id)
    val title: String get() = step?.title ?: task.title
    val start: Int? get() = time?.let { planMinutes(it) }

    companion object {
        fun from(o: JSONObject) = PlanItem(
            Task.from(o.getJSONObject("task")), o.optJSONObject("step")?.let { Step.from(it) },
            o.optStringOrNull("time"), o.optInt("len", 60), o.optBoolean("done")
        )
    }
}

fun planKey(task: Int, step: Int?): String = "$task/${step ?: ""}"
fun planMinutes(t: String): Int = t.split(":").let { (it[0].toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }
fun planTime(m: Int): String = "%02d:%02d".format(m / 60, m % 60)
fun durText(m: Int): String = listOfNotNull(if (m >= 60) "${m / 60} ч" else null, if (m % 60 > 0 || m < 60) "${m % 60} мин" else null).joinToString(" ")

data class DayPlan(val date: String, val items: List<PlanItem>, val left: List<PlanItem>, val events: List<Event>) {
    fun find(task: Int, step: Int? = null): PlanItem? = items.find { it.key == planKey(task, step) }

    // Тело PUT — день целиком: так работает «Отменить».
    fun snapshot(): JSONObject = JSONObject().put("date", date).put("items", JSONArray().apply {
        items.forEach { put(JSONObject().put("task", it.task.id).put("step", it.step?.id ?: JSONObject.NULL).put("time", it.time ?: JSONObject.NULL).put("len", it.len)) }
    })

    // Та же правка дела, что ушла на сервер (или в очередь), — сразу в плане на экране.
    fun edited(taskId: Int, body: JSONObject): DayPlan {
        val status = body.optString("status", "")
        if (status == "deleted") return copy(items = items.filterNot { it.task.id == taskId }, left = left.filterNot { it.task.id == taskId })
        fun fix(i: PlanItem): PlanItem? {
            if (i.task.id != taskId) return i
            var t = i.task
            if (body.has("steps")) {
                val steps = body.getJSONArray("steps").map { Step.from(it) }
                t = t.copy(steps = steps, step = steps.firstOrNull { !it.done }, stepsDone = steps.count { it.done })
            }
            if (status.isNotEmpty()) t = t.copy(status = status)
            val step = i.step?.let { s -> t.steps.find { it.id == s.id } ?: return null }
            return i.copy(task = t, step = step, done = t.status == "done" || step?.done == true)
        }
        return copy(items = items.mapNotNull(::fix), left = left.mapNotNull(::fix))
    }

    // Очередь «Одного дела»: несделанное по времени; order — порядок, выбранный «Другим делом».
    fun queue(order: List<String> = emptyList()): List<PlanItem> {
        val open = items.filterNot { it.done }.sortedBy { it.start ?: Int.MAX_VALUE }
        return open.sortedBy { i -> order.indexOf(i.key).let { if (it < 0) order.size else it } }
    }

    // Мероприятие, которое идёт сейчас (последнее начавшееся), и ближайшее следующее.
    fun eventNow(now: Long): Event? = events.filter { !it.allDay && it.start <= now && it.end > now }.maxByOrNull { it.start }
    fun eventNext(now: Long): Event? = events.filter { !it.allDay && it.start > now }.minByOrNull { it.start }

    companion object {
        fun parse(o: JSONObject) = DayPlan(
            o.optString("date"),
            (o.optJSONArray("items") ?: JSONArray()).map { PlanItem.from(it) },
            (o.optJSONArray("left") ?: JSONArray()).map { PlanItem.from(it) },
            (o.optJSONArray("events") ?: JSONArray()).map { Event.from(it) }
        )
    }
}

fun eventKey(e: Event): String = "${e.start}/${e.title}"

// «Одно дело» переживает смену вкладки: таймер, порядок очереди, отложенное мероприятие.
object FocusState {
    var open by mutableStateOf(false)
    var timerEnd by mutableStateOf(0L)
    var order by mutableStateOf<List<String>>(emptyList())
    var skippedEvent by mutableStateOf<String?>(null)
}
const val FOCUS_MS = 15 * 60_000L

fun timerText(end: Long, now: Long): String {
    val s = ((end - now + 999) / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
