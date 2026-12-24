package io.github.xiangli0914.dreamweather.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.xiangli0914.dreamweather.domain.model.ThemeMode
import java.time.LocalTime

/** 精选预设主题色（ARGB），同时支持通过色相滑块自由选色。 */
object ThemePresets {
    val colors: List<Int> = listOf(
        0xFF3D6FA8.toInt(), // Pixel 蓝
        0xFF006A6A.toInt(), // 晴空青
        0xFF2E6B3E.toInt(), // 森林绿
        0xFF9A5B13.toInt(), // 落日琥珀
        0xFFB33B57.toInt(), // 樱花红
        0xFF6750A4.toInt(), // Material 紫
    )

    fun colorFromHue(hue: Float): Int {
        val hsv = floatArrayOf(hue.coerceIn(0f, 360f), 0.64f, 0.66f)
        return android.graphics.Color.HSVToColor(hsv)
    }

    fun hueOf(argb: Int): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        return hsv[0]
    }
}

val DreamShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

val DreamTypography = Typography(
    displayLarge = TextStyle(fontSize = 72.sp, lineHeight = 76.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun DreamWeatherTheme(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    seedColor: Int,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.TIME_AUTO -> {
            val hour = LocalTime.now().hour
            hour >= 19 || hour < 7
        }
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> tonalDarkScheme(seedColor)
        else -> tonalLightScheme(seedColor)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DreamTypography,
        shapes = DreamShapes,
        content = content,
    )
}

/**
 * 轻量 Material 3 色调派生：根据任意 seedColor 的色相生成和谐的浅色/深色配色，
 * 避免引入额外的色彩库依赖，保持原生谷歌风格与足够对比度。
 */
private fun tonalLightScheme(seedArgb: Int): ColorScheme {
    val hue = ThemePresets.hueOf(seedArgb)
    val secHue = (hue + 24f) % 360f
    return lightColorScheme(
        primary = hsl(hue, 0.56f, 0.38f),
        onPrimary = Color.White,
        primaryContainer = hsl(hue, 0.72f, 0.90f),
        onPrimaryContainer = hsl(hue, 0.65f, 0.16f),
        secondary = hsl(secHue, 0.24f, 0.40f),
        onSecondary = Color.White,
        secondaryContainer = hsl(secHue, 0.35f, 0.90f),
        onSecondaryContainer = hsl(secHue, 0.40f, 0.16f),
        background = hsl(hue, 0.18f, 0.98f),
        onBackground = hsl(hue, 0.12f, 0.11f),
        surface = hsl(hue, 0.18f, 0.98f),
        onSurface = hsl(hue, 0.12f, 0.11f),
        surfaceVariant = hsl(hue, 0.18f, 0.90f),
        onSurfaceVariant = hsl(hue, 0.12f, 0.30f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = hsl(hue, 0.20f, 0.96f),
        surfaceContainer = hsl(hue, 0.20f, 0.94f),
        surfaceContainerHigh = hsl(hue, 0.20f, 0.91f),
        outline = hsl(hue, 0.10f, 0.48f),
        outlineVariant = hsl(hue, 0.14f, 0.80f),
    )
}

private fun tonalDarkScheme(seedArgb: Int): ColorScheme {
    val hue = ThemePresets.hueOf(seedArgb)
    val secHue = (hue + 24f) % 360f
    return darkColorScheme(
        primary = hsl(hue, 0.72f, 0.78f),
        onPrimary = hsl(hue, 0.68f, 0.18f),
        primaryContainer = hsl(hue, 0.52f, 0.28f),
        onPrimaryContainer = hsl(hue, 0.78f, 0.90f),
        secondary = hsl(secHue, 0.30f, 0.76f),
        onSecondary = hsl(secHue, 0.36f, 0.18f),
        secondaryContainer = hsl(secHue, 0.28f, 0.28f),
        onSecondaryContainer = hsl(secHue, 0.36f, 0.90f),
        background = hsl(hue, 0.14f, 0.08f),
        onBackground = hsl(hue, 0.10f, 0.91f),
        surface = hsl(hue, 0.14f, 0.08f),
        onSurface = hsl(hue, 0.10f, 0.91f),
        surfaceVariant = hsl(hue, 0.14f, 0.24f),
        onSurfaceVariant = hsl(hue, 0.12f, 0.77f),
        surfaceContainerLowest = hsl(hue, 0.14f, 0.06f),
        surfaceContainerLow = hsl(hue, 0.14f, 0.11f),
        surfaceContainer = hsl(hue, 0.14f, 0.14f),
        surfaceContainerHigh = hsl(hue, 0.14f, 0.18f),
        outline = hsl(hue, 0.10f, 0.56f),
        outlineVariant = hsl(hue, 0.14f, 0.28f),
    )
}

private fun hsl(hue: Float, sat: Float, light: Float): Color =
    Color(Color.hsl(hue, sat, light).toArgb())
