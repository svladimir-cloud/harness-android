package ru.harness.dela

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

// Скриншоты экранов на тестовых данных — чтобы видеть интерфейс без телефона.
// Запуск: ./gradlew recordRoborazziDebug → app/build/outputs/roborazzi/*.png.
// Application — обычный: без WorkManager и статистики из DelaApp.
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
            Group("week", "Неделя", listOf(task(6, "ДЗ 04 по машинному обучению", "Учёба", d(3)))),
            Group("later", "Позже", emptyList()),
            Group("someday", "Без срока", listOf(task(7, "Разобрать полку", "Дом"), task(8, "найди статью про маятники", "Личное", notes = "Не разобрано автоматически (нужен агент).")))
        ),
        events = listOf(Event("Урок, 9 класс", System.currentTimeMillis() + 3_600_000, System.currentTimeMillis() + 6_300_000, false, "Преподавание", "Гимназия")),
        doneToday = 3
    )

    private val labels = listOf("Учёба", "Работа", "Преподавание", "Личное", "Дом", "От жены")

    private fun shot(name: String, content: @Composable () -> Unit) {
        SphereColors.colorIds = mapOf("Учёба" to "9", "Работа" to "6", "Преподавание" to "2", "Личное" to "3", "Дом" to "5", "От жены" to "4")
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            MaterialTheme(colorScheme = delaColors()) { content() }
        }
    }

    @Composable
    private fun frame(tab: Int, content: @Composable () -> Unit) =
        AppFrame(tab = tab, onTab = {}, onFeedback = {}, snackbar = SnackbarHostState(), content = content)

    private val noCapture: @Composable () -> Unit = { InlineCapture(onDone = {}, snackbar = SnackbarHostState()) }

    @Test
    fun now_busy() = shot("01-now-busy") {
        frame(0) { NowContent(busyDay(), false, null, labels, noCapture, NowActions()) }
    }

    @Test
    fun now_expanded_task() = shot("02-now-task-actions") {
        frame(0) { NowContent(busyDay(), false, null, labels, noCapture, NowActions(), initialShowSomeday = true, initialExpanded = 4) }
    }

    @Test
    fun now_empty() = shot("03-now-empty") {
        val empty = NowData(today.toString(), busyDay().groups.map { it.copy(items = emptyList()) }, emptyList(), 5)
        frame(0) { NowContent(empty, false, null, labels, noCapture, NowActions()) }
    }

    @Test
    fun now_offline() = shot("04-now-offline") {
        frame(0) { NowContent(busyDay(), false, "Нет связи с сервером", labels, noCapture, NowActions()) }
    }

    @Test
    fun now_offline_pending() = shot("04b-now-offline-pending") {
        frame(0) {
            NowContent(
                busyDay(), false, "Нет сети — показан сохранённый список, записи отправлю позже", labels, noCapture, NowActions(),
                pending = listOf("позвонить в сервис насчёт стиралки", "идея: опрос учеников про формат кружка")
            )
        }
    }

    @Test
    fun ideas() = shot("05-ideas") {
        val list = listOf(
            Idea(1, "Задача про маятник с подвижной точкой подвеса", "Преподавание", "олимпиада", "Преподавание · олимпиада"),
            Idea(2, "Кружок по Arduino для 7 класса", "Преподавание", null, "Преподавание"),
            Idea(3, "Термос в подарок", "Личное", "подарки", "Личное · подарки"),
            Idea(4, "Автоматически собирать отчёт из логов", "Работа", null, "Работа")
        )
        frame(1) { IdeasContent(list, "", {}, null, {}) }
    }

    @Test
    fun capture_dialog() = shot("06-capture") {
        Box(Modifier.fillMaxSize()) { CaptureCard(initial = "руководитель: переделать графики к пятнице", source = "widget", onClose = {}) }
    }

    @Test
    fun capture_with_options() = shot("06b-capture-options") {
        Box(Modifier.fillMaxSize()) {
            CaptureCard(
                initial = "кружок по 3D-печати для 7 класса", source = "widget", onClose = {},
                initialChoice = CaptureChoice(idea = true, sphere = "Преподавание"), labels = labels
            )
        }
    }

    @Test
    fun now_typing() = shot("01b-now-typing") {
        frame(0) {
            NowContent(busyDay(), false, null, labels, {
                InlineCapture(onDone = {}, snackbar = SnackbarHostState(), labels = labels, initialText = "купить батарейки", initialChoice = CaptureChoice(sphere = "Дом"))
            }, NowActions())
        }
    }

    @Test
    fun capture_question() = shot("07-capture-question") {
        Box(Modifier.fillMaxSize()) { CaptureCard(initial = "", source = "widget", onClose = {}, initialQuestion = "Во сколько встреча?") }
    }

    @Test
    fun settings_first_run() = shot("08-settings-empty") {
        frame(2) { SettingsContent("", {}, "", {}, {}, null, false, "", {}, {}, null, "0.1.7", {}) }
    }

    @Test
    fun settings_cert_picked() = shot("09-settings-cert") {
        frame(2) { SettingsContent("https://203.0.113.10", {}, "0123456789abcdef0123456789abcdef", {}, {}, null, true, "", {}, {}, "Файл выбран — введите пароль и нажмите «Сохранить»", "0.1.7", {}) }
    }
}
