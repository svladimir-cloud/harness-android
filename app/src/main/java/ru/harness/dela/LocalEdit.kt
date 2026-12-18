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
        val key = groupOf(t, today)
        for (g in 0 until groups.length()) {
            val grp = groups.getJSONObject(g)
            if (grp.optString("key") == key) {
                grp.getJSONArray("items").put(t)
                break
            }
        }
        return o.toString()
    }

    fun groupOf(t: JSONObject, today: LocalDate): String {
        if (t.optString("sphere") == WIFE) return "wife"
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
