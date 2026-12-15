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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.harness.dela.CaptureActivity

// Маленький виджет «Записать»: две кнопки — дело и идея. Открывают окно
// быстрого ввода с клавиатурой; там же выбор сферы.
class QuickWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Content() }
    }

    @Composable
    private fun Content() {
        Row(
            modifier = GlanceModifier.fillMaxSize().background(Color(0xFFF7F5F0)).cornerRadius(20.dp).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button("＋ Дело", Color(0xFF1F6F5C), Color.White, null, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            Button("💡 Идея", Color(0xFFF2E7B8), Color(0xFF3D3410), "idea", GlanceModifier.defaultWeight())
        }
    }

    @Composable
    private fun Button(label: String, bg: Color, fg: Color, asKind: String?, modifier: GlanceModifier) {
        val action = if (asKind != null) actionStartActivity<CaptureActivity>(actionParametersOf(AS to asKind)) else actionStartActivity<CaptureActivity>()
        Box(
            modifier = modifier.fillMaxHeight().background(bg).cornerRadius(16.dp).clickable(action),
            contentAlignment = Alignment.Center
        ) {
            Text(label, style = TextStyle(color = ColorProvider(fg), fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
    }

    companion object {
        // Ключ совпадает с extra, который читает CaptureActivity («as»).
        val AS = ActionParameters.Key<String>("as")
    }
}

class QuickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickWidget()
}
