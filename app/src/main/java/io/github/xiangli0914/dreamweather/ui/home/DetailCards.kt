package io.github.xiangli0914.dreamweather.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.astronomy.MoonInfo
import io.github.xiangli0914.dreamweather.core.astronomy.MoonPhase
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 宽卡：风力、阵风、方向 + 右侧指南针罗盘。 */
@Composable
fun WindCompassCard(wind: WindDetail, darkBackdrop: Boolean) {
    val context = LocalContext.current
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.86f) else Color(0xFF273449)
    val dividerColor = if (darkBackdrop) Color.White.copy(alpha = 0.07f) else Color(0xFF94A3B8).copy(alpha = 0.18f)

    SectionCard(title = stringResource(R.string.detail_wind_title), darkBackdrop = darkBackdrop) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailKeyValueRow(
                    label = stringResource(R.string.detail_wind_force),
                    value = "${stringResource(R.string.detail_beaufort, wind.beaufort)} · ${wind.speedText}",
                    subColor = subColor,
                )
                wind.gustText?.let { gust ->
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    DetailKeyValueRow(
                        label = stringResource(R.string.detail_wind_gust),
                        value = gust,
                        subColor = subColor,
                    )
                }
                wind.dirDeg?.let { deg ->
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    DetailKeyValueRow(
                        label = stringResource(R.string.detail_wind_dir),
                        value = "${WeatherResources.windDirection(context, deg)} ${deg}°",
                        subColor = subColor,
                    )
                }
            }
            CompassDial(
                beaufort = wind.beaufort,
                dirDeg = wind.dirDeg,
                darkBackdrop = darkBackdrop,
            )
        }
    }
}

