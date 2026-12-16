package ru.harness.dela.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import ru.harness.dela.CaptureActivity
import ru.harness.dela.R

// Виджет «Записать» в виде поля ввода: настоящего поля в виджете Android
// не бывает, поэтому нажатие открывает окно быстрой записи с клавиатурой.
// Справа — кнопка «идея».
class QuickWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { DelaGlanceTheme { QuickWidgetContent() } }
    }

    companion object {
        // Ключ совпадает с extra, который читает CaptureActivity («as»).
        val AS = ActionParameters.Key<String>("as")
    }
}

@Composable
fun QuickWidgetContent() {
    val c = GlanceTheme.colors
    Row(
        modifier = GlanceModifier.fillMaxSize().background(c.widgetBackground).cornerRadius(28.dp).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.defaultWeight().fillMaxHeight().background(c.surface).cornerRadius(24.dp)
                .padding(horizontal = 16.dp).clickable(actionStartActivity<CaptureActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(ImageProvider(R.drawable.ic_edit), null, modifier = GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(c.primary))
            Spacer(GlanceModifier.width(12.dp))
            Text("Что записать?", style = TextStyle(color = c.onSurfaceVariant, fontSize = 16.sp), maxLines = 1)
        }
        Spacer(GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier.size(48.dp).background(c.tertiaryContainer).cornerRadius(24.dp)
                .clickable(actionStartActivity<CaptureActivity>(actionParametersOf(AS_IDEA))),
            contentAlignment = Alignment.Center
        ) {
            Image(ImageProvider(R.drawable.ic_lightbulb), "Записать идею", modifier = GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(c.onTertiaryContainer))
        }
    }
}

private val AS_IDEA = QuickWidget.AS to "idea"

class QuickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickWidget()
}
