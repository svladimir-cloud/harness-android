package ru.harness.dela

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.harness.dela.widget.DelaGlanceTheme
import ru.harness.dela.widget.NowWidgetContent
import ru.harness.dela.widget.QuickWidgetContent
import java.time.LocalDate

// Скриншоты экранов и виджетов на тестовых данных — чтобы видеть интерфейс без телефона.
// Запуск: ./gradlew recordRoborazziDebug → app/build/outputs/roborazzi/*.png.
// Application — обычный: без WorkManager и статистики из DelaApp. Цвета — своя
// схема (dynamic = false), кроме снимка «из обоев».
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w392dp-h851dp-xhdpi")
class ScreenshotTest {

    private val today = LocalDate.now()
    private fun d(days: Long) = today.plusDays(days).toString()

    private fun task(id: Int, title: String, sphere: String, due: String? = null, time: String? = null, sub: String? = null, notes: String = "", attachments: Int = 0, wife: Boolean = false) =
        Task(id, title, sphere, sub, sub ?: sphere, due, time, notes, "open", wife, attachments)

    private fun busyDay() = NowData(
        today = today.toString(),
        groups = listOf(
            Group("wife", "От жены", listOf(task(1, "Купить корм собаке", "От жены", d(0), "18:00", wife = true))),
            Group("overdue", "Просрочено", listOf(
                task(2, "Проверить контрольные 10 класса", "Преподавание", d(-2), sub = "Гимназия"),
                task(3, "Отправить отчёт по проекту руководителю — с графиками и таблицей сравнения", "Работа", d(-1))
            )),
            Group("today", "Сегодня", listOf(
                task(4, "Переделать графики к статье", "Учёба", d(0), "17:00", attachments = 2),
                task(5, "Подготовить задачи для кружка", "Преподавание", d(0), "19:00", sub = "Кружки")
            )),
            Group("week", "Неделя", listOf(
                task(6, "ДЗ 04 по машинному обучению", "Учёба", d(3)),
                task(9, "Заказать фильтр для воды", "Дом", d(4)),
                task(10, "План занятий кружка на январь", "Преподавание", d(5), sub = "Кружки")
            )),
            Group("later", "Позже", listOf(task(11, "Подать заявку на конференцию", "Работа", d(12)))),
            Group("someday", "Без срока", listOf(task(7, "Разобрать полку", "Дом"), task(8, "найди статью про маятники", "Личное", notes = "Не разобрано автоматически (нужен агент).")))
        ),
        events = listOf(Event("Урок, 9 класс", System.currentTimeMillis() + 3_600_000, System.currentTimeMillis() + 6_300_000, false, "Преподавание", "Гимназия")),
        doneToday = 3
    )

    private fun emptyDay() = NowData(today.toString(), busyDay().groups.map { it.copy(items = emptyList()) }, emptyList(), 5)

    private val ideas = listOf(
        Idea(1, "Задача про маятник с подвижной точкой подвеса", "Преподавание", "олимпиада", "Преподавание · олимпиада"),
        Idea(2, "Кружок по Arduino для 7 класса", "Преподавание", null, "Преподавание"),
        Idea(3, "Термос в подарок", "Личное", "подарки", "Личное · подарки"),
        Idea(6, "Открытка из фанеры #подарки", "Дом", null, "Дом"),
        Idea(4, "Автоматически собирать отчёт из логов", "Работа", null, "Работа"),
        Idea(5, "Полка над столом из фанеры", "Дом", null, "Дом")
    )

    private val labels = listOf("Учёба", "Работа", "Преподавание", "Личное", "Дом", "От жены")
    private val recent = listOf("Дом", "Учёба", "Работа")

    private fun colors() {
        SphereColors.colorIds = mapOf("Учёба" to "9", "Работа" to "6", "Преподавание" to "2", "Личное" to "3", "Дом" to "5", "От жены" to "4")
    }

