@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package ru.harness.dela

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Тема M3 Expressive: своя спокойная зелёная схема, та же, что в веб-версии (цвета
// из обоев выключены по просьбе владельца 2026-12-27: фон отличался от веба);
// тёмная — по системе. Движение — пружины Expressive.

private val DelaLight = lightColorScheme(
    primary = Color(0xFF0F6B58), onPrimary = Color.White,
    primaryContainer = Color(0xFFA3F2DA), onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF4B635B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE8DD), onSecondaryContainer = Color(0xFF072019),
    tertiary = Color(0xFF416277), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC5E7FF), onTertiaryContainer = Color(0xFF001E2D),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF7), onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FBF7), onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDBE5E0), onSurfaceVariant = Color(0xFF3F4945),
    outline = Color(0xFF6F7975), outlineVariant = Color(0xFFBFC9C4),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5F1),
    surfaceContainer = Color(0xFFE9EFEB), surfaceContainerHigh = Color(0xFFE4EAE6),
    surfaceContainerHighest = Color(0xFFDEE4E0), surfaceDim = Color(0xFFD5DBD8), surfaceBright = Color(0xFFF5FBF7),
    inverseSurface = Color(0xFF2C3230), inverseOnSurface = Color(0xFFECF2EE), inversePrimary = Color(0xFF87D6BE)
)

private val DelaDark = darkColorScheme(
    primary = Color(0xFF87D6BE), onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF005142), onPrimaryContainer = Color(0xFFA3F2DA),
    secondary = Color(0xFFB1CCC1), onSecondary = Color(0xFF1D352E),
    secondaryContainer = Color(0xFF334B43), onSecondaryContainer = Color(0xFFCDE8DD),
    tertiary = Color(0xFFA9CBE3), onTertiary = Color(0xFF0F3446),
    tertiaryContainer = Color(0xFF284B5E), onTertiaryContainer = Color(0xFFC5E7FF),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1513), onBackground = Color(0xFFDEE4E0),
    surface = Color(0xFF0F1513), onSurface = Color(0xFFDEE4E0),
    surfaceVariant = Color(0xFF3F4945), onSurfaceVariant = Color(0xFFBFC9C4),
    outline = Color(0xFF89938F), outlineVariant = Color(0xFF3F4945),
    surfaceContainerLowest = Color(0xFF0A0F0E), surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B211F), surfaceContainerHigh = Color(0xFF252B29),
    surfaceContainerHighest = Color(0xFF303634), surfaceDim = Color(0xFF0F1513), surfaceBright = Color(0xFF343B38),
    inverseSurface = Color(0xFFDEE4E0), inverseOnSurface = Color(0xFF2C3230), inversePrimary = Color(0xFF0F6B58)
)

@Composable
fun delaScheme(dark: Boolean, dynamic: Boolean): ColorScheme {
    val ctx = LocalContext.current
    return when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DelaDark
        else -> DelaLight
    }
}

@Composable
fun DelaTheme(dark: Boolean = isSystemInDarkTheme(), dynamic: Boolean = false, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = delaScheme(dark, dynamic), motionScheme = MotionScheme.expressive(), content = content)
}

// Сегментированный список (m3: lists/specs): внешние углы 16 dp, внутренние 4 dp, зазор 2 dp.
fun segmentShape(index: Int, count: Int, outer: Dp = 16.dp, inner: Dp = 4.dp): RoundedCornerShape {
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

// Цвет сферы, приглушённый к поверхности: насыщенные цвета календаря только
// метками, а заливки — мягким оттенком (меньше пестроты).
@Composable
fun sphereTint(sphere: String, sub: String?, amount: Float = 0.16f): Color =
    lerp(MaterialTheme.colorScheme.surfaceContainerLow, SphereColors.of(sphere, sub), amount)

// Лампочка (Material Icons «lightbulb», Apache 2.0): в material-icons-core её нет.
val LightbulbIcon: ImageVector = ImageVector.Builder("Lightbulb", 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = addPathNodes("M9,21c0,0.55 0.45,1 1,1h4c0.55,0 1,-0.45 1,-1v-1H9v1zM12,2C8.14,2 5,5.14 5,9c0,2.38 1.19,4.47 3,5.74V17c0,0.55 0.45,1 1,1h6c0.55,0 1,-0.45 1,-1v-2.26c1.81,-1.27 3,-3.36 3,-5.74 0,-3.86 -3.14,-7 -7,-7z"),
        fill = SolidColor(Color.Black)
    ).build()

// Микрофон (Material Icons «mic», Apache 2.0): в material-icons-core его нет.
val MicIcon: ImageVector = ImageVector.Builder("Mic", 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = addPathNodes("M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"),
        fill = SolidColor(Color.Black)
    ).build()
