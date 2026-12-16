package ru.harness.dela.widget

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProvider
import androidx.glance.color.ColorProviders
import androidx.glance.color.colorProviders

// Цвета виджетов: из обоев (Android 12+), иначе — та же зелёная схема, что в
// приложении (Theme.kt), светлая и тёмная.
private fun dn(day: Long, night: Long) = ColorProvider(Color(day), Color(night))

private val fallback: ColorProviders = colorProviders(
    primary = dn(0xFF0F6B58, 0xFF87D6BE), onPrimary = dn(0xFFFFFFFF, 0xFF00382D),
    primaryContainer = dn(0xFFA3F2DA, 0xFF005142), onPrimaryContainer = dn(0xFF00201A, 0xFFA3F2DA),
    secondary = dn(0xFF4B635B, 0xFFB1CCC1), onSecondary = dn(0xFFFFFFFF, 0xFF1D352E),
    secondaryContainer = dn(0xFFCDE8DD, 0xFF334B43), onSecondaryContainer = dn(0xFF072019, 0xFFCDE8DD),
    tertiary = dn(0xFF416277, 0xFFA9CBE3), onTertiary = dn(0xFFFFFFFF, 0xFF0F3446),
    tertiaryContainer = dn(0xFFC5E7FF, 0xFF284B5E), onTertiaryContainer = dn(0xFF001E2D, 0xFFC5E7FF),
    error = dn(0xFFBA1A1A, 0xFFFFB4AB), errorContainer = dn(0xFFFFDAD6, 0xFF93000A),
    onError = dn(0xFFFFFFFF, 0xFF690005), onErrorContainer = dn(0xFF410002, 0xFFFFDAD6),
    background = dn(0xFFF5FBF7, 0xFF0F1513), onBackground = dn(0xFF171D1B, 0xFFDEE4E0),
    surface = dn(0xFFFFFFFF, 0xFF252B29), onSurface = dn(0xFF171D1B, 0xFFDEE4E0),
    surfaceVariant = dn(0xFFDBE5E0, 0xFF3F4945), onSurfaceVariant = dn(0xFF3F4945, 0xFFBFC9C4),
    outline = dn(0xFF6F7975, 0xFF89938F),
    inverseOnSurface = dn(0xFFECF2EE, 0xFF2C3230), inverseSurface = dn(0xFF2C3230, 0xFFDEE4E0),
    inversePrimary = dn(0xFF87D6BE, 0xFF0F6B58),
    widgetBackground = dn(0xFFE9EFEB, 0xFF1B211F)
)

@Composable
fun DelaGlanceTheme(dynamic: Boolean = Build.VERSION.SDK_INT >= 31, content: @Composable () -> Unit) {
    GlanceTheme(colors = if (dynamic) GlanceTheme.colors else fallback, content = content)
}