@Composable
private fun CompassDial(beaufort: Int, dirDeg: Int?, darkBackdrop: Boolean) {
    val tickColor = if (darkBackdrop) Color.White.copy(alpha = 0.30f) else Color(0xFF64748B).copy(alpha = 0.38f)
    val arrowColor = if (darkBackdrop) Color.White else MaterialTheme.colorScheme.primary
    val labelColor = if (darkBackdrop) Color.White.copy(alpha = 0.78f) else Color(0xFF374151)

    Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(84.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f - 4.dp.toPx()
            val innerR = outerR - 6.dp.toPx()

            for (i in 0 until 48) {
                val angle = (i * 7.5 - 90.0) * PI / 180.0
                val isCardinal = i % 12 == 0
                val r1 = if (isCardinal) innerR - 2.dp.toPx() else innerR
                drawLine(
                    color = if (isCardinal) arrowColor.copy(alpha = 0.75f) else tickColor,
                    start = Offset(cx + (r1 * cos(angle)).toFloat(), cy + (r1 * sin(angle)).toFloat()),
                    end = Offset(cx + (outerR * cos(angle)).toFloat(), cy + (outerR * sin(angle)).toFloat()),
                    strokeWidth = if (isCardinal) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            if (dirDeg != null) {
                val rad = (dirDeg - 90.0) * PI / 180.0
                val tailX = cx + ((outerR - 2.dp.toPx()) * cos(rad)).toFloat()
                val tailY = cy + ((outerR - 2.dp.toPx()) * sin(rad)).toFloat()
                val headX = cx - ((outerR - 2.dp.toPx()) * cos(rad)).toFloat()
                val headY = cy - ((outerR - 2.dp.toPx()) * sin(rad)).toFloat()
                drawCircle(color = arrowColor, radius = 3.dp.toPx(), center = Offset(tailX, tailY))
                drawLine(
                    color = arrowColor,
                    start = Offset(cx + ((innerR - 6.dp.toPx()) * cos(rad)).toFloat(), cy + ((innerR - 6.dp.toPx()) * sin(rad)).toFloat()),
                    end = Offset(tailX, tailY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // 指向风吹去方向的箭头尖端
                drawLine(
                    color = arrowColor,
                    start = Offset(cx - ((innerR - 8.dp.toPx()) * cos(rad)).toFloat(), cy - ((innerR - 8.dp.toPx()) * sin(rad)).toFloat()),
                    end = Offset(headX, headY),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(color = arrowColor, radius = 2.5.dp.toPx(), center = Offset(headX, headY))
            }
        }
        // 四方位小标
        Text(stringResource(R.string.compass_n), fontSize = 10.sp, color = labelColor, modifier = Modifier.align(Alignment.TopCenter))
        Text(stringResource(R.string.compass_s), fontSize = 10.sp, color = labelColor, modifier = Modifier.align(Alignment.BottomCenter))
        Text(stringResource(R.string.compass_w), fontSize = 10.sp, color = labelColor, modifier = Modifier.align(Alignment.CenterStart))
        Text(stringResource(R.string.compass_e), fontSize = 10.sp, color = labelColor, modifier = Modifier.align(Alignment.CenterEnd))
        Text(
            text = stringResource(R.string.detail_beaufort, beaufort),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 宽卡：月相名称、照射范围%、下次满月天数 + 右侧矢量月相图。 */
@Composable
fun MoonPhaseCard(moon: MoonInfo, darkBackdrop: Boolean) {
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.86f) else Color(0xFF273449)
    val dividerColor = if (darkBackdrop) Color.White.copy(alpha = 0.07f) else Color(0xFF94A3B8).copy(alpha = 0.18f)

    SectionCard(title = stringResource(moonPhaseLabelRes(moon.phase)), darkBackdrop = darkBackdrop) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailKeyValueRow(
                    label = stringResource(R.string.detail_moon_illumination),
                    value = "${moon.illuminationPct}%",
                    subColor = subColor,
                )
                HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                DetailKeyValueRow(
                    label = stringResource(R.string.detail_moon_next_full),
                    value = if (moon.daysToFullMoon == 0) {
                        stringResource(R.string.detail_moon_today)
                    } else {
                        stringResource(R.string.detail_moon_days, moon.daysToFullMoon)
                    },
                    subColor = subColor,
                )
            }
            MoonDisc(ageFraction = moon.ageFraction)
        }
    }
}

@Composable
private fun MoonDisc(ageFraction: Float) {
    Canvas(modifier = Modifier.size(78.dp)) {
        val r = size.minDimension / 2f - 2.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val darkSide = Color(0xFF263248)
        val litSide = Color(0xFFE5EAF2)

        // 暗面底圆
        drawCircle(color = darkSide, radius = r, center = center)

        // 按月龄近似绘制亮面（0..0.5 盈月亮右侧，0.5..1.0 亏月亮左侧）
        val isWaxing = ageFraction <= 0.5f
        val k = cos(2.0 * PI * ageFraction).toFloat() // 1=新月, 0=弦月, -1=满月
        val litHalf = if (isWaxing) {
            // 右半圆
            drawArc(
                color = litSide,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2, r * 2),
            )
            true
        } else {
            drawArc(
                color = litSide,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2, r * 2),
            )
            false
        }
        val ellipseW = abs(k) * r
        val ovalColor = if (k < 0f) litSide else darkSide
        drawOval(
            color = ovalColor,
            topLeft = Offset(center.x - ellipseW, center.y - r),
            size = Size(ellipseW * 2f, r * 2f),
        )
        // 淡淡的环形山点缀
        if (litHalf || !litHalf) {
            drawCircle(
                color = Color(0xFF94A3B8).copy(alpha = 0.22f),
                radius = r * 0.22f,
                center = Offset(center.x + r * 0.18f, center.y - r * 0.20f),
            )
            drawCircle(
                color = Color(0xFF94A3B8).copy(alpha = 0.16f),
                radius = r * 0.14f,
                center = Offset(center.x - r * 0.22f, center.y + r * 0.24f),
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.24f),
            radius = r,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

/** 宽卡：紫外线照射指数（大号数值、等级、今日最高、彩虹刻度条与防晒建议）。 */
@Composable
fun UvIndexWideCard(uv: UvDetail, darkBackdrop: Boolean) {
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.86f) else Color(0xFF273449)
    val levelRes = when {
        uv.value < 3.0 -> R.string.detail_uv_low
        uv.value < 6.0 -> R.string.detail_uv_moderate
        uv.value < 8.0 -> R.string.detail_uv_high
        uv.value < 11.0 -> R.string.detail_uv_very_high
        else -> R.string.detail_uv_extreme
    }
    val tipRes = when {
        uv.maxToday >= 6.0 -> R.string.detail_uv_tip_protect
        uv.maxToday >= 3.0 -> R.string.detail_uv_tip_moderate
        else -> R.string.detail_uv_tip_low
    }
    val frac = (uv.value / 11.0).toFloat().coerceIn(0f, 1f)
    val title = if (uv.isEstimated) {
        "${stringResource(R.string.metric_uv)} · ${stringResource(R.string.detail_uv_estimated)}"
    } else {
        stringResource(R.string.metric_uv)
    }

    SectionCard(title = title, darkBackdrop = darkBackdrop) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = uv.value.roundToInt().toString(), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = stringResource(levelRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (darkBackdrop) Color(0xFFFFD54F) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Text(
                text = stringResource(R.string.detail_uv_max_today, uv.maxToday.roundToInt().toString()),
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
            )
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
        ) {
            val barH = 5.dp.toPx()
            val topY = (size.height - barH) / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF4CAF50), Color(0xFFFFEB3B), Color(0xFFFF9800), Color(0xFFF44336), Color(0xFF9C27B0)),
                ),
                topLeft = Offset(0f, topY),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
            )
            val cx = (size.width * frac).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
            drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(cx, size.height / 2f))
            drawCircle(
                color = Color(0xFF101828).copy(alpha = 0.75f),
                radius = 4.5.dp.toPx(),
                center = Offset(cx, size.height / 2f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(tipRes),
            style = MaterialTheme.typography.bodySmall,
            color = subColor,
        )
        if (uv.isEstimated) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.detail_uv_estimated_basis),
                style = MaterialTheme.typography.bodySmall,
                color = subColor.copy(alpha = 0.88f),
            )
        }
    }
}

