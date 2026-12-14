package ru.harness.dela

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import kotlin.concurrent.thread

// Статистика использования: имя события и короткие свойства, без текстов
// дел (сервер всё равно отбросит строки длиннее 40 символов). Копится
// локально и уходит пачкой; без сети — ждёт следующего раза.
object Usage {
    private const val KEY = "usage_queue"
    private const val MAX_QUEUE = 500
    private val lock = Any()

    fun log(context: Context, name: String, vararg props: Pair<String, Any?>) {
        val p = JSONObject()
        for ((k, v) in props) if (v != null) p.put(k, v)
        val e = JSONObject().put("name", name).put("ts", Instant.now().toString()).put("props", p)
        synchronized(lock) {
            val prefs = Prefs.plain(context)
            val q = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
            q.put(e)
            while (q.length() > MAX_QUEUE) q.remove(0)
            prefs.edit().putString(KEY, q.toString()).apply()
            if (q.length() >= 20) flush(context)
        }
    }

    fun flush(context: Context) {
        val app = context.applicationContext
        thread(name = "usage-flush") {
            val batch: JSONArray
            synchronized(lock) {
                batch = runCatching { JSONArray(Prefs.plain(app).getString(KEY, "[]")) }.getOrDefault(JSONArray())
                if (batch.length() == 0 || !Prefs.configured(app)) return@thread
                Prefs.plain(app).edit().putString(KEY, "[]").apply()
            }
            try {
                Api(app).postEvents(Prefs.deviceId(app), batch)
            } catch (e: Exception) {
                // Не ушло — вернуть в очередь.
                synchronized(lock) {
                    val prefs = Prefs.plain(app)
                    val q = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
                    val merged = JSONArray()
                    for (i in 0 until batch.length()) merged.put(batch.get(i))
                    for (i in 0 until q.length()) merged.put(q.get(i))
                    while (merged.length() > MAX_QUEUE) merged.remove(0)
                    prefs.edit().putString(KEY, merged.toString()).apply()
                }
            }
        }
    }
}
