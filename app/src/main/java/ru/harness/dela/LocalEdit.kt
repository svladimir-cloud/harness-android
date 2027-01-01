package ru.harness.dela

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// Правка сохранённого «Сейчас» без сети: экран и виджет сразу показывают
// результат, а сама правка ждёт в Outbox. Группы — по тем же правилам, что
// у сервера (infra/tasks-api/api.mjs, nowView).
object LocalEdit {
    private const val WIFE = "От жены"

    fun apply(nowJson: String, taskId: Int, body: JSONObject, today: LocalDate = LocalDate.now()): String {
        val o = JSONObject(nowJson)
        val groups = o.getJSONArray("groups")
        var task: JSONObject? = null
        for (g in 0 until groups.length()) {
            val items = groups.getJSONObject(g).getJSONArray("items")
            for (i in 0 until items.length()) {
                if (items.getJSONObject(i).optInt("id") == taskId) {
                    task = items.getJSONObject(i)
                    items.remove(i)
                    break
                }
            }
            if (task != null) break
        }
        val t = task ?: return nowJson
        val status = body.optString("status", "")
        if (status == "done" || status == "deleted") {
            if (status == "done") o.put("doneToday", o.optInt("doneToday") + 1)
            return o.toString()
        }
        if (body.has("title")) t.put("title", body.getString("title"))
        if (body.has("notes")) t.put("notes", body.getString("notes"))
        if (body.has("due")) t.put("due", if (body.isNull("due")) JSONObject.NULL else body.getString("due"))
        if (body.has("time")) t.put("time", if (body.isNull("time")) JSONObject.NULL else body.getString("time"))
        if (body.has("sphere")) {
            val label = body.getString("sphere")
            t.put("sphere", label).put("label", label).put("sub", JSONObject.NULL)
        }
        // Шаги и «жду до» — заново после любой правки: новый срок дела тоже снимает ожидание.
        (if (body.has("steps")) body.getJSONArray("steps") else t.optJSONArray("steps"))?.let { applySteps(t, it, today) }
        // «Жду» — если сервер уже знает эту группу; иначе — по сроку, как раньше (кэш от старого
        // сервера: «жду до» скрывается до следующей загрузки, дело не теряется).
        val key = groupOf(t, today)
        val keys = (0 until groups.length()).map { groups.getJSONObject(it).optString("key") }
        val target = if (key in keys) key else groupOf(t.put("waitUntil", JSONObject.NULL), today)
        for (g in 0 until groups.length()) {
            val grp = groups.getJSONObject(g)
            if (grp.optString("key") == target) {
                grp.getJSONArray("items").put(t)
                break
            }
        }
        return o.toString()
    }

    // Шаги — как на сервере: текущий — первый несделанный; «жду до» — у текущего шага, если дата
    // позже сегодня и срок самого дела ещё не наступил.
    fun applySteps(t: JSONObject, steps: JSONArray, today: LocalDate) {
        t.put("steps", JSONArray(steps.toString()))
        var cur: JSONObject? = null
        var done = 0
        for (i in 0 until steps.length()) {
            val s = steps.getJSONObject(i)
            if (s.optString("status") == "done") done++ else if (cur == null) cur = s
        }
        t.put("step", cur ?: JSONObject.NULL).put("stepsDone", done)
        val wait = cur?.optStringOrNull("waitUntil")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val due = t.optStringOrNull("due")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val waiting = wait != null && wait.isAfter(today) && (due == null || due.isAfter(today))
        t.put("waitUntil", if (waiting) wait.toString() else JSONObject.NULL)
    }

    fun groupOf(t: JSONObject, today: LocalDate): String {
        if (t.optString("sphere") == WIFE) return "wife"
        if (t.optStringOrNull("waitUntil") != null) return "waiting"
        val due = t.optStringOrNull("due")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return "someday"
        return when {
            due.isBefore(today) -> "overdue"
            due == today -> "today"
            !due.isAfter(today.plusDays(7)) -> "week"
            else -> "later"
        }
    }

    @Suppress("unused")
    private fun JSONArray.ids() = (0 until length()).map { getJSONObject(it).optInt("id") }
}
