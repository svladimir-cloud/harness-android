package ru.harness.dela

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Правка сохранённого «Сейчас» без сети — те же группы, что у сервера.
class LocalEditTest {
    private val today = LocalDate.of(2026, 12, 15)
    private val now = """
        {"today":"2026-12-15","doneToday":1,"events":[],"groups":[
          {"key":"wife","title":"От жены","items":[]},
          {"key":"overdue","title":"Просрочено","items":[{"id":1,"title":"A","sphere":"Учёба","label":"Учёба","due":"2026-12-14","time":null}]},
          {"key":"today","title":"Сегодня","items":[{"id":2,"title":"B","sphere":"Дом","label":"Дом","due":"2026-12-15","time":"18:00"}]},
          {"key":"week","title":"Неделя","items":[]},
          {"key":"later","title":"Позже","items":[]},
          {"key":"someday","title":"Без срока","items":[]}
        ]}
    """.trimIndent()

    private fun ids(json: String, key: String): List<Int> {
        val g = (0 until JSONObject(json).getJSONArray("groups").length()).map { JSONObject(json).getJSONArray("groups").getJSONObject(it) }.first { it.getString("key") == key }
        return (0 until g.getJSONArray("items").length()).map { g.getJSONArray("items").getJSONObject(it).getInt("id") }
    }

    @Test
    fun doneRemovesAndCounts() {
        val r = LocalEdit.apply(now, 1, JSONObject().put("status", "done"), today)
        assertEquals(emptyList<Int>(), ids(r, "overdue"))
        assertEquals(2, JSONObject(r).getInt("doneToday"))
    }

    @Test
    fun moveRegroups() {
        val tomorrow = LocalEdit.apply(now, 1, JSONObject().put("due", "2026-12-16").put("time", JSONObject.NULL), today)
        assertEquals(listOf(1), ids(tomorrow, "week"))
        val none = LocalEdit.apply(now, 2, JSONObject().put("due", JSONObject.NULL).put("time", JSONObject.NULL), today)
        assertEquals(listOf(2), ids(none, "someday"))
        assertTrue(ids(none, "today").isEmpty())
    }

    @Test
    fun sphereToWife() {
        val r = LocalEdit.apply(now, 2, JSONObject().put("sphere", "От жены"), today)
        assertEquals(listOf(2), ids(r, "wife"))
    }

    @Test
    fun unknownTaskUnchanged() {
        assertEquals(now, LocalEdit.apply(now, 99, JSONObject().put("status", "done"), today))
    }

    // Шаги: отметка меняет текущий шаг и счётчик; «жду до» уносит дело в «Жду», пока дата впереди.
    @Test
    fun stepsRegroupToWaiting() {
        val withWaiting = now.replace("""{"key":"someday","title":"Без срока","items":[]}""", """{"key":"someday","title":"Без срока","items":[]},{"key":"waiting","title":"Жду","items":[]}""")
        val steps = org.json.JSONArray()
            .put(JSONObject().put("id", 1).put("title", "s1").put("status", "done"))
            .put(JSONObject().put("id", 2).put("title", "s2").put("status", "open").put("waitUntil", "2026-12-20"))
        val r = LocalEdit.apply(withWaiting.replace("\"due\":\"2026-12-15\"", "\"due\":null"), 2, JSONObject().put("steps", steps), today)
        assertEquals(listOf(2), ids(r, "waiting"))
        val t = NowData.parse(r).groups.first { it.key == "waiting" }.items[0]
        assertEquals("s2", t.step?.title)
        assertEquals(1, t.stepsDone)
        assertEquals("2026-12-20", t.waitUntil)
        // Срок дела уже наступил — ожидание не прячет: дело по сроку.
        val due = LocalEdit.apply(withWaiting, 1, JSONObject().put("steps", steps), today)
        assertEquals(listOf(1), ids(due, "overdue"))
        // Перенос ждущего дела на сегодня — срок важнее ожидания, дело уходит из «Жду».
        val moved = LocalEdit.apply(r, 2, JSONObject().put("due", "2026-12-15"), today)
        assertEquals(listOf(2), ids(moved, "today"))
        // Сервер без группы «Жду» — дело остаётся по сроку, не теряется.
        val old = LocalEdit.apply(now.replace("\"due\":\"2026-12-15\"", "\"due\":null"), 2, JSONObject().put("steps", steps), today)
        assertEquals(listOf(2), ids(old, "someday"))
    }

    @Test
    fun currentStepDone() {
        val t = Task(1, "Дело", "Дом", null, "Дом", null, null, "", "open", false, 0,
            steps = listOf(Step(1, "a", "done"), Step(0, "b"), Step(0, "c")))
        val list = t.withCurrentStepDone()
        assertEquals(listOf("done", "done", "open"), list.map { it.status })
        val body = stepsBody(list).getJSONArray("steps")
        assertTrue(body.getJSONObject(0).has("id"))
        assertTrue(!body.getJSONObject(1).has("id"))
    }
}
