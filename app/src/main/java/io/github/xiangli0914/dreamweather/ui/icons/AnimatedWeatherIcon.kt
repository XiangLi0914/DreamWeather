package io.github.xiangli0914.dreamweather.ui.icons

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.sin

/**
 * 极简纯 Compose 天气微动效（零 Lottie、无额外依赖；页面不可见或退后台时自动停帧省电）。
 * 仅用于主页大号天气图标，列表小图标保持静态以降低开销。
 */
@Composable
fun AnimatedWeatherIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    val transition = rememberInfiniteTransition(label = "wx_icon")

    when (condition) {
        WeatherCondition.CLEAR, WeatherCondition.MAINLY_CLEAR -> {
            if (isDay) {
                // 晴天白天：缓慢旋转 + 轻微呼吸
                val rotation by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
                    label = "sun_rot",
                )
                val scale by transition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        tween(2_800, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse,
                    ),
                    label = "sun_pulse",
                )
                IconBox(modifier, size) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = contentDescription,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = rotation
                                scaleX = scale
                                scaleY = scale
                            },
                    )
                }
            } else {
                // 晴朗夜晚：弯月自然向左倾斜（约 -34°），轻柔微摆
                val tilt by transition.animateFloat(
                    initialValue = -38f,
                    targetValue = -30f,
                    animationSpec = infiniteRepeatable(
                        tween(3_600, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse,
                    ),
                    label = "moon_tilt",
                )
                IconBox(modifier, size) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = contentDescription,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = tilt },
                    )
                }
            }
        }

        WeatherCondition.DRIZZLE,
        WeatherCondition.FREEZING_DRIZZLE,
        WeatherCondition.RAIN_LIGHT,
        WeatherCondition.RAIN,
        WeatherCondition.RAIN_HEAVY,
        WeatherCondition.FREEZING_RAIN,
        WeatherCondition.RAIN_SHOWERS,
        -> {
            // 降雨：图标微浮 + 下方轻柔飘落雨丝
            val drift by transition.animateFloat(
                initialValue = -2f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    tween(2_400, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "rain_drift",
            )
            val progress by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1_050, easing = LinearEasing)),
                label = "rain_fall",
            )
            IconBox(modifier, size) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = drift.dp.toPx() },
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val drops = listOf(0.28f to 0.0f, 0.50f to 0.35f, 0.72f to 0.68f)
                    val strokeW = 2.dp.toPx()
                    drops.forEach { (xRatio, phase) ->
                        val p = (progress + phase) % 1f
                        val startY = this.size.height * (0.64f + p * 0.28f)
                        val len = this.size.height * 0.13f
                        val startX = this.size.width * xRatio - p * 3.dp.toPx()
                        val alpha = (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0f, 1f) * 0.75f
                        drawLine(
                            color = Color(0xFF42A5F5).copy(alpha = alpha),
                            start = Offset(startX, startY),
                            end = Offset(startX - 2.dp.toPx(), startY + len),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }

        WeatherCondition.SNOW_LIGHT,
        WeatherCondition.SNOW,
        WeatherCondition.SNOW_HEAVY,
        WeatherCondition.SNOW_GRAINS,
        WeatherCondition.SNOW_SHOWERS,
        WeatherCondition.SLEET,
        -> {
            // 降雪：图标微浮 + 下方轻柔飘雪
            val drift by transition.animateFloat(
                initialValue = -2f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    tween(2_800, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "snow_drift",
            )
            val progress by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(2_200, easing = LinearEasing)),
                label = "snow_fall",
            )
            IconBox(modifier, size) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = drift.dp.toPx() },
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val flakes = listOf(0.26f to 0.0f, 0.44f to 0.5f, 0.62f to 0.25f, 0.76f to 0.75f)
                    val radius = 2.1.dp.toPx()
                    flakes.forEach { (xRatio, phase) ->
                        val p = (progress + phase) % 1f
                        val sway = sin(p * 2.0 * PI).toFloat() * 3.dp.toPx()
                        val cx = this.size.width * xRatio + sway
                        val cy = this.size.height * (0.64f + p * 0.30f)
                        val alpha = (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0f, 1f) * 0.85f
                        drawCircle(
                            color = Color(0xFF90CAF9).copy(alpha = alpha),
                            radius = radius,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
        }

        WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL -> {
            // 雷暴：柔和脉冲闪烁
            val pulse by transition.animateFloat(
                initialValue = 0.88f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    tween(900, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "thunder_pulse",
            )
            val scale by transition.animateFloat(
                initialValue = 0.98f,
                targetValue = 1.03f,
                animationSpec = infiniteRepeatable(
                    tween(900, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "thunder_scale",
            )
            IconBox(modifier, size) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = pulse
                            scaleX = scale
                            scaleY = scale
                        },
                )
            }
        }

        WeatherCondition.WINDY -> {
            val sway by transition.animateFloat(
                initialValue = -3.5f,
                targetValue = 3.5f,
                animationSpec = infiniteRepeatable(
                    tween(1_400, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "wind_sway",
            )
            IconBox(modifier, size) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = sway.dp.toPx() },
                )
            }
        }

        else -> {
            // 多云 / 阴 / 雾 / 霾：轻缓水平漂浮
            val drift by transition.animateFloat(
                initialValue = -2.5f,
                targetValue = 2.5f,
                animationSpec = infiniteRepeatable(
                    tween(3_000, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "cloud_drift",
            )
            IconBox(modifier, size) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = drift.dp.toPx() },
                )
            }
        }
    }
}

@Composable
private fun IconBox(modifier: Modifier, size: Dp, content: @Composable () -> Unit) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        content()
    }
}
