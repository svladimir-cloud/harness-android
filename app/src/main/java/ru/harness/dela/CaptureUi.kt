package ru.harness.dela

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.harness.dela.widget.RefreshWorker
import java.time.Instant

// Поле ввода чата записи — общее для вкладки «Запись» и окна быстрой записи
// (виджет, ярлык, «Поделиться», голосовой помощник). Над полем ничего не
// выбирается: разбирает сервер, поправить — в карточке (Chat.kt).
class CaptureController(initial: String = "", idea: Boolean = false) {
    var text by mutableStateOf(initial)
    var busy by mutableStateOf(false)
    // Кнопка «💡 Идея» виджета: эта запись — идеей, без разбора дела.
    var idea by mutableStateOf(idea)
    // Сервер переспросил: ответ уйдёт с clarify.
    var question by mutableStateOf<String?>(null)
    var clarify by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    // Идёт распознавание речи: текст в поле обновляется по ходу.
    var listening by mutableStateOf(false)
    // Увеличить — поле получит фокус и откроется клавиатура.
    var focusTick by mutableIntStateOf(0)

    // Отправить: запись сразу появляется в чате, ответ сервера превращает её в
    // карточку. Без сети — в очередь телефона (карточка — когда уйдёт). Ошибка
    // сервера — текст возвращается в поле. true — запись принята.
    suspend fun send(context: Context, source: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || busy) return false
        busy = true
        error = null
        val started = System.currentTimeMillis()
        // Ключ и время записи — до первой попытки: без сети запись уйдёт позже с ними же.
        val key = Outbox.newKey()
        val writtenAt = Instant.now().toString()
        val asKind = if (idea) "idea" else null
        val wasClarify = clarify
        ChatLog.add(context, ChatEntry(key, System.currentTimeMillis(), t, "sending"))
        text = ""
        try {
            val r = Api(context).capture(t, wasClarify, key = key, writtenAt = writtenAt, asKind = asKind)
            Usage.log(context, "capture.sent", "source" to source, "idea" to idea, "kind" to r.kind, "ms" to (System.currentTimeMillis() - started), "fallback" to r.fallback, "clarified" to (wasClarify != null), "chat" to true)
            ChatLog.update(context, key) { it.withResult(r) }
            if (r.kind == "unclear") {
                question = r.question
                clarify = r.clarify
            } else {
                question = null; clarify = null; idea = false
                r.task?.let { Prefs.rememberSphere(context, it.label) }
            }
            RefreshWorker.refreshNow(context)
            return true
        } catch (e: Exception) {
            if (Outbox.isOffline(e)) {
                // Без сети — запись на телефоне, уйдёт сама.
                Outbox.addCapture(context, wasClarify?.let { "$it\nУточнение: $t" } ?: t, key, writtenAt, asKind)
                Usage.log(context, "capture.queued", "source" to source, "chat" to true)
                ChatLog.update(context, key) { it.copy(state = "pending") }
                question = null; clarify = null; idea = false
                RefreshWorker.refreshWidget(context)
                return true
            }
            Usage.log(context, "capture.error", "source" to source, "chat" to true)
            ChatLog.remove(context, key)
            text = t
            // На экране блокировки — без подробностей соединения (адрес, сертификат).
            error = if (isLocked(context)) "Не удалось отправить — разблокируйте телефон и попробуйте ещё раз" else e.message ?: "Не удалось отправить"
            return false
        } finally {
            busy = false
        }
    }
}

fun appendSpoken(current: String, spoken: String): String =
    if (current.isBlank()) spoken.trim().replaceFirstChar { it.uppercase() } else "${current.trimEnd()} ${spoken.trim()}"
