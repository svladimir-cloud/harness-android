package ru.harness.dela

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.glance.appwidget.updateAll
import org.json.JSONArray
import org.json.JSONObject
import ru.harness.dela.widget.NowWidget
import java.time.Instant
import java.util.UUID

// Офлайн-очередь: записи и действия, которые не ушли на сервер, хранятся на
// телефоне и отправляются сами, когда появится сеть (SyncWorker).
// Запись: key — сервер не создаст дубль при повторе; writtenAt — «завтра»
// считается от момента записи; noQuestions — фону не у кого спросить.
object Outbox {
    const val KEY = "outbox"
    private val lock = Any()

    data class Item(val id: String, val type: String, val text: String, val taskId: Int, val body: String, val writtenAt: String) {
        fun json(): JSONObject = JSONObject().put("id", id).put("type", type).put("text", text).put("taskId", taskId).put("body", body).put("writtenAt", writtenAt)
        companion object {
            fun from(o: JSONObject) = Item(o.optString("id"), o.optString("type"), o.optString("text"), o.optInt("taskId"), o.optString("body"), o.optString("writtenAt"))
        }
    }

    fun newKey(): String = "c" + UUID.randomUUID().toString().replace("-", "").take(24)

    fun all(context: Context): List<Item> = synchronized(lock) {
        val arr = runCatching { JSONArray(Prefs.plain(context).getString(KEY, "[]")) }.getOrDefault(JSONArray())
        (0 until arr.length()).map { Item.from(arr.getJSONObject(it)) }
    }

    private fun save(context: Context, items: List<Item>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.json()) }
        Prefs.plain(context).edit().putString(KEY, arr.toString()).commit()
    }

    fun pendingCaptures(context: Context): List<String> = all(context).filter { it.type == "capture" }.map { it.text }

    // kick = false — запись ещё отправляется из окна: очередь — страховка на случай,
    // если отправку оборвут (окно смахнули, процесс закрылся). Повтор с тем же ключом
    // сервер не задваивает.
    fun addCapture(context: Context, text: String, key: String = newKey(), writtenAt: String = Instant.now().toString(), asKind: String? = null, kick: Boolean = true) {
        val opts = JSONObject()
        asKind?.let { opts.put("as", it) }
        synchronized(lock) { save(context, all(context).filterNot { it.id == key } + Item(key, "capture", text, 0, opts.toString(), writtenAt)) }
        if (kick) SyncWorker.kick(context)
    }

    fun has(context: Context, id: String): Boolean = all(context).any { it.id == id }

    // Жалоба «Неудобно?»: теряться не должна, даже без сети.
    fun addFeedback(context: Context, text: String, screen: String) {
        synchronized(lock) { save(context, all(context) + Item(newKey(), "feedback", text, 0, screen, Instant.now().toString())) }
        SyncWorker.kick(context)
    }

    // Правка дела (готово, перенос, сфера, удаление). Возвращает id — для отмены.
    fun addPatch(context: Context, taskId: Int, body: JSONObject): String {
        val id = newKey()
        // Шаги — всегда весь список: новый заменяет ещё не отправленный (иначе шаги без номера
        // ушли бы дважды и задвоились бы на сервере).
        val onlySteps = { p: String -> runCatching { JSONObject(p).let { it.has("steps") && it.length() == 1 } }.getOrDefault(false) }
        synchronized(lock) {
            val keep = if (body.has("steps") && body.length() == 1) all(context).filterNot { it.type == "patch" && it.taskId == taskId && onlySteps(it.body) } else all(context)
            save(context, keep + Item(id, "patch", "", taskId, body.toString(), Instant.now().toString()))
        }
        SyncWorker.kick(context)
        return id
    }

    fun hasSteps(context: Context, taskId: Int): Boolean = synchronized(lock) {
        all(context).any { it.type == "patch" && it.taskId == taskId && runCatching { JSONObject(it.body).has("steps") }.getOrDefault(false) }
    }

    // Сервер принял весь список шагов дела — старые неотправленные списки больше не нужны.
    fun dropSteps(context: Context, taskId: Int) = synchronized(lock) {
        save(context, all(context).filterNot { it.type == "patch" && it.taskId == taskId && runCatching { JSONObject(it.body).let { b -> b.has("steps") && b.length() == 1 } }.getOrDefault(false) })
    }

    // Отменить ещё не отправленное (кнопка «Отменить» без сети).
    fun remove(context: Context, id: String): Boolean = synchronized(lock) {
        val list = all(context)
        save(context, list.filterNot { it.id == id })
        list.any { it.id == id }
    }

    internal fun drop(context: Context, id: String) = synchronized(lock) { save(context, all(context).filterNot { it.id == id }) }

    // Ошибка сети (нет ответа сервера) — повод отложить, а не потерять.
    fun isOffline(e: Throwable): Boolean = (e is ApiException && e.status == 0) || e is java.io.IOException
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!Prefs.configured(ctx)) return Result.success()
        val api = Api(ctx)
        var sent = 0
        while (true) {
            val item = Outbox.all(ctx).firstOrNull() ?: break
            try {
                when (item.type) {
                    "capture" -> {
                        val opts = runCatching { JSONObject(item.body) }.getOrDefault(JSONObject())
                        val r = api.capture(
                            item.text, sphere = opts.optStringOrNull("sphere"), key = item.id, writtenAt = item.writtenAt,
                            noQuestions = true, asKind = opts.optStringOrNull("as")
                        )
                        // Карточка в чате — по тому же ключу.
                        ChatLog.update(ctx, item.id) { it.withResult(r) }
                    }
                    "patch" -> api.patchRaw(item.taskId, JSONObject(item.body))
                    "feedback" -> api.feedback(item.text, item.body)
                }
                Outbox.drop(ctx, item.id)
                sent += 1
            } catch (e: Exception) {
                if (Outbox.isOffline(e)) return Result.retry()
                // Сервер отказал (дело удалено и т. п.) — повторять бессмысленно.
                Outbox.drop(ctx, item.id)
                Usage.log(ctx, "outbox.dropped", "type" to item.type, "status" to (e as? ApiException)?.status)
                if (item.type == "capture") ChatLog.update(ctx, item.id) { it.copy(state = "failed") }
            }
        }
        if (sent > 0) {
            Usage.log(ctx, "outbox.sent", "count" to sent)
            runCatching { api.nowRaw() }
            runCatching { api.plan(java.time.LocalDate.now().toString()) }
        }
        NowWidget().updateAll(ctx)
        return Result.success()
    }

    companion object {
        fun kick(context: Context) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("outbox", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
        }
    }
}
