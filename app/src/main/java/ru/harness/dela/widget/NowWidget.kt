package ru.harness.dela.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor
import ru.harness.dela.Api
import ru.harness.dela.CaptureActivity
import ru.harness.dela.MainActivity
import ru.harness.dela.NowData
import ru.harness.dela.Prefs
import ru.harness.dela.stepsBody
import ru.harness.dela.R
import ru.harness.dela.SphereColors
import ru.harness.dela.Task
import ru.harness.dela.Usage

// Виджет «Сейчас»: от жены, просроченное, сегодня — карточками. Кольцо — «сделано»
// (цвет сферы), справа сверху — «Записать».
class NowWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Api(context).cachedSpheres()
        val configured = Prefs.configured(context)
        // Glance держит сессию виджета живой ~45 с, и updateAll в это время только перерисовывает
        // её, не вызывая provideGlance снова. Поэтому кэш читается внутри и заново при каждой
        // его смене (список «Сейчас» и очередь записей), а не один раз при открытии сессии.
        provideContent {
            val tick by remember { cacheChanges(context) }.collectAsState(initial = 0)
            val data = remember(tick) { Prefs.cachedNow(context)?.let { runCatching { NowData.parse(it) }.getOrNull() } }
            val pending = remember(tick) { ru.harness.dela.Outbox.pendingCaptures(context).size }
            DelaGlanceTheme { NowWidgetContent(data, configured, pending) }
        }
    }
}

/** Счётчик смен кэша «Сейчас» и очереди записей в Prefs.plain. */
private fun cacheChanges(context: Context): Flow<Int> = callbackFlow {
    val prefs = Prefs.plain(context)
    var n = 0
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "now" || key == ru.harness.dela.Outbox.KEY) trySend(++n)
    }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}

private val urgentKeys = setOf("wife", "overdue", "today")

@Composable
/** [lazy] = false — простой столбец: прокручиваемый список RemoteViews не снять на скриншот в Robolectric. */
fun NowWidgetContent(data: NowData?, configured: Boolean, pending: Int, lazy: Boolean = true) {
    val c = GlanceTheme.colors
    val items = data?.groups?.filter { it.key in urgentKeys }?.flatMap { g -> g.items.map { g.key to it } } ?: emptyList()
    val subtitle = listOfNotNull(
        when {
            data == null -> "нет данных"
            items.isEmpty() -> "срочного нет"
            else -> "срочных: ${items.size}"
        },
        data?.doneToday?.takeIf { it > 0 }?.let { "сделано: $it" },
        pending.takeIf { it > 0 }?.let { "ждут: $it" }
    ).joinToString(" · ")
    Column(modifier = GlanceModifier.fillMaxSize().background(c.widgetBackground).cornerRadius(24.dp).padding(12.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight().padding(start = 4.dp).clickable(actionStartActivity<MainActivity>())) {
                Text("Сейчас", style = TextStyle(color = c.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                Text(subtitle, style = TextStyle(color = c.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
            }
            Box(
                modifier = GlanceModifier.size(48.dp).cornerRadius(24.dp).clickable(actionRunCallback<RefreshAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(R.drawable.ic_refresh), "Обновить", modifier = GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(c.onSurfaceVariant))
            }
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier.size(48.dp).background(c.primary).cornerRadius(16.dp).clickable(actionStartActivity<CaptureActivity>()),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(R.drawable.ic_edit), "Записать", modifier = GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(c.onPrimary))
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        when {
            !configured -> Text(
                "Откройте приложение и укажите сервер", style = TextStyle(color = c.onSurfaceVariant, fontSize = 14.sp),
                modifier = GlanceModifier.padding(4.dp).clickable(actionStartActivity<MainActivity>())
            )
            items.isEmpty() -> Column(
                modifier = GlanceModifier.fillMaxWidth().background(c.surface).cornerRadius(20.dp).padding(16.dp)
            ) {
                Text(if (data == null) "Нажмите «обновить»" else "На сегодня всё", style = TextStyle(color = c.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                Text(
                    if (data == null) "Список ещё не загружен" else "Новое — кнопкой с карандашом",
                    style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp)
                )
            }
            lazy -> LazyColumn {
                items(items) { (key, t) -> WidgetTask(t, key) }
            }
            else -> Column { items.forEach { (key, t) -> WidgetTask(t, key) } }
        }
    }
}

@Composable
private fun WidgetTask(t: Task, group: String) {
    val c = GlanceTheme.colors
    val meta = when (group) {
        "wife" -> "От жены"
        "overdue" -> "Просрочено · ${t.label}"
        else -> t.label
    }
    Column {
        Row(
            modifier = GlanceModifier.fillMaxWidth().background(c.surface).cornerRadius(16.dp).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Палец, а не стилус: зона нажатия 48 dp вокруг кольца.
            Box(
                modifier = GlanceModifier.size(48.dp).clickable(actionRunCallback<DoneAction>(actionParametersOf(DoneAction.taskId to t.id))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    ImageProvider(R.drawable.ic_ring), "Сделано", modifier = GlanceModifier.size(22.dp),
                    colorFilter = ColorFilter.tint(FixedColor(Color(SphereColors.argb(t.sphere, t.sub))))
                )
            }
            Column(modifier = GlanceModifier.defaultWeight().padding(vertical = 8.dp).clickable(actionStartActivity<MainActivity>())) {
                // Дело с шагами — крупно текущий шаг, в подписи — само дело.
                Text(t.step?.title ?: t.title, style = TextStyle(color = c.onSurface, fontSize = 14.sp), maxLines = 2)
                Text(if (t.step != null) "${t.title} · ${t.stepsDone} из ${t.steps.size} · $meta" else meta, style = TextStyle(color = if (group == "overdue") c.error else c.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
            }
            t.time?.let { Text(it, style = TextStyle(color = c.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)) }
        }
        Spacer(GlanceModifier.height(4.dp))
    }
}

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshWorker.schedule(context)
        RefreshWorker.refreshNow(context)
        Usage.log(context, "widget.enabled")
    }
}

// «○» на виджете: дело готово.
class DoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[taskId] ?: return
        try {
            // У дела с шагами кольцо отмечает текущий шаг, а не всё дело (данные — из кэша «Сейчас»).
            val t = Prefs.cachedNow(context)?.let { runCatching { NowData.parse(it) }.getOrNull() }
                ?.groups?.flatMap { it.items }?.find { it.id == id }
            val step = t?.step
            // Шаг ещё без номера (ждёт отправки из приложения) — кольцо шаг не отмечает; отметить — в приложении.
            if (t != null && step != null && t.steps.any { it.id == 0 }) { NowWidget().updateAll(context); return }
            if (t != null && step != null) Api(context).patchRaw(id, stepsBody(t.withCurrentStepDone()))
            else Api(context).setStatus(id, "done")
            Usage.log(context, if (step != null) "task.step_done" else "task.done", "source" to "widget")
            Api(context).nowRaw()
        } catch (e: Exception) {
            Usage.log(context, "error.widget_done")
        }
        NowWidget().updateAll(context)
    }

    companion object {
        val taskId = ActionParameters.Key<Int>("taskId")
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Usage.log(context, "widget.refresh")
        try {
            Api(context).nowRaw()
        } catch (e: Exception) {
            // кэш
        }
        NowWidget().updateAll(context)
    }
}