/** 2 列高质感详情方卡网格（日出轨迹、体感、降水、能见度、湿度露点、气压表盘）。 */
@Composable
fun DetailSquareCardsGrid(detail: WeatherDetailDisplay, darkBackdrop: Boolean) {
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        detail.sun?.let { sun ->
            add { mod -> SunriseSquareCard(sun, darkBackdrop, mod) }
        }
        detail.feelsLikeValue?.let { fl ->
            add { mod -> FeelsLikeSquareCard(fl, detail.feelsLikeDeltaC, darkBackdrop, mod) }
        }
        detail.precipTodayText?.let { pr ->
            add { mod ->
                PrecipSquareCard(pr, detail.nextRainDayLabel, detail.nextRainAmountText, darkBackdrop, mod)
            }
        }
        detail.visibilityText?.let { vis ->
            add { mod -> VisibilitySquareCard(vis, detail.visibilityKm ?: 10.0, darkBackdrop, mod) }
        }
        detail.humidityText?.let { hum ->
            add { mod -> HumiditySquareCard(hum, detail.dewPointText, darkBackdrop, mod) }
        }
        if (detail.pressureHpa != null && detail.pressureText != null) {
            add { mod -> PressureGaugeCard(detail.pressureHpa, detail.pressureText, darkBackdrop, mod) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { tile -> tile(Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SquareGlassTile(
    title: String,
    darkBackdrop: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    GlassCard(darkBackdrop = darkBackdrop, modifier = modifier.height(152.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
            content()
        }
    }
}

@Composable
private fun SunriseSquareCard(sun: SunDetail, darkBackdrop: Boolean, modifier: Modifier) {
    val lineColor = LocalContentColor.current.copy(alpha = 0.28f)
    val arcColor = if (darkBackdrop) Color(0xFFFFD54F) else Color(0xFFF59E0B)

    SquareGlassTile(stringResource(R.string.detail_sunrise), darkBackdrop, modifier) {
        Text(text = sun.sunriseText, style = MaterialTheme.typography.headlineSmall)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
        ) {
            val midY = size.height * 0.62f
            drawLine(
                color = lineColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
            )
            val path = Path()
            val steps = 32
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = size.width * t
                val y = midY - sin((t * 1.4f - 0.2f) * PI).toFloat() * (size.height * 0.45f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = arcColor.copy(alpha = 0.75f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            // 当前太阳点
            val clamped = sun.progress.coerceIn(0f, 1f)
            val dotX = size.width * (0.14f + clamped * 0.72f)
            val dotY = midY - sin(clamped * PI).toFloat() * (size.height * 0.45f)
            drawCircle(color = arcColor, radius = 4.5.dp.toPx(), center = Offset(dotX, dotY))
        }
        Text(
            text = stringResource(R.string.detail_sunset_label, sun.sunsetText),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun UvSquareCard(uv: UvDetail, darkBackdrop: Boolean, modifier: Modifier) {
    val levelRes = when {
        uv.value < 3.0 -> R.string.detail_uv_low
        uv.value < 6.0 -> R.string.detail_uv_moderate
        uv.value < 8.0 -> R.string.detail_uv_high
        uv.value < 11.0 -> R.string.detail_uv_very_high
        else -> R.string.detail_uv_extreme
    }
    val tipRes = if (uv.maxToday >= 3.0) R.string.detail_uv_tip_protect else R.string.detail_uv_tip_low
    val frac = (uv.value / 11.0).toFloat().coerceIn(0f, 1f)

    SquareGlassTile(stringResource(R.string.metric_uv), darkBackdrop, modifier) {
        Column {
            Text(text = uv.value.roundToInt().toString(), style = MaterialTheme.typography.headlineSmall)
            Text(text = stringResource(levelRes), style = MaterialTheme.typography.bodyMedium)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val barH = 5.dp.toPx()
            val topY = (size.height - barH) / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF4CAF50), Color(0xFFFFEB3B), Color(0xFFFF9800), Color(0xFFF44336), Color(0xFF9C27B0)),
                ),
                topLeft = Offset(0f, topY),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
            )
            val cx = (size.width * frac).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = Offset(cx, size.height / 2f))
            drawCircle(
                color = Color(0xFF101828).copy(alpha = 0.7f),
                radius = 4.dp.toPx(),
                center = Offset(cx, size.height / 2f),
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }
        Text(
            text = stringResource(tipRes),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun FeelsLikeSquareCard(value: String, deltaC: Double?, darkBackdrop: Boolean, modifier: Modifier) {
    val descRes = when {
        deltaC == null || abs(deltaC) < 1.5 -> R.string.detail_feels_similar
        deltaC < 0 -> R.string.detail_feels_colder
        else -> R.string.detail_feels_warmer
    }
    SquareGlassTile(stringResource(R.string.metric_feels_like), darkBackdrop, modifier) {
        Text(text = value, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(descRes),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun PrecipSquareCard(
    todayText: String,
    nextRainDay: String?,
    nextRainAmount: String?,
    darkBackdrop: Boolean,
    modifier: Modifier,
) {
    SquareGlassTile(stringResource(R.string.metric_precipitation), darkBackdrop, modifier) {
        Column {
            Text(text = todayText, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(R.string.detail_precip_today),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
        }
        val footer = if (nextRainDay != null && nextRainAmount != null) {
            stringResource(R.string.detail_precip_next, nextRainAmount, nextRainDay)
        } else {
            stringResource(R.string.detail_precip_none)
        }
        Text(
            text = footer,
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun VisibilitySquareCard(text: String, km: Double, darkBackdrop: Boolean, modifier: Modifier) {
    val descRes = when {
        km >= 15.0 -> R.string.detail_vis_excellent
        km >= 8.0 -> R.string.detail_vis_good
        km >= 3.0 -> R.string.detail_vis_fair
        else -> R.string.detail_vis_poor
    }
    SquareGlassTile(stringResource(R.string.metric_visibility), darkBackdrop, modifier) {
        Text(text = text, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(descRes),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun HumiditySquareCard(humidityText: String, dewPointText: String?, darkBackdrop: Boolean, modifier: Modifier) {
    SquareGlassTile(stringResource(R.string.metric_humidity), darkBackdrop, modifier) {
        Text(text = humidityText, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = dewPointText?.let { stringResource(R.string.detail_dew_point_desc, it) }.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun PressureGaugeCard(hpa: Double, text: String, darkBackdrop: Boolean, modifier: Modifier) {
    val tickColor = if (darkBackdrop) Color.White.copy(alpha = 0.25f) else Color(0xFF64748B).copy(alpha = 0.35f)
    val needleColor = if (darkBackdrop) Color.White else MaterialTheme.colorScheme.primary
    val frac = ((hpa - 960.0) / 100.0).toFloat().coerceIn(0f, 1f)

    SquareGlassTile(stringResource(R.string.metric_pressure), darkBackdrop, modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(86.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f + 4.dp.toPx()
                val outerR = size.minDimension / 2f - 2.dp.toPx()
                val innerR = outerR - 7.dp.toPx()
                // 240° 仪表刻度（150° 到 390°）
                val steps = 28
                for (i in 0..steps) {
                    val deg = 150.0 + (240.0 * i / steps)
                    val rad = deg * PI / 180.0
                    drawLine(
                        color = tickColor,
                        start = Offset(cx + (innerR * cos(rad)).toFloat(), cy + (innerR * sin(rad)).toFloat()),
                        end = Offset(cx + (outerR * cos(rad)).toFloat(), cy + (outerR * sin(rad)).toFloat()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                val needleRad = (150.0 + 240.0 * frac) * PI / 180.0
                drawLine(
                    color = needleColor,
                    start = Offset(cx + ((innerR - 3.dp.toPx()) * cos(needleRad)).toFloat(), cy + ((innerR - 3.dp.toPx()) * sin(needleRad)).toFloat()),
                    end = Offset(cx + ((outerR + 1.dp.toPx()) * cos(needleRad)).toFloat(), cy + ((outerR + 1.dp.toPx()) * sin(needleRad)).toFloat()),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val parts = text.split(" ")
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = parts.firstOrNull().orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (parts.size > 1) {
                    Text(
                        text = parts[1],
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = 0.75f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.detail_pressure_low),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
            Text(
                text = stringResource(R.string.detail_pressure_high),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun DetailKeyValueRow(label: String, value: String, subColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = subColor)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun moonPhaseLabelRes(phase: MoonPhase): Int = when (phase) {
    MoonPhase.NEW_MOON -> R.string.moon_new
    MoonPhase.WAXING_CRESCENT -> R.string.moon_waxing_crescent
    MoonPhase.FIRST_QUARTER -> R.string.moon_first_quarter
    MoonPhase.WAXING_GIBBOUS -> R.string.moon_waxing_gibbous
    MoonPhase.FULL_MOON -> R.string.moon_full
    MoonPhase.WANING_GIBBOUS -> R.string.moon_waning_gibbous
    MoonPhase.LAST_QUARTER -> R.string.moon_last_quarter
    MoonPhase.WANING_CRESCENT -> R.string.moon_waning_crescent
}
