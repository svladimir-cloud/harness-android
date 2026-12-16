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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.harness.dela.CaptureActivity
import ru.harness.dela.R

// Маленький виджет «Записать»: две плитки — дело и идея. Открывают окно
// быстрого ввода с клавиатурой; там же выбор сферы.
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
        modifier = GlanceModifier.fillMaxSize().background(c.widgetBackground).cornerRadius(24.dp).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickTile("Дело", R.drawable.ic_add, c.primary, c.onPrimary, null, GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        QuickTile("Идея", R.drawable.ic_lightbulb, c.tertiaryContainer, c.onTertiaryContainer, "idea", GlanceModifier.defaultWeight())
    }
}

@Composable
private fun QuickTile(label: String, icon: Int, bg: ColorProvider, fg: ColorProvider, asKind: String?, modifier: GlanceModifier) {
    val action = if (asKind != null) actionStartActivity<CaptureActivity>(actionParametersOf(QuickWidget.AS to asKind)) else actionStartActivity<CaptureActivity>()
    Row(
        modifier = modifier.fillMaxHeight().background(bg).cornerRadius(20.dp).clickable(action),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(ImageProvider(icon), null, modifier = GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(fg))
        Spacer(GlanceModifier.width(8.dp))
        Text(label, style = TextStyle(color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold))
    }
}

class QuickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickWidget()
}
