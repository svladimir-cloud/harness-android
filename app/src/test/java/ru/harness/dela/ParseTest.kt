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
          {"key":"someday","title":"Без срока","items":[{"id":3,"title":"Полка","sphere":"Дом","sub":null,"label":"Дом","due":null,"time":null,"remindAt":null,"notes":"","status":"open","from":null,"attachments":0,"repeat":"2week","series":4,"created":"x","updated":"x","doneAt":null}]}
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
        assertEquals("2week", s.repeat)
        assertNull(t.repeat)
        assertEquals(4, s.series)
        assertNull(t.series)
        assertEquals(1, d.events.size)
        assertEquals("ФМШ", d.events[0].sub)
    }

    @Test
    fun nextInSeriesSkipsDoneTask() {
        fun task(id: Int, due: String, series: Int?) = Task(id, "Связь", "Дом", null, "Дом", due, null, "", "open", false, 0, "month", series)
        val d = NowData("2026-12-18", listOf(Group("later", "Позже", listOf(task(2, "2027-02-18", 1), task(1, "2026-12-18", 1), task(3, "2027-01-18", 1), task(4, "2026-12-20", null)))), emptyList(), 0)
        assertEquals(3, nextInSeries(d, 1, exceptId = 1)?.id)
        assertNull(nextInSeries(d, 9, exceptId = 1))
    }

    @Test
    fun repeatsCollapseBySeriesAndSphere() {
        val d = { n: Long -> LocalDate.now().plusDays(n).toString() }
        fun task(id: Int, sphere: String, due: String, series: Int?) = Task(id, "Отчёт", sphere, null, sphere, due, null, "", "open", false, 0, series?.let { "month" }, series)
        // Серия в одной сфере и одинаковое дело в другой: прячется только дальнее повторение серии.
        val (hide, same) = repeatsOf(listOf(task(49, "Работа", d(2), 1), task(30, "Личное", d(5), null), task(125, "Работа", d(33), 1)))
        assertEquals(setOf(125), hide)
        assertNull(same[30])
        assertEquals(2, same[49])
        // Без серии — свёртка только в одной сфере.
        assertEquals(setOf(2), repeatsOf(listOf(task(1, "Дом", d(1), null), task(2, "Дом", d(9), null), task(3, "Личное", d(4), null))).first)
    }

    @Test
    fun contextCost() {
        assertEquals("5 300 ток. · 0,69 коп.", costLabel(5300, 0.0069))
        assertEquals("1 200 000 ток. · 1,56 ₽", costLabel(1_200_000, 1.5552))
        assertNull(costLabel(null, null))
    }

    @Test
    fun repeatLabels() {
        assertEquals("каждый месяц", repeatLabel("month"))
        assertEquals("каждые 2 недели", repeatLabel("2week"))
        assertEquals("каждые 5 дней", repeatLabel("5day"))
        assertEquals("каждый 21 день", repeatLabel("21day"))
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
    fun sphereColorOrder() {
        SphereColors.custom = emptyMap()
        SphereColors.colorIds = mapOf("Работа" to "6", "Дом" to "2")
        // По умолчанию — как в календаре: Гимназия — «Какао», у подсферы без своего — цвет сферы.
        assertEquals(0xFF967468, SphereColors.argb("Преподавание", "Гимназия"))
        assertEquals(SphereColors.argb("Преподавание", null), SphereColors.argb("Преподавание", "неизвестная"))
        // Цвет по умолчанию важнее colorId сервера; неизвестная сфера — по colorId, иначе серый.
        assertEquals(0xFFF2B92F, SphereColors.argb("Дом", null))
        assertEquals(0xFFF4511E, SphereColors.argb("Работа", null))
        assertEquals(0xFF9E9E9E, SphereColors.argb("Нет такой", null))
        // Свой цвет из настроек важнее всего.
        SphereColors.custom = mapOf("Преподавание (Гимназия)" to 0xFF2A9D8F)
        assertEquals(0xFF2A9D8F, SphereColors.argb("Преподавание", "Гимназия"))
        SphereColors.custom = emptyMap()
    }

    @Test
    fun sphereColorFromServer() {
        SphereColors.custom = emptyMap()
        val ok = SphereColors.loadServer(org.json.JSONObject("""{"hex":{"Дом":"#2A9D8F","Преподавание (Гимназия)":"#967468"},"custom":["Дом"]}"""))
        assertEquals(true, ok)
        assertEquals(0xFF2A9D8F, SphereColors.argb("Дом", null))
        assertEquals(true, SphereColors.isCustom("Дом"))
        assertEquals("#2A9D8F", SphereColors.hex(0xFF2A9D8F))
        // Выбранный на телефоне, но ещё не принятый сервером — важнее.
        SphereColors.custom = mapOf("Дом" to 0xFFE15E7D)
        assertEquals(0xFFE15E7D, SphereColors.argb("Дом", null))
        // Старый сервер без hex — цвета сервера не трогаем.
        assertEquals(false, SphereColors.loadServer(org.json.JSONObject("{}")))
        SphereColors.custom = emptyMap(); SphereColors.serverHex = emptyMap(); SphereColors.serverCustom = emptySet()
    }

    // Порядок сфер на «Сейчас» постоянный: свой, затем список сервера, затем остальные.
    @Test
    fun sphereOrderStable() {
        assertEquals(listOf("Дом", "Учёба", "Хобби"), orderSpheres(listOf("Дом"), listOf("Работа", "Учёба", "Дом"), setOf("Хобби", "Учёба", "Дом")))
        val o = listOf("А", "Б", "В")
        assertEquals(listOf("Б", "А", "В"), moveSphere(o, "Б", -1))
        assertEquals(listOf("А", "В", "Б"), moveSphere(o, "Б", 1))
        assertEquals(o, moveSphere(o, "А", -1))
        assertEquals(o, moveSphere(o, "Нет", 1))
    }

    // «Сделано»: только с временем, свежие сверху; время — по часам телефона.
    @Test
    fun doneList() {
        fun t(id: Int, at: String?) = Task(id, "д$id", "Дом", null, "Дом", null, null, "", "done", false, 0, doneAt = at)
        assertEquals(listOf(2, 1), lastDone(listOf(t(1, "2026-12-18T10:00:00.000Z"), t(2, "2026-12-19T09:00:00.000Z"), t(3, null))).map { it.id })
        val z = java.time.ZoneId.of("Asia/Yekaterinburg")
        assertEquals("сегодня, 14:05", doneWhen("2026-12-19T09:05:00.000Z", "2026-12-19", z))
        assertTrue(doneWhen("2026-12-18T09:05:00.000Z", "2026-12-19", z).endsWith(", 14:05"))
        assertEquals("", doneWhen("нет", "2026-12-19", z))
        val parsed = Task.from(org.json.JSONObject("""{"id":5,"title":"x","status":"done","doneAt":"2026-12-19T09:05:00.000Z"}"""))
        assertEquals("2026-12-19T09:05:00.000Z", parsed.doneAt)
    }

    @Test fun dayCacheKeepsLastDays() {
        val k = dayCacheKeys("2027-01-02,2027-01-01,2026-12-31", "2027-01-03", max = 3)
        assertEquals(listOf("2027-01-03", "2027-01-02", "2027-01-01"), k.kept)
        assertEquals(listOf("2026-12-31"), k.dropped)
        // Повторный день поднимается наверх, не дублируется.
        assertEquals(listOf("2027-01-01", "2027-01-03"), dayCacheKeys("2027-01-03,2027-01-01", "2027-01-01").kept)
        assertEquals(listOf("2027-01-05"), dayCacheKeys("", "2027-01-05").kept)
    }

    @Test fun tags() {
        assertEquals(listOf("поход", "лето"), tagsIn("Купить палатку #Поход", "заметка #лето, #поход"))
        // Не метка: «#» внутри слова, одна буква.
        assertEquals(emptyList<String>(), tagsIn("C#sharp", "#a", "#" + "а".repeat(31), null))
        assertEquals(listOf("дача"), tagsIn("«#дача»"))
        assertEquals(listOf("подарки", "фанера"), ideaTags(Idea(1, "Открытка #фанера", "Дом", "#Подарки", "Дом")))
        assertEquals(listOf("aa" to 2, "bb" to 1), tagCounts(listOf(listOf("bb", "aa"), listOf("aa")), { it }))
    }
}
