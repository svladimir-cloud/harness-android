package ru.harness.dela

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Разбор ответа /now — тот же формат, что отдаёт infra/tasks-api/api.mjs.
class ParseTest {
    private val sample = """
        {"today":"2026-12-14","now":"2026-12-14T10:00:00.000Z","doneToday":2,"calendarUpdatedAt":null,
         "events":[{"title":"Урок","start":1765699200000,"end":1765702800000,"allDay":false,"location":"","sphere":"Преподавание","sub":"ФМШ","label":"ФМШ"}],
         "groups":[
          {"key":"wife","title":"От жены","items":[{"id":7,"title":"Купить хлеб","sphere":"От жены","sub":null,"label":"От жены","due":"2026-12-14","time":"18:00","remindAt":null,"notes":"","status":"open","from":"wife","attachments":1,"created":"x","updated":"x","doneAt":null}]},
          {"key":"overdue","title":"Просрочено","items":[]},
          {"key":"someday","title":"Без срока","items":[{"id":3,"title":"Полка","sphere":"Дом","sub":null,"label":"Дом","due":null,"time":null,"remindAt":null,"notes":"","status":"open","from":null,"attachments":0,"created":"x","updated":"x","doneAt":null}]}
         ]}
    """.trimIndent()

    @Test
    fun parsesGroupsAndTasks() {
        val d = NowData.parse(sample)
        assertEquals("2026-12-14", d.today)
        assertEquals(2, d.doneToday)
        assertEquals(listOf("wife", "overdue", "someday"), d.groups.map { it.key })
        val t = d.groups[0].items[0]
        assertEquals(7, t.id)
        assertEquals("18:00", t.time)
        assertTrue(t.fromWife)
        assertEquals(1, t.attachments)
        val s = d.groups[2].items[0]
        assertNull(s.due)
        assertNull(s.sub)
        assertEquals(1, d.events.size)
        assertEquals("ФМШ", d.events[0].sub)
    }

    @Test
    fun ruDateRelative() {
        val today = LocalDate.now()
        assertEquals("сегодня", ruDate(today.toString()))
        assertEquals("завтра", ruDate(today.plusDays(1).toString()))
        assertEquals("вчера", ruDate(today.minusDays(1).toString()))
        assertEquals("мусор", ruDate("мусор"))
    }

    @Test
    fun sphereColorFallsBackToSphere() {
        SphereColors.colorIds = mapOf("Преподавание" to "2", "Преподавание (ФМШ)" to "11")
        assertEquals(0xFFD50000, SphereColors.argb("Преподавание", "ФМШ"))
        assertEquals(0xFF33B679, SphereColors.argb("Преподавание", "Гимназия"))
        assertEquals(0xFF9E9E9E, SphereColors.argb("Дом", null))
    }
}
