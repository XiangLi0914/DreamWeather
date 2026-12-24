package io.github.xiangli0914.dreamweather.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.sin

/** 判断当前实时天气背景是否属于深色调（用于自动切换顶部高对比文字色）。 */
@Composable
fun isDarkWeatherBackdrop(condition: WeatherCondition?, isDay: Boolean): Boolean {
    val surfaceIsDark = MaterialTheme.colorScheme.surface.luminanceApprox() < 0.5f
    if (condition == null) return surfaceIsDark
    if (!isDay) return true
    return when (condition) {
        WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL -> true
        else -> surfaceIsDark
    }
}

private fun Color.luminanceApprox(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

/**
 * 轻量纯 Compose 全屏实时天气动态背景：
 * - 零图片资源、零 Lottie、零第三方模糊库；
 * - 微微融合当前 Material You 主题色，既呼应实时天气又保持品牌差异化；
 * - 退后台自动停止动画协程，省电不掉帧。
 */
@Composable
fun WeatherSceneBackground(
    condition: WeatherCondition?,
    isDay: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryTint = MaterialTheme.colorScheme.primary
    val surfaceBase = MaterialTheme.colorScheme.surface
    val darkBackdrop = isDarkWeatherBackdrop(condition, isDay)
    val transition = rememberInfiniteTransition(label = "wx_scene")

    val slowCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "scene_slow",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4_200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "scene_pulse",
    )
    val precipPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing)),
        label = "scene_precip",
    )

    val (topColor, midColor, bottomColor) = scenePalette(condition, isDay, darkBackdrop, primaryTint, surfaceBase)

    Canvas(modifier = modifier.fillMaxSize()) {
        // 1. 天空氛围渐变底色
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColor,
                    0.52f to midColor,
                    1.0f to bottomColor,
                ),
            ),
        )

        val w = size.width
        val h = size.height

        when (condition) {
            WeatherCondition.CLEAR, WeatherCondition.MAINLY_CLEAR -> {
                if (isDay) {
                    // 晴天白天：顶部柔和日晕缓缓呼吸
                    val glowRadius = w * (0.58f + pulse * 0.08f)
                    val center = Offset(w * 0.78f, h * 0.10f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFE082).copy(alpha = if (darkBackdrop) 0.24f else 0.36f),
                                Color(0xFFFFB74D).copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = center,
                    )
                } else {
                    // 晴朗夜晚：稀疏柔和星点 + 顶部淡月晕
                    val moonCenter = Offset(w * 0.76f, h * 0.12f)
                    val moonGlow = w * (0.36f + pulse * 0.04f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFE3F2FD).copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                            center = moonCenter,
                            radius = moonGlow,
                        ),
                        radius = moonGlow,
                        center = moonCenter,
                    )
                    drawStars(w, h, pulse)
                }
            }

            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.OVERCAST,
            WeatherCondition.FOG,
            WeatherCondition.HAZE,
            WeatherCondition.DUST,
            -> {
                if (!isDay && condition == WeatherCondition.PARTLY_CLOUDY) {
                    drawStars(w, h, pulse)
                }
                drawDriftingClouds(w, h, slowCycle, darkBackdrop)
            }

            WeatherCondition.DRIZZLE,
            WeatherCondition.FREEZING_DRIZZLE,
            WeatherCondition.RAIN_LIGHT,
            WeatherCondition.RAIN,
            WeatherCondition.RAIN_HEAVY,
            WeatherCondition.FREEZING_RAIN,
            WeatherCondition.RAIN_SHOWERS,
            -> {
                drawDriftingClouds(w, h, slowCycle, darkBackdrop)
                drawRainStreaks(w, h, precipPhase, heavy = condition == WeatherCondition.RAIN_HEAVY)
            }

            WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL -> {
                drawDriftingClouds(w, h, slowCycle, darkBackdrop = true)
                drawRainStreaks(w, h, precipPhase, heavy = true)
                // 偶尔极克制的顶部柔和电光
                val flashAlpha = if (pulse > 0.94f) (pulse - 0.94f) * 3.5f else 0f
                if (flashAlpha > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFE1F5FE).copy(alpha = flashAlpha.coerceAtMost(0.22f)),
                                Color.Transparent,
                            ),
                            endY = h * 0.45f,
                        ),
                    )
                }
            }

            WeatherCondition.SNOW_LIGHT,
            WeatherCondition.SNOW,
            WeatherCondition.SNOW_HEAVY,
            WeatherCondition.SNOW_GRAINS,
            WeatherCondition.SNOW_SHOWERS,
            WeatherCondition.SLEET,
            -> {
                drawDriftingClouds(w, h, slowCycle, darkBackdrop)
                drawSnowflakes(w, h, slowCycle)
            }

            else -> {
                drawDriftingClouds(w, h, slowCycle, darkBackdrop)
            }
        }
    }
}

