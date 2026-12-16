package ru.harness.dela

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

// Варианты нового вида (M3 Expressive) — на выбор владельцу: главный экран и запись,
// светлая и тёмная тема. Имена: <вариант><номер>-<что>.png.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w392dp-h851dp-xhdpi")
class RedesignScreenshotTest {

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

    private val labels = listOf("Учёба", "Работа", "Преподавание", "Личное", "Дом", "От жены")
    private val recent = listOf("Дом", "Учёба", "Работа")
    private val noSend: (String, CaptureChoice) -> Unit = { _, _ -> }

    private fun shot(name: String, dark: Boolean = false, dynamic: Boolean = false, content: @Composable () -> Unit) {
        SphereColors.colorIds = mapOf("Учёба" to "9", "Работа" to "6", "Преподавание" to "2", "Личное" to "3", "Дом" to "5", "От жены" to "4")
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            DelaTheme(dark = dark, dynamic = dynamic) { content() }
        }
    }

    @Composable
    private fun frame(large: Boolean = false, content: @Composable () -> Unit) =
        NewFrame(tab = 0, onTab = {}, snackbar = SnackbarHostState(), fab = { CaptureFab({}, large) }, content = content)

    @Composable
    private fun overScrim(back: @Composable () -> Unit, sheet: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            back()
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            sheet()
        }
    }

    @Composable private fun nowA() = frame { NowA(busyDay(), null, NowActions(), {}) }
    @Composable private fun nowB() = frame { NowB(busyDay(), null, NowActions(), {}, initialSphere = "Преподавание") }
    @Composable private fun nowC() = frame(large = true) { NowC(busyDay(), null, NowActions(), {}, recent) }

    // --- A: списком по срочности
    @Test fun a1() = shot("A1-now") { nowA() }
    @Test fun a2() = shot("A2-now-dark", dark = true) { nowA() }
    @Test fun a3() = shot("A3-capture") {
        overScrim({ nowA() }) { CaptureA("купить батарейки и лампочку в коридор", recent, labels, noSend, {}, CaptureChoice(sphere = "Дом")) }
    }
    @Test fun a4() = shot("A4-capture-dark", dark = true) {
        overScrim({ nowA() }) { CaptureA("", recent, labels, noSend, {}) }
    }
    @Test fun a5() = shot("A5-capture-more") {
        overScrim({ nowA() }) { CaptureA("кружок по 3D-печати", recent, labels, noSend, {}, CaptureChoice(idea = true), initialMore = true) }
    }

    // --- B: плитки сфер
    @Test fun b1() = shot("B1-now") { nowB() }
    @Test fun b2() = shot("B2-now-dark", dark = true) { nowB() }
    @Test fun b3() = shot("B3-capture") {
        overScrim({ nowB() }) { CaptureB("купить батарейки и лампочку в коридор", recent, labels, noSend, {}, CaptureChoice(sphere = "Дом")) }
    }
    @Test fun b4() = shot("B4-capture-dark", dark = true) {
        overScrim({ nowB() }) { CaptureB("", recent, labels, noSend, {}) }
    }

    // --- C: фокус на главном деле
    @Test fun c1() = shot("C1-now") { nowC() }
    @Test fun c2() = shot("C2-now-dark", dark = true) { nowC() }
    @Test fun c3() = shot("C3-capture") {
        overScrim({ nowC() }) { CaptureC("купить батарейки и лампочку в коридор", recent, labels, noSend, {}, CaptureChoice(sphere = "Дом"), initialOptions = true) }
    }
    @Test fun c4() = shot("C4-capture-dark", dark = true) {
        overScrim({ nowC() }) { CaptureC("", recent, labels, noSend, {}) }
    }

    // --- Общее для всех вариантов
    @Test fun s1() = shot("S1-empty") {
        frame { NowA(NowData(today.toString(), busyDay().groups.map { it.copy(items = emptyList()) }, emptyList(), 5), null, NowActions(), {}) }
    }
    @Test fun s2() = shot("S2-swipe-done") { frame { NowA(busyDay(), null, NowActions(), {}, peekId = 4) } }
    @Test fun s3() = shot("S3-offline") {
        frame { NowA(busyDay(), "Нет сети — показан сохранённый список, записи отправлю позже", NowActions(), {}, pending = listOf("позвонить в сервис насчёт стиралки")) }
    }
    @Test fun s4() = shot("S4-wallpaper-color", dynamic = true) { nowA() }
}
