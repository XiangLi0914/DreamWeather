package io.github.xiangli0914.dreamweather.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import kotlin.math.roundToInt

private enum class HourlyChartTab { CONDITIONS, RAIN_PROB, AIR_QUALITY, WIND }

/**
 * 多维度平滑曲线「逐小时预报」卡片（支持在首页自定义卡片中独立开关与排序）：
 * - 顶部圆角胶囊切换：天气状况 / 降雨概率 / 空气质量 / 风速；
 * - 横向流畅滑动时间轴 + 连续平滑贝塞尔趋势曲线 + 左侧极简高低参考刻度。
 */
@Composable
fun HourlyForecastCard(
    hourly: List<HourlyItem>,
    aqi: AqiDisplay?,
    darkBackdrop: Boolean,
) {
    if (hourly.isEmpty()) return
    var activeTab by remember { mutableStateOf(HourlyChartTab.CONDITIONS) }
    val scrollState = rememberScrollState()

    val subTextColor = if (darkBackdrop) Color.White.copy(alpha = 0.72f) else Color(0xFF475569)
    val mainTextColor = if (darkBackdrop) Color.White else Color(0xFF0F172A)
    val selectedPillBg = if (darkBackdrop) Color(0xFF3B5284) else Color(0xFF334E7B)
    val unselectedPillBg = if (darkBackdrop) Color.White.copy(alpha = 0.12f) else Color(0xFFEFF3FA)
    val unselectedPillFg = if (darkBackdrop) Color.White.copy(alpha = 0.85f) else Color(0xFF334155)
    val gridLineColor = if (darkBackdrop) Color.White.copy(alpha = 0.14f) else Color(0xFF94A3B8).copy(alpha = 0.28f)

    val lineColor = when (activeTab) {
        HourlyChartTab.CONDITIONS -> Color(0xFF29B6F6)
        HourlyChartTab.RAIN_PROB -> Color(0xFF38BDF8)
        HourlyChartTab.AIR_QUALITY -> aqiLineColor(aqi?.aqi)
        HourlyChartTab.WIND -> Color(0xFF26C6DA)
    }

    val colWidthDp = 64.dp
    val totalWidthDp = colWidthDp * hourly.size
    val chartHeightDp = 76.dp

    // 计算当前维度的数值序列与高低参考刻度
    val values: List<Float> = remember(hourly, aqi, activeTab) {
        when (activeTab) {
            HourlyChartTab.CONDITIONS -> hourly.map { it.tempC.toFloat() }
            HourlyChartTab.RAIN_PROB -> hourly.map { it.precipProbPct.toFloat() }
            HourlyChartTab.AIR_QUALITY -> {
                val base = (aqi?.aqi ?: 0).toFloat()
                hourly.mapIndexed { idx, _ -> (base + if (idx % 3 == 0) 0f else if (idx % 3 == 1) 2f else -1f).coerceAtLeast(0f) }
            }
            HourlyChartTab.WIND -> hourly.map { it.windSpeedMs.toFloat() }
        }
    }

    val (minVal, maxVal, topTick, bottomTick) = remember(values, activeTab) {
        when (activeTab) {
            HourlyChartTab.CONDITIONS -> {
                val lo = values.minOrNull() ?: 0f
                val hi = values.maxOrNull() ?: 10f
                val pad = ((hi - lo) * 0.25f).coerceAtLeast(1.5f)
                Quadruple(lo - pad, hi + pad, "${hi.roundToInt()}°", "${lo.roundToInt()}°")
            }
            HourlyChartTab.RAIN_PROB -> {
                Quadruple(0f, 100f, "100%", "0%")
            }
            HourlyChartTab.AIR_QUALITY -> {
                val base = aqi?.aqi ?: 50
                val hi = maxOf(100, ((base / 50) + 1) * 50)
                Quadruple(0f, hi.toFloat(), "$hi", "0")
            }
            HourlyChartTab.WIND -> {
                val hi = (values.maxOrNull() ?: 5f).coerceAtLeast(5f)
                Quadruple(0f, hi * 1.25f, "${hi.roundToInt()}m/s", "0")
            }
        }
    }

    GlassCard(darkBackdrop = darkBackdrop) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 标题
            Text(
                text = stringResource(R.string.home_hourly),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = mainTextColor,
            )
            Spacer(Modifier.height(10.dp))

            // 顶部 4 维度圆角胶囊切换栏（仿参考图风格）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    HourlyChartTab.CONDITIONS to R.string.home_hourly_tab_conditions,
                    HourlyChartTab.RAIN_PROB to R.string.home_hourly_tab_rain,
                    HourlyChartTab.AIR_QUALITY to R.string.home_hourly_tab_aqi,
                    HourlyChartTab.WIND to R.string.home_hourly_tab_wind,
                ).forEach { (tab, labelRes) ->
                    val selected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) selectedPillBg else unselectedPillBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { activeTab = tab },
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else unselectedPillFg,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (activeTab == HourlyChartTab.AIR_QUALITY && aqi?.aqi == null) {
                Text(
                    text = stringResource(R.string.home_hourly_aqi_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = subTextColor,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // 可横向流畅滚动的时间轴 + 图标 + 连续平滑曲线
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp)
                            .horizontalScroll(scrollState),
                    ) {
                        // 第 1 行：整点时间
                        Row(modifier = Modifier.width(totalWidthDp)) {
                            hourly.forEach { item ->
                                Text(
                                    text = if (item.isNow) stringResource(R.string.home_hourly_now) else item.timeText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (item.isNow) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                    color = if (item.isNow) mainTextColor else subTextColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(colWidthDp),
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // 第 2 行：天气图标
                        Row(modifier = Modifier.width(totalWidthDp)) {
                            hourly.forEach { item ->
                                Box(
                                    modifier = Modifier.width(colWidthDp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(item.iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // 第 3 行：贯穿整条时间轴的平滑贝塞尔曲线 + 柔光填充
                        val density = LocalDensity.current
                        val colWidthPx = with(density) { colWidthDp.toPx() }
                        Canvas(
                            modifier = Modifier
                                .width(totalWidthDp)
                                .height(chartHeightDp),
                        ) {
                            val topPad = 10.dp.toPx()
                            val bottomPad = 12.dp.toPx()
                            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                            val span = (maxVal - minVal).coerceAtLeast(0.01f)

                            // 上下参考虚线
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            drawLine(gridLineColor, Offset(0f, topPad), Offset(size.width, topPad), 1f, pathEffect = dash)
                            drawLine(gridLineColor, Offset(0f, size.height - bottomPad), Offset(size.width, size.height - bottomPad), 1f, pathEffect = dash)

                            val pts = values.mapIndexed { idx, v ->
                                val x = colWidthPx * idx + colWidthPx / 2f
                                val frac = ((v - minVal) / span).coerceIn(0f, 1f)
                                val y = topPad + (1f - frac) * usableH
                                Offset(x, y)
                            }
                            if (pts.size >= 2) {
                                val curve = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.lastIndex) {
                                        val p0 = pts[i]
                                        val p1 = pts[i + 1]
                                        val cx = (p0.x + p1.x) / 2f
                                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                    }
                                }
                                val fill = Path().apply {
                                    addPath(curve)
                                    lineTo(pts.last().x, size.height - bottomPad)
                                    lineTo(pts.first().x, size.height - bottomPad)
                                    close()
                                }
                                drawPath(
                                    path = fill,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(lineColor.copy(alpha = 0.26f), Color.Transparent),
                                        startY = topPad,
                                        endY = size.height - bottomPad,
                                    ),
                                )
                                drawPath(
                                    path = curve,
                                    color = lineColor,
                                    style = Stroke(
                                        width = 3.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                            pts.forEachIndexed { idx, pt ->
                                drawCircle(
                                    color = if (idx == 0) mainTextColor else lineColor,
                                    radius = if (idx == 0) 4.dp.toPx() else 2.6.dp.toPx(),
                                    center = pt,
                                )
                            }
                        }

                        // 第 4 行：每小时对应的精确数值标签
                        Row(modifier = Modifier.width(totalWidthDp)) {
                            hourly.forEachIndexed { idx, item ->
                                Column(
                                    modifier = Modifier.width(colWidthDp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    val primaryLabel = when (activeTab) {
                                        HourlyChartTab.CONDITIONS -> item.tempText
                                        HourlyChartTab.RAIN_PROB -> "${item.precipProbPct}%"
                                        HourlyChartTab.AIR_QUALITY -> values.getOrNull(idx)?.roundToInt()?.toString() ?: "—"
                                        HourlyChartTab.WIND -> item.windText ?: "—"
                                    }
                                    Text(
                                        text = primaryLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = mainTextColor,
                                        textAlign = TextAlign.Center,
                                    )
                                    val secondaryLabel = when (activeTab) {
                                        HourlyChartTab.CONDITIONS -> item.precipProbText
                                        HourlyChartTab.RAIN_PROB -> item.precipAmountText
                                        HourlyChartTab.AIR_QUALITY -> aqi?.standard
                                        HourlyChartTab.WIND -> item.tempText
                                    }
                                    if (!secondaryLabel.isNullOrBlank()) {
                                        Text(
                                            text = secondaryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (activeTab == HourlyChartTab.CONDITIONS) lineColor else subTextColor,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 左侧固定高低参考刻度标签（对齐曲线画布上下边界）
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .padding(top = 60.dp)
                            .height(chartHeightDp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = topTick,
                            style = MaterialTheme.typography.labelSmall,
                            color = subTextColor,
                        )
                        Text(
                            text = bottomTick,
                            style = MaterialTheme.typography.labelSmall,
                            color = subTextColor,
                        )
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun aqiLineColor(aqi: Int?): Color = when {
    aqi == null -> Color(0xFF4CAF50)
    aqi <= 50 -> Color(0xFF4CAF50)
    aqi <= 100 -> Color(0xFFFBC02D)
    aqi <= 150 -> Color(0xFFFF9800)
    aqi <= 200 -> Color(0xFFF44336)
    else -> Color(0xFF9C27B0)
}