private fun scenePalette(
    condition: WeatherCondition?,
    isDay: Boolean,
    darkBackdrop: Boolean,
    primary: Color,
    surfaceBase: Color,
): Triple<Color, Color, Color> {
    if (condition == null) {
        return Triple(lerp(surfaceBase, primary, 0.14f), surfaceBase, surfaceBase)
    }
    if (!isDay) {
        // 静谧深空夜色，微微融合用户主题色
        val top = lerp(Color(0xFF0E1629), primary, 0.14f)
        val mid = lerp(Color(0xFF17223B), primary, 0.10f)
        val bot = Color(0xFF111827)
        return Triple(top, mid, bot)
    }
    if (darkBackdrop) {
        val top = lerp(Color(0xFF1A2332), primary, 0.18f)
        val mid = lerp(Color(0xFF141B26), primary, 0.10f)
        val bot = Color(0xFF10141C)
        return Triple(top, mid, bot)
    }
    return when (condition) {
        WeatherCondition.CLEAR, WeatherCondition.MAINLY_CLEAR -> Triple(
            lerp(Color(0xFFB3DCFA), primary, 0.16f),
            lerp(Color(0xFFD9EEFD), primary, 0.08f),
            Color(0xFFF3F8FD),
        )
        WeatherCondition.PARTLY_CLOUDY -> Triple(
            lerp(Color(0xFFC2D9EC), primary, 0.14f),
            Color(0xFFE3EDF6),
            Color(0xFFF4F7FB),
        )
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN_LIGHT, WeatherCondition.RAIN,
        WeatherCondition.RAIN_HEAVY, WeatherCondition.RAIN_SHOWERS, WeatherCondition.FREEZING_RAIN,
        -> Triple(
            lerp(Color(0xFFB5C7D8), primary, 0.14f),
            Color(0xFFD6E0EA),
            Color(0xFFEEF2F6),
        )
        WeatherCondition.SNOW_LIGHT, WeatherCondition.SNOW, WeatherCondition.SNOW_HEAVY,
        WeatherCondition.SNOW_SHOWERS, WeatherCondition.SLEET,
        -> Triple(
            lerp(Color(0xFFCBE0F0), primary, 0.12f),
            Color(0xFFE6F0F7),
            Color(0xFFF6F9FC),
        )
        else -> Triple(
            lerp(Color(0xFFCDD6DF), primary, 0.10f),
            Color(0xFFE5EAF0),
            Color(0xFFF4F6F9),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStars(w: Float, h: Float, pulse: Float) {
    // 32 颗层次分明的星点 + 灵动呼吸闪烁（零内存分配）
    val stars = listOf(
        Triple(0.08f, 0.06f, 2.2f), Triple(0.18f, 0.11f, 1.6f), Triple(0.29f, 0.05f, 2.0f),
        Triple(0.41f, 0.09f, 1.5f), Triple(0.54f, 0.04f, 2.3f), Triple(0.66f, 0.12f, 1.7f),
        Triple(0.79f, 0.07f, 2.1f), Triple(0.91f, 0.14f, 1.8f), Triple(0.12f, 0.20f, 1.9f),
        Triple(0.25f, 0.24f, 1.5f), Triple(0.37f, 0.18f, 2.2f), Triple(0.49f, 0.23f, 1.4f),
        Triple(0.62f, 0.21f, 2.0f), Triple(0.74f, 0.26f, 1.6f), Triple(0.87f, 0.23f, 2.1f),
        Triple(0.06f, 0.32f, 1.7f), Triple(0.19f, 0.35f, 2.0f), Triple(0.33f, 0.31f, 1.5f),
        Triple(0.46f, 0.36f, 1.8f), Triple(0.59f, 0.33f, 1.6f), Triple(0.72f, 0.38f, 2.2f),
        Triple(0.84f, 0.34f, 1.5f), Triple(0.94f, 0.31f, 1.9f), Triple(0.14f, 0.45f, 1.6f),
        Triple(0.28f, 0.48f, 1.4f), Triple(0.43f, 0.44f, 1.9f), Triple(0.57f, 0.49f, 1.5f),
        Triple(0.69f, 0.46f, 1.8f), Triple(0.82f, 0.50f, 1.6f), Triple(0.11f, 0.58f, 1.4f),
        Triple(0.51f, 0.57f, 1.6f), Triple(0.88f, 0.60f, 1.5f),
    )
    stars.forEachIndexed { idx, (xr, yr, r) ->
        val twinkle = when (idx % 3) {
            0 -> pulse
            1 -> 1f - pulse
            else -> 0.5f + kotlin.math.abs(pulse - 0.5f)
        }
        val alpha = 0.28f + twinkle * 0.68f
        val rad = r.dp.toPx()
        // 大星点附带柔和外光晕
        if (r >= 2.0f) {
            drawCircle(
                color = Color(0xFFBBDEFB).copy(alpha = alpha * 0.26f),
                radius = rad * 2.6f,
                center = Offset(w * xr, h * yr),
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = rad,
            center = Offset(w * xr, h * yr),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDriftingClouds(
    w: Float,
    h: Float,
    cycle: Float,
    darkBackdrop: Boolean,
) {
    val cloudColor = if (darkBackdrop) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.58f)
    val layers = listOf(
        Triple(0.14f, 0.38f, 0.0f),
        Triple(0.24f, 0.32f, 0.45f),
        Triple(0.36f, 0.28f, 0.78f),
    )
    layers.forEach { (yRatio, radRatio, phase) ->
        val xProgress = (cycle + phase) % 1f
        val cx = -w * 0.25f + xProgress * (w * 1.5f)
        val cy = h * yRatio
        val rad = w * radRatio
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cloudColor, Color.Transparent),
                center = Offset(cx, cy),
                radius = rad,
            ),
            radius = rad,
            center = Offset(cx, cy),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainStreaks(
    w: Float,
    h: Float,
    phase: Float,
    heavy: Boolean,
) {
    val count = if (heavy) 44 else 32
    val strokeW = if (heavy) 2.0.dp.toPx() else 1.7.dp.toPx()
    val streakLen = if (heavy) 32.dp.toPx() else 24.dp.toPx()
    val dx = -7.dp.toPx()
    val color = Color(0xFF90CAF9)
    for (i in 0 until count) {
        val seedX = ((i * 37 + 13) % 100) / 100f
        val seedP = ((i * 29 + 7) % 100) / 100f
        val p = (phase + seedP) % 1f
        val startX = w * seedX - p * 26.dp.toPx()
        val startY = -streakLen + p * (h * 0.88f)
        val alpha = (1f - kotlin.math.abs(p - 0.5f) * 1.4f).coerceIn(0f, 1f) * 0.60f
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(startX, startY),
            end = Offset(startX + dx, startY + streakLen),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnowflakes(
    w: Float,
    h: Float,
    cycle: Float,
) {
    val count = 38
    for (i in 0 until count) {
        val seedX = ((i * 41 + 17) % 100) / 100f
        val seedP = ((i * 23 + 11) % 100) / 100f
        val p = (cycle * 2f + seedP) % 1f
        val sway = sin((p * 2.0 + i) * PI).toFloat() * 18.dp.toPx()
        val cx = w * seedX + sway
        val cy = p * h * 0.90f
        val r = (1.8f + (i % 4) * 0.65f).dp.toPx()
        val alpha = (1f - kotlin.math.abs(p - 0.5f) * 1.3f).coerceIn(0f, 1f) * 0.85f
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r,
            center = Offset(cx, cy),
        )
    }
}
