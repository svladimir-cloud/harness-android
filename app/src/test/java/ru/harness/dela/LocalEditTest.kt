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
}
