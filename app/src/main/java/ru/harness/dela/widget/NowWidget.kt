package ru.harness.dela.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.unit.ColorProvider
import ru.harness.dela.Api
import ru.harness.dela.CaptureActivity
import ru.harness.dela.MainActivity
import ru.harness.dela.NowData
import ru.harness.dela.Prefs
import ru.harness.dela.SphereColors
import ru.harness.dela.Task
import ru.harness.dela.Usage

// Виджет «Сейчас»: от жены, просроченное, сегодня. Ввод — кнопкой «+».
class NowWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Api(context).cachedSpheres()
        val data = Prefs.cachedNow(context)?.let { runCatching { NowData.parse(it) }.getOrNull() }
        val rows = mutableListOf<Line>()
        if (data != null) {
            for (g in data.groups.filter { it.key in setOf("wife", "overdue", "today") }) {
                if (g.items.isEmpty()) continue
                rows += Line.Header(g.title, g.key)
                rows += g.items.map { Line.Item(it, g.key) }
            }
        }
        val pending = ru.harness.dela.Outbox.pendingCaptures(context).size
        provideContent { Content(data, rows, Prefs.configured(context), pending) }
    }

    sealed class Line {
        data class Header(val title: String, val key: String) : Line()
        data class Item(val task: Task, val group: String) : Line()
    }

    @Composable
    private fun Content(data: NowData?, rows: List<Line>, configured: Boolean, pending: Int) {
        val text = ColorProvider(Color(0xFF1B1B1B))
        val muted = ColorProvider(Color(0xFF6B6B6B))
        Column(
            modifier = GlanceModifier.fillMaxSize().background(Color(0xFFF7F5F0)).cornerRadius(20.dp).padding(12.dp)
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (data != null) "Сейчас · ${rows.count { it is Line.Item }}" else "Дела") + if (pending > 0) "  ⏳$pending" else "",
                    style = TextStyle(color = text, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())
                )
                Text(
                    text = "⟳",
                    style = TextStyle(color = muted, fontSize = 18.sp),
                    modifier = GlanceModifier.padding(horizontal = 10.dp).clickable(actionRunCallback<RefreshAction>())
                )
                Box(
                    modifier = GlanceModifier.size(36.dp).background(Color(0xFF1F6F5C)).cornerRadius(18.dp)
                        .clickable(actionStartActivity<CaptureActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", style = TextStyle(color = ColorProvider(Color.White), fontSize = 22.sp, fontWeight = FontWeight.Bold))
                }
            }
            Spacer(GlanceModifier.height(6.dp))
            when {
                !configured -> Text("Откройте приложение и укажите сервер", style = TextStyle(color = muted, fontSize = 13.sp),
                    modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()))
                rows.isEmpty() -> Text(
                    if (data == null) "Нет данных — нажмите ⟳" else "На сегодня всё ✓" + if (data.doneToday > 0) " Сделано: ${data.doneToday}" else "",
                    style = TextStyle(color = muted, fontSize = 13.sp)
                )
                else -> LazyColumn {
                    items(rows) { row ->
                        when (row) {
                            is Line.Header -> Text(
                                row.title.uppercase(),
                                style = TextStyle(color = if (row.key == "overdue") ColorProvider(Color(0xFFB3261E)) else muted, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                modifier = GlanceModifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                            is Line.Item -> TaskRow(row.task, text, muted)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun TaskRow(t: Task, text: ColorProvider, muted: ColorProvider) {
        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "○",
                style = TextStyle(color = muted, fontSize = 20.sp),
                // Палец, а не стилус: зона нажатия шире самого кружка.
                modifier = GlanceModifier.padding(start = 2.dp, end = 10.dp, top = 4.dp, bottom = 4.dp).clickable(actionRunCallback<DoneAction>(actionParametersOf(DoneAction.taskId to t.id)))
            )
            Box(modifier = GlanceModifier.width(4.dp).height(16.dp).background(Color(SphereColors.argb(t.sphere, t.sub))).cornerRadius(2.dp)) {}
            Spacer(GlanceModifier.width(6.dp))
            Text(
                t.title + (t.time?.let { " · $it" } ?: ""),
                style = TextStyle(color = text, fontSize = 14.sp),
                maxLines = 2,
                modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())
            )
        }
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
            Api(context).setStatus(id, "done")
            Usage.log(context, "task.done", "source" to "widget")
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
