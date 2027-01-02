package ru.harness.dela

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// План дня: разбор ответа /plan и правки на экране до ответа сервера.
class PlanTest {
    private fun task(id: Int, title: String, steps: String = "[]") =
        """{"id":$id,"title":"$title","sphere":"Дом","sub":null,"label":"Дом","due":null,"time":null,"notes":"","status":"open","steps":$steps,"step":null,"stepsDone":0,"waitUntil":null}"""
    private val steps = """[{"id":1,"title":"s1","status":"open"},{"id":2,"title":"s2","status":"open"}]"""
    private val plan = DayPlan.parse(JSONObject("""
        {"date":"2027-01-02","left":[{"task":${task(3, "C")},"step":null}],
         "items":[{"task":${task(2, "B")},"step":null,"time":"11:30","len":60,"done":false},
                  {"task":${task(1, "A", steps)},"step":{"id":2,"title":"s2","status":"open"},"time":"10:00","len":30,"done":false},
                  {"task":${task(4, "D")},"step":null,"time":null,"len":60,"done":false}],
         "events":[{"title":"E1","start":1000,"end":5000,"allDay":false},{"title":"E2","start":4000,"end":9000,"allDay":false},{"title":"E3","start":20000,"end":30000,"allDay":false},{"title":"All","start":0,"end":99999,"allDay":true}]}
    """))

    @Test
    fun parses() {
        assertEquals(listOf("2/", "1/2", "4/"), plan.items.map { it.key })
        assertEquals(690, plan.items[0].start)
        assertNull(plan.items[2].start)
        assertEquals("s2", plan.find(1, 2)?.title)
        assertNull(plan.find(1))
        assertEquals(3, plan.left[0].task.id)
    }

    @Test
    fun queueByTimeThenChosenOrder() {
        assertEquals(listOf("1/2", "2/", "4/"), plan.queue().map { it.key })
        assertEquals(listOf("2/", "4/", "1/2"), plan.queue(listOf("2/", "4/", "1/2")).map { it.key })
        // Взятое после выбора порядка — в конце.
        assertEquals(listOf("2/", "1/2", "4/"), plan.queue(listOf("2/")).map { it.key })
    }

    @Test
    fun editsApplyAtOnce() {
        val done = plan.edited(2, JSONObject().put("status", "done"))
        assertTrue(done.find(2)!!.done)
        assertEquals(listOf("1/2", "4/"), done.queue().map { it.key })
        assertTrue(!done.edited(2, JSONObject().put("status", "open")).find(2)!!.done)
        val t = plan.find(1, 2)!!.task
        val step = plan.edited(1, stepsBody(t.steps.map { if (it.id == 2) it.copy(status = "done") else it }))
        assertTrue(step.find(1, 2)!!.done)
        assertEquals(1, step.find(1, 2)!!.task.stepsDone)
        // Шаг убрали — его нет и в плане; дело удалили — тоже.
        assertNull(plan.edited(1, stepsBody(t.steps.take(1))).find(1, 2))
        assertEquals(emptyList<PlanItem>(), plan.edited(3, JSONObject().put("status", "deleted")).left)
    }

    @Test
    fun snapshotRestoresDay() {
        val o = plan.snapshot()
        assertEquals("2027-01-02", o.getString("date"))
        val items = o.getJSONArray("items")
        assertEquals(3, items.length())
        assertEquals(2, items.getJSONObject(1).getInt("step"))
        assertTrue(items.getJSONObject(2).isNull("time"))
    }

    @Test
    fun eventsNowAndNext() {
        assertEquals("E2", plan.eventNow(4500)?.title)
        assertEquals("E3", plan.eventNext(4500)?.title)
        assertNull(plan.eventNow(10_000))
    }

    @Test
    fun texts() {
        assertEquals("1 ч 30 мин", durText(90))
        assertEquals("2 ч", durText(120))
        assertEquals("15 мин", durText(15))
        assertEquals("09:05", planTime(545))
        assertEquals("15:00", timerText(900_000, 0))
        assertEquals("0:01", timerText(500, 0))
    }
}