    private fun shot(name: String, dark: Boolean = false, dynamic: Boolean = false, content: @Composable () -> Unit) {
        colors()
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            DelaTheme(dark = dark, dynamic = dynamic) { content() }
        }
    }

    @Composable
    private fun frame(tab: Int = 0, content: @Composable () -> Unit) =
        AppFrame(tab = tab, onTab = {}, snackbar = SnackbarHostState(), fab = { if (tab == 0 || tab == 2) CaptureFab {} }, content = content)

    @Composable
    private fun now(data: NowData? = busyDay(), error: String? = null, pending: List<String> = emptyList(), sphere: String? = null, peekId: Int? = null, peek: androidx.compose.ui.unit.Dp = 120.dp, groups: Set<String> = setOf("today")) =
        frame { NowContent(data, false, error, NowActions(), {}, pending, initialSphere = sphere, peekId = peekId, peek = peek, openGroups = groups) }

    @Composable
    private fun overScrim(back: @Composable () -> Unit, sheet: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            back()
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            sheet()
        }
    }

    // Чат записи за сегодня: дело, идея, вопрос, очередь без сети, отменённое.
    private fun at(h: Int, m: Int) = today.atTime(h, m).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun chat() = listOf(
        ChatEntry("1", at(9, 12), "купить батарейки и лампочку в коридор", "done", "task", 21, "Купить батарейки и лампочку в коридор", "Дом", null, "Дом", d(0)),
        ChatEntry("2", at(9, 40), "кружок по 3D-печати для 7 класса", "done", "idea", 7, "Кружок по 3D-печати для 7 класса", "Преподавание", null, "Преподавание"),
        ChatEntry("3", at(10, 5), "встреча с руководителем", "question", note = "Во сколько встреча?"),
        ChatEntry("4", at(11, 30), "заказать фильтр для воды", "done", "task", 22, "Заказать фильтр для воды", "Дом", null, "Дом", cancelled = true),
        ChatEntry("5", at(12, 2), "позвонить в сервис насчёт стиралки", "pending"),
        ChatEntry("6", at(12, 10), "добавь к последнему делу: сначала купить батарейки", "done", "note", note = "📝 Заметка к «Купить батарейки и лампочку в коридор»: сначала купить батарейки")
    )

    @Composable
    private fun chatTab(entries: List<ChatEntry>, ctl: CaptureController = CaptureController(), open: Pair<String, CardEditor>? = null, ctx: String? = null) =
        frame(1) { ChatScreen(entries, ctl, recent, labels, {}, onSend = {}, onAction = { _, _ -> }, onMic = {}, openEditor = open, openContext = ctx) }

    // Правка дела и что видела модель (кнопка «к»).
    private val ctxJson = org.json.JSONObject()
        .put("model", "deepseek-flash")
        .put("prompt", "Похожие открытые дела (поиск по словам сообщения):\n#5 Гимназия: журнал (Личное)\n\nДела названной сферы:\n#12 Проверить работы (Гимназия)\n\nСообщение владельца: «задачу про журнал поменяй сферу на Гимназию и добавь заполнить до пятницы»")
        .put("reply", "{\"kind\":\"edit\",\"id\":5,\"sphere\":\"Гимназия\",\"note\":\"заполнить до пятницы\"}").toString()
    private fun edited() = listOf(
        chat()[0].copy(ctx = ctxJson),
        ChatEntry("7", at(12, 20), "задачу про журнал поменяй сферу на Гимназию и добавь заполнить до пятницы", "done", "edit", 5, note = "✎ Изменено: Гимназия: журнал · Гимназия", ctx = ctxJson)
    )

    @Composable
    private fun capture(ctl: CaptureController, entries: List<ChatEntry> = emptyList(), locked: Boolean = false) = overScrim({ now() }) {
        BottomSheetSurface { ChatContent(entries, ctl, recent, labels, onSend = {}, onAction = { _, _ -> }, onMic = {}, maxListHeight = 380.dp, readOnly = locked) }
    }

    // Сферы — вымышленный список в формате ответа /spheres.
    private val sphereJson = org.json.JSONObject(
        """{"spheres":["Учёба","ε","Преподавание","Личное","Дом"],"subspheres":{"Преподавание":["Гимназия","ФМШ","кружки ФМШ"]}}"""
    )

    @Composable
    private fun colorSettings() = frame(3) {
        SettingsContent(
            "https://203.0.113.10", {}, "0123456789abcdef0123456789abcdef", {}, {}, "phone", false, "", {}, {}, null, "0.1.7", {}, {},
            colors = sphereColorRows(sphereJson), colorOpen = "Преподавание (Гимназия)"
        )
    }

    @Composable
    private fun settings(cert: Boolean) = frame(3) {
        if (cert) SettingsContent("https://203.0.113.10", {}, "0123456789abcdef0123456789abcdef", {}, {}, null, true, "", {}, {}, "Файл выбран — введите пароль и нажмите «Сохранить»", "0.1.7", {}, {})
        else SettingsContent("", {}, "", {}, {}, null, false, "", {}, {}, null, "0.1.7", {}, {})
    }

    // --- «Сейчас»
    @Test fun now_busy() = shot("01-now-busy") { now() }
    @Test fun now_tile_open() = shot("01b-now-tile-open") { now(sphere = "Преподавание") }
    @Test fun now_swipe() = shot("01c-now-swipe-done") { now(peekId = 4) }
    @Test fun now_swipe_later() = shot("01d-now-swipe-tomorrow") { now(peekId = 4, peek = (-120).dp) }
    @Test fun now_both_lists() = shot("01e-now-today-and-overdue") { now(groups = setOf("today", "overdue")) }
    @Test fun task_sheet() = shot("02-task-sheet") {
        val t = busyDay().groups[2].items[0]
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "today", recent, labels, {}, { _, _ -> }, {}, {}) } }
    }
    @Test fun task_sheet_edit() = shot("02b-task-sheet-edit") {
        val t = busyDay().groups[1].items[0]
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "overdue", recent, labels, {}, { _, _ -> }, {}, {}, same = 3, initialTitle = "Проверить контрольные 10 и 11 класса") } }
    }
    // Повтор: одно и то же дело на несколько месяцев — видно просроченное и ближайшее, со значком.
    @Test fun now_repeats() = shot("01f-now-repeats") {
        val base = busyDay()
        val tax = (listOf(-20, 10, 40, 70)).mapIndexed { i, n -> task(30 + i, "Налог: чек за месяц", "Работа", d(n.toLong())) }
        now(base.copy(groups = base.groups + Group("later2", "Позже", tax)), sphere = "Работа", groups = setOf("overdue"))
    }
    @Test fun task_sheet_repeat() = shot("02c-task-sheet-repeat") {
        val t = busyDay().groups[2].items[0].copy(repeat = "month")
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "today", recent, labels, {}, { _, _ -> }, {}, {}) } }
    }
    // Шаги внутри дела: в списке — текущий шаг крупно; ждущее дело — в плитке «Жду».
    private val carSteps = listOf(Step(1, "Заполнить заявление", "done"), Step(2, "Получить ответ из мастерской", waitUntil = d(3), remindAt = "${d(3)}T10:00"), Step(3, "Забрать велосипед"))
    private fun stepsDay(): NowData {
        val base = busyDay()
        val report = base.groups[2].items[0].copy(steps = listOf(Step(1, "Собрать цифры за месяц"), Step(2, "Написать выводы")), step = Step(1, "Собрать цифры за месяц"))
        val car = task(40, "Починить велосипед", "Личное").copy(steps = carSteps, step = carSteps[1], stepsDone = 1, waitUntil = d(3))
        return base.copy(groups = base.groups.map { g -> if (g.key == "today") g.copy(items = listOf(report) + g.items.drop(1)) else g } + Group("waiting", "Жду", listOf(car)))
    }
    @Test fun now_steps() = shot("01g-now-steps") { now(stepsDay(), groups = setOf("today", "waiting")) }
    @Test fun task_sheet_steps() = shot("02d-task-sheet-steps") {
        val t = stepsDay().groups.last().items[0]
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "waiting", recent, labels, {}, { _, _ -> }, {}, {}) } }
    }
    @Test fun task_sheet_breakdown() = shot("02e-task-sheet-breakdown") {
        val t = task(41, "Подготовить поход", "Личное")
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "someday", recent, labels, {}, { _, _ -> }, {}, {},
            breakdown = Breakdown(steps = listOf("Выбрать маршрут на карте", "Собрать список вещей", "Купить продукты"))) } }
    }
    @Test fun task_sheet_breakdown_loading() = shot("02f-task-sheet-breakdown-loading") {
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(task(41, "Подготовить поход", "Личное"), "someday", recent, labels, {}, { _, _ -> }, {}, {}, breakdown = Breakdown(loading = true)) } }
    }
    @Test fun task_sheet_breakdown_error() = shot("02g-task-sheet-breakdown-error") {
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(task(41, "Подготовить поход", "Личное"), "someday", recent, labels, {}, { _, _ -> }, {}, {}, breakdown = Breakdown(error = "Модель недоступна — напишите шаги сами")) } }
    }
    @Test fun idea_sheet() = shot("05d-idea-sheet") {
        overScrim({ frame(2) { IdeasContent(ideas, "", {}, null, {}, {}) } }) { BottomSheetSurface { IdeaSheetContent(ideas[0], recent, labels, {}, {}, {}, {}) } }
    }
    @Test fun now_empty() = shot("03-now-empty") { now(emptyDay()) }
    @Test fun now_offline_pending() = shot("04-now-offline-pending") {
        now(error = "Нет сети — показан сохранённый список, записи отправлю позже", pending = listOf("позвонить в сервис насчёт стиралки", "идея: опрос учеников про формат кружка"))
    }

    // --- Идеи
    @Test fun ideas() = shot("05-ideas") { frame(2) { IdeasContent(ideas, "", {}, null, {}, {}) } }
    @Test fun ideas_tag() = shot("05d-ideas-tag") { frame(2) { IdeasContent(ideas, "", {}, null, {}, {}, initialTag = "подарки") } }
    @Test fun ideas_filtered() = shot("05b-ideas-sphere") { frame(2) { IdeasContent(ideas, "", {}, null, {}, {}, initialSphere = "Преподавание") } }
    @Test fun ideas_empty() = shot("05c-ideas-empty") { frame(2) { IdeasContent(emptyList(), "", {}, null, {}, {}) } }

    // --- Запись: чат
    @Test fun chat_empty() = shot("06-chat-empty") { chatTab(emptyList()) }
    @Test fun chat_cards() = shot("06a-chat-cards") { chatTab(chat()) }
    @Test fun chat_sphere_editor() = shot("06b-chat-sphere-editor") { chatTab(chat().take(1), open = "1" to CardEditor.Sphere) }
    @Test fun chat_due_editor() = shot("06c-chat-due-editor") { chatTab(chat().take(1), open = "1" to CardEditor.Due) }
    @Test fun chat_text_editor() = shot("06d-chat-text-editor") { chatTab(chat().take(2), open = "2" to CardEditor.Text) }
    @Test fun chat_sending() = shot("06e-chat-sending") { chatTab(chat().take(1) + ChatEntry("9", at(12, 30), "переделать графики к статье к пятнице", "sending")) }
    @Test fun capture_typed() = shot("07-capture") { capture(CaptureController("купить батарейки и лампочку в коридор"), chat().take(2)) }
    @Test fun capture_idea() = shot("07a-capture-idea") { capture(CaptureController("кружок по 3D-печати", idea = true)) }
    @Test fun capture_question() = shot("07b-capture-question") { capture(CaptureController().apply { question = "Во сколько встреча?" }, chat().drop(2).take(1)) }
    // Вопрос о расписании — ответ текстом, без карточки дела.
    @Test fun capture_answer() = shot("07f-capture-answer") {
        capture(CaptureController(), listOf(ChatEntry("5", at(15, 47), "Посмотри по расписанию, когда сегодня последняя пара по сетям", "done", kind = "answer", note = "Последняя пара сегодня — «Безопасность сетей», 15:20–16:50.")))
    }
    @Test fun capture_listening() = shot("07c-capture-listening") { capture(CaptureController("Купить батарейки и").apply { listening = true }) }
    @Test fun capture_voice_unavailable() = shot("07d-capture-voice-unavailable") { capture(CaptureController().apply { error = "Распознавание речи на телефоне недоступно — наберите текст" }) }

    // --- Настройки
    @Test fun settings_first_run() = shot("08-settings-empty") { settings(false) }
    @Test fun settings_cert_picked() = shot("09-settings-cert") { settings(true) }
    @Test fun settings_colors() = shot("09b-settings-colors") { colorSettings() }
    @Test fun settings_colors_dark() = shot("09c-settings-colors-dark", dark = true) { colorSettings() }

    // --- Тёмная тема и цвет из обоев
    @Test fun now_dark() = shot("10-now-dark", dark = true) { now(sphere = "Учёба") }
    @Test fun chat_dark() = shot("11-chat-dark", dark = true) { chatTab(chat()) }
    @Test fun capture_locked() = shot("07e-capture-locked") { capture(CaptureController(), chat().take(1), locked = true) }
    @Test fun chat_note() = shot("06g-chat-note") { chatTab(chat().takeLast(1)) }
    @Test fun chat_context() = shot("06h-chat-context") { chatTab(edited()) }
    @Test fun chat_context_open() = shot("06i-chat-context-open") {
        overScrim({ chatTab(edited()) }) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                        androidx.compose.material3.Text("Что видела модель", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                        ContextBody(ctxJson)
                    }
                }
            }
        }
    }
    // Два круга: модель попросила расписание, затем ответила; у каждого — токены и цена.
    private val ctxRounds = org.json.JSONObject()
        .put("model", "deepseek-flash").put("tokens", 5300).put("rub", 0.0069)
        .put("system", "Ты разбираешь короткие сообщения владельца…\nВиды ответа: …").put("systemTokens", 1650).put("systemRub", 0.0021)
        .put("rounds", org.json.JSONArray()
            .put(org.json.JSONObject().put("prompt", "Открытые дела с теми же словами: не найдено\n\nСообщение владельца: «когда последняя пара по сетям?»").put("reply", "{\"kind\":\"lookup\",\"need\":\"schedule\",\"from\":\"2026-12-19\",\"to\":\"2026-12-31\",\"query\":\"сет\"}").put("tokens", 2100).put("rub", 0.0027))
            .put(org.json.JSONObject().put("prompt", "Расписание, которое ты попросил (2026-12-19 — 2026-12-31, только «сет»):\nсб 26.12 12:05–13:35 — Безопасность сетей\n\nСообщение владельца: «когда последняя пара по сетям?»").put("reply", "{\"kind\":\"answer\",\"text\":\"Последняя пара по сетям — 26.12, 12:05–13:35.\"}").put("tokens", 3200).put("rub", 0.0042))).toString()
    @Test fun chat_context_rounds() = shot("06j-chat-context-rounds") {
        overScrim({ chatTab(edited()) }) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                        androidx.compose.material3.Text("Что видела модель", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                        ContextBody(ctxRounds)
                    }
                }
            }
        }
    }
    // Вкладка «День»: события, дела со временем, повторение, сделанное, линия «сейчас».
    private fun at(day: String, h: Int, m: Int = 0): Long =
        java.time.LocalDate.parse(day).atTime(h, m).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun dayCal(day: String) = DayCal(
        events = listOf(
            Event("ИИИБ-21 лек", at(day, 9, 0), at(day, 10, 30), false, "Учёба", null, "ауд. 305", "Дисциплина: Безопасность сетей", "Учёба",
                tasks = listOf(EventTask(91, "Распечатать задания", "Учёба", null), EventTask(92, "Взять флешку", "Учёба", null))),
            Event("Урок, 9 класс", at(day, 12, 5), at(day, 12, 50), false, "Преподавание", "Гимназия", label = "Гимназия"),
            Event("Созвон по проекту", at(day, 12, 30), at(day, 13, 30), false, "Работа", null, label = "Работа"),
            Event("Каникулы", at(day, 0), at(day, 0) + 86_400_000, true, null, null)
        ),
        repeats = listOf(RepeatV("Полить цветы", "Дом", null, "20:00", 9)),
        done = listOf(task(30, "Позвонить в сервис", "Дом", day, "11:00").copy(status = "done")),
        loaded = true
    )
    @Test fun day_tab() = shot("19-day") {
        val day = today.toString()
        frame(4) {
            DayContent(day, day, busyDay().groups.flatMap { it.items }.filter { it.due == day }, dayCal(day), null, 15 * 60 + 40,
                {}, {}, {}, {}, {}, {})
        }
    }
    @Test fun day_tab_dark() = shot("19b-day-dark", dark = true) {
        val day = today.toString()
        frame(4) { DayContent(day, day, busyDay().groups.flatMap { it.items }.filter { it.due == day }, dayCal(day), null, 15 * 60 + 40, {}, {}, {}, {}, {}, {}) }
    }
    // Без сети: сохранённый день и пометка; обновление — тонкая полоса под заголовком.
    @Test fun day_tab_offline() = shot("19c-day-offline") {
        val day = today.toString()
        frame(4) { DayContent(day, day, busyDay().groups.flatMap { it.items }.filter { it.due == day }, dayCal(day), "Нет сети — показан сохранённый календарь", 15 * 60 + 40, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun day_tab_refreshing() = shot("19d-day-refreshing") {
        val day = today.toString()
        frame(4) { DayContent(day, day, busyDay().groups.flatMap { it.items }.filter { it.due == day }, dayCal(day), null, 15 * 60 + 40, {}, {}, {}, {}, {}, {}, refreshing = true) }
    }
    // План дня и «Одно дело» (как в вебе).
    private fun plan(day: String, event: Boolean = false, left: Boolean = false): DayPlan {
        val steps = listOf(Step(1, "Набросать план", "done"), Step(2, "Написать введение"), Step(3, "Подобрать рисунки"))
        val art = task(50, "Статья для сборника", "Работа").copy(steps = steps, step = steps[1], stepsDone = 1)
        val now = System.currentTimeMillis()
        return DayPlan(day, listOf(
            PlanItem(art, null, "10:30", 90, false),
            PlanItem(task(2, "Проверить контрольные 10 класса", "Преподавание", d(-2), sub = "Гимназия"), null, "14:00", 60, false),
            PlanItem(task(51, "Убрать в кладовке", "Дом").copy(steps = listOf(Step(1, "Вынести коробки")), step = Step(1, "Вынести коробки")), Step(1, "Вынести коробки"), "16:00", 30, false),
            PlanItem(task(7, "Разобрать полку", "Дом"), null, null, 60, false),
            PlanItem(task(52, "Позвонить в сервис", "Личное").copy(status = "done"), null, "15:15", 30, true)
        ), if (left) listOf(PlanItem(task(8, "Найти статью про маятники", "Личное"), null, null, 60, false)) else emptyList(),
            listOf(Event("Созвон по проекту", now + 80 * 60_000, now + 140 * 60_000, false, "Работа", null)) +
                if (event) listOf(Event("Семинар по физике", now - 20 * 60_000, now + 25 * 60_000, false, "Учёба", null, "ауд. 212")) else emptyList())
    }
    @Composable
    private fun planDay(day: String, left: Boolean = false) = DayContent(day, day, busyDay().groups.flatMap { it.items }.filter { it.due == day }, dayCal(day), null, 15 * 60 + 40, {}, {}, {}, {}, {}, {},
        plan = plan(day, left = left), onPick = {}, onFocus = {})
    @Composable
    private fun focus(p: DayPlan?, timer: Boolean = false, skipped: String? = null, error: String? = null) = System.currentTimeMillis().let { now ->
        FocusContent(p, error, now, if (timer) now + 872_000 else 0, emptyList(), skipped, FocusActions(), {})
    }
    @Test fun day_plan() = shot("21-day-plan") { frame(4) { planDay(today.toString(), left = true) } }
    @Test fun day_plan_dark() = shot("21b-day-plan-dark", dark = true) { frame(4) { planDay(today.toString()) } }
    @Test fun day_pick() = shot("21c-day-pick") {
        overScrim({ frame(4) { planDay(today.toString()) } }) { BottomSheetSurface { PickContent(stepsDay().groups.filter { it.key != "waiting" }.flatMap { it.items }.take(7), plan(today.toString()), false, { _, _ -> }) } }
    }
    @Test fun day_plan_item() = shot("21d-day-plan-item") {
        overScrim({ frame(4) { planDay(today.toString()) } }) { BottomSheetSurface { PlanItemSheet(plan(today.toString()).items[2], false, {}, {}, {}, {}, {}) } }
    }
    @Test fun focus_step() = shot("22-focus") { frame(4) { focus(plan(today.toString()), timer = true) } }
    @Test fun focus_event() = shot("22b-focus-event") { frame(4) { focus(plan(today.toString(), event = true)) } }
    @Test fun focus_empty() = shot("22c-focus-empty") { frame(4) { focus(DayPlan(today.toString(), emptyList(), emptyList(), emptyList())) } }
    @Test fun focus_dark() = shot("22d-focus-dark", dark = true) { frame(4) { focus(plan(today.toString(), event = true).let { it }, skipped = null) } }
    @Test fun focus_error() = shot("22e-focus-error") { frame(4) { focus(null, error = "Нет сети — календарь не обновился") } }
    // Карточка мероприятия: нажатие на событие под заголовком «Сейчас».
    @Test fun event_sheet() = shot("05l-event-sheet") {
        val e = Event("ИИИБ-21 лек", System.currentTimeMillis() + 3_600_000, System.currentTimeMillis() + 9_000_000, false, "Учёба", null,
            "ауд. 305", "Дисциплина: Безопасность сетей\nПреподаватель: Петров П. П.\nКурс: https://example.org/course", "Учёба",
            id = "i1", repeat = "каждую неделю: вт, чт")
        overScrim({ now() }) { BottomSheetSurface { EventSheetContent(e, {}) } }
    }
    // Своё мероприятие: поля правятся, «Повтор», прикреплённые дела.
    @Test fun event_sheet_edit() = shot("05m-event-edit") {
        val e = Event("Совещание кафедры", System.currentTimeMillis() + 3_600_000, System.currentTimeMillis() + 9_000_000, false, "Учёба", null,
            "ауд. 214", "Взять отчёт за семестр", "Учёба", id = "g1", editable = true, notesEditable = true, repeat = "раз в 2 недели: пн",
            tasks = listOf(EventTask(7, "Распечатать повестку", "Учёба", null), EventTask(8, "Собрать подписи", "Учёба", null)))
        overScrim({ now() }) { BottomSheetSurface { EventSheetContent(e, {}, listOf("Учёба", "Личное"), labels) } }
    }
    // Удаление повторяющегося дела: выбор, как в Google Календаре.
    @Test fun scope_delete() = shot("05k-scope-delete") {
        overScrim({ now() }) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                        androidx.compose.material3.Text(scopeTitle("delete"), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))
                        ScopeChoice("delete") {}
                    }
                }
            }
        }
    }
    @Test fun chat_failed() = shot("06f-chat-failed") { chatTab(chat().take(1) + ChatEntry("8", at(12, 40), "очень длинная запись", "failed")) }
    @Test fun capture_dark() = shot("11b-capture-dark", dark = true) { capture(CaptureController(), chat().take(2)) }
    @Test fun ideas_dark() = shot("12-ideas-dark", dark = true) { frame(2) { IdeasContent(ideas, "", {}, null, {}, {}) } }
    @Test fun settings_dark() = shot("13-settings-dark", dark = true) { settings(true) }
    @Test fun task_sheet_dark() = shot("14-task-sheet-dark", dark = true) {
        val t = busyDay().groups[1].items[0]
        overScrim({ now() }) { BottomSheetSurface { TaskSheetContent(t, "overdue", recent, labels, {}, { _, _ -> }, {}, {}) } }
    }
    @Test fun now_wallpaper() = shot("15-now-wallpaper-color", dynamic = true) { now() }

    // --- Виджеты: Glance → RemoteViews → View, как на главном экране телефона.
    private class TestWidget(val content: @Composable () -> Unit) : GlanceAppWidget() {
        override suspend fun provideGlance(context: Context, id: GlanceId) {
            provideContent { content() }
        }
    }

    @OptIn(ExperimentalGlanceApi::class)
    // Значок приложения: круглая маска, на светлых и тёмных обоях, и одноцветный (тематический).
    @Test fun app_icon() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val size = 216
        val bmp = Bitmap.createBitmap(size * 3 + 64, size + 32, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFB9C7D6.toInt())
        canvas.drawRect(size + 32f, 0f, size * 2 + 48f, size + 32f, android.graphics.Paint().apply { color = 0xFF20262A.toInt() })
        fun draw(x: Int, layers: List<Int>, tint: Int? = null) {
            val path = android.graphics.Path().apply { addCircle(x + size / 2f, 16 + size / 2f, size / 2f, android.graphics.Path.Direction.CW) }
            canvas.save(); canvas.clipPath(path)
            if (tint != null) canvas.drawColor(0xFF2C3230.toInt())
            // Лаунчер показывает центральные 72 из 108 dp: слой рисуем крупнее маски.
            val big = size * 108 / 72
            val off = (big - size) / 2
            layers.forEach { id ->
                val d = ctx.getDrawable(id)!!.mutate()
                if (tint != null) d.setTint(tint)
                d.setBounds(x - off, 16 - off, x - off + big, 16 - off + big); d.draw(canvas)
            }
            canvas.restore()
        }
        val both = listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)
        draw(16, both)
        draw(size + 40, both)
        draw(size * 2 + 48, listOf(R.drawable.ic_launcher_monochrome), tint = 0xFFA3F2DA.toInt())
        bmp.captureRoboImage("build/outputs/roborazzi/18-app-icon.png")
    }

    private fun widgetShot(name: String, widthDp: Int, heightDp: Int, night: Boolean = false, content: @Composable () -> Unit) {
        colors()
        if (night) RuntimeEnvironment.setQualifiers("+night")
        val ctx: Context = RuntimeEnvironment.getApplication()
        val rv = runBlocking { TestWidget(content).compose(ctx, size = DpSize(widthDp.dp, heightDp.dp)) }
        val density = ctx.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        val host = FrameLayout(ctx)
        val view = rv.apply(ctx, host)
        host.addView(view)
        // Подложка — как обои рабочего стола.
        host.setBackgroundColor(if (night) 0xFF20262A.toInt() else 0xFFB9C7D6.toInt())
        host.setPadding((12 * density).toInt(), (12 * density).toInt(), (12 * density).toInt(), (12 * density).toInt())
        val spec = { px: Int -> View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY) }
        val pad = (24 * density).toInt()
        host.measure(spec(w + pad), spec(h + pad))
        host.layout(0, 0, w + pad, h + pad)
        host.measure(spec(w + pad), spec(h + pad))
        host.layout(0, 0, w + pad, h + pad)
        val bmp = Bitmap.createBitmap(w + pad, h + pad, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bmp))
        bmp.captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun widget_now() = widgetShot("16-widget-now", 320, 260) { DelaGlanceTheme(dynamic = false) { NowWidgetContent(busyDay(), true, 1, lazy = false) } }
    @Test fun widget_now_steps() = widgetShot("16d-widget-now-steps", 320, 520) { DelaGlanceTheme(dynamic = false) { NowWidgetContent(stepsDay(), true, 1, lazy = false) } }
    @Test fun widget_now_empty() = widgetShot("16b-widget-now-empty", 320, 180) { DelaGlanceTheme(dynamic = false) { NowWidgetContent(emptyDay(), true, 0) } }
    @Test fun widget_now_dark() = widgetShot("16c-widget-now-dark", 320, 260, night = true) { DelaGlanceTheme(dynamic = false) { NowWidgetContent(busyDay(), true, 0, lazy = false) } }
    @Test fun widget_quick() = widgetShot("17-widget-quick", 360, 64) { DelaGlanceTheme(dynamic = false) { QuickWidgetContent() } }

    // «Сделано: N» → список сделанного; второе дело раскрыто — срок, заметка, «Вернуть».
    private fun doneItems() = listOf(
        Task(30, "Сдать ведомость", "Преподавание", "ФМШ", "ФМШ", today.toString(), "12:00", "", "done", false, 0,
            doneAt = today.atTime(13, 40).atZone(java.time.ZoneId.systemDefault()).toInstant().toString()),
        Task(31, "Записаться к врачу", "Личное", null, "Личное", d(-1), null, "Терапевт, кабинет 12", "done", false, 0,
            doneAt = today.minusDays(1).atTime(9, 15).atZone(java.time.ZoneId.systemDefault()).toInstant().toString()),
        Task(32, "Купить батарейки", "Дом", null, "Дом", null, null, "", "done", false, 0,
            doneAt = today.minusDays(3).atTime(18, 2).atZone(java.time.ZoneId.systemDefault()).toInstant().toString())
    )
    @Test fun done_sheet() = shot("20-done-sheet") {
        overScrim({ now() }) { BottomSheetSurface { DoneSheetContent(doneItems(), null, today.toString(), initialOpen = 31) {} } }
    }
    @Test fun done_sheet_dark() = shot("20b-done-sheet-dark", dark = true) {
        overScrim({ now() }) { BottomSheetSurface { DoneSheetContent(doneItems(), null, today.toString()) {} } }
    }
}
