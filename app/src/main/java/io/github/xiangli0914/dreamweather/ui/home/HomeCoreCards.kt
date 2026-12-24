package io.github.xiangli0914.dreamweather.ui.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlin.math.roundToInt
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.data.map.WeatherMapLoader
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoProvider
import io.github.xiangli0914.dreamweather.data.update.AppUpdateInfo
import io.github.xiangli0914.dreamweather.domain.model.HomeCardId
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.ui.icons.AnimatedWeatherIcon
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import io.github.xiangli0914.dreamweather.ui.map.WeatherMapCard
import io.github.xiangli0914.dreamweather.ui.sources.CapabilityBadges
import io.github.xiangli0914.dreamweather.ui.sources.SourceItem

@OptIn(ExperimentalMaterial3Api::class)

@Composable
internal fun HeroSection(
    display: WeatherDisplay,
    fromCache: Boolean,
    sourceName: String,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onSwitchSource: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedWeatherIcon(
            condition = display.condition,
            isDay = display.isDay,
            iconRes = display.iconRes,
            contentDescription = stringResource(display.conditionRes),
            size = 84.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = display.currentTemp,
            style = MaterialTheme.typography.displayLarge,
            color = primaryTextColor,
        )
        Text(
            text = stringResource(display.conditionRes),
            style = MaterialTheme.typography.titleMedium,
            color = primaryTextColor,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (display.highTemp != null && display.lowTemp != null) {
                Text(
                    text = stringResource(R.string.home_high_low, display.highTemp, display.lowTemp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryTextColor,
                )
            }
            if (display.feelsLike != null) {
                Text(
                    text = stringResource(R.string.home_feels_like, display.feelsLike),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryTextColor,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val updated = stringResource(R.string.home_updated, display.updatedTime)
            val status = if (fromCache) "$updated · ${stringResource(R.string.home_from_cache)}" else updated
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
            )
            if (sourceName.isNotEmpty()) {
                SuggestionChip(
                    onClick = onSwitchSource,
                    label = {
                        Text(
                            text = sourceName,
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryTextColor,
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = if (primaryTextColor == Color.White) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        },
                        labelColor = primaryTextColor,
                    ),
                    border = BorderStroke(1.dp, secondaryTextColor.copy(alpha = 0.45f)),
                )
            }
        }
    }
}


@Composable
internal fun DailyCard(daily: List<DailyItem>, darkBackdrop: Boolean) {
    val trackColor = if (darkBackdrop) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest
    val dotFill = Color.White
    val dotStroke = Color(0xFF101828)

    SectionCard(title = stringResource(R.string.home_daily, daily.size), darkBackdrop = darkBackdrop) {
        val subTextColor = LocalContentColor.current.copy(alpha = 0.72f)
        val accentColor = if (darkBackdrop) Color(0xFF90CAF9) else MaterialTheme.colorScheme.primary
        val dividerColor = if (darkBackdrop) Color.White.copy(alpha = 0.07f) else Color(0xFF94A3B8).copy(alpha = 0.18f)
        Column {
            daily.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = dividerColor,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.width(60.dp)) {
                        Text(
                            text = if (item.isToday) stringResource(R.string.home_today) else item.dayLabel,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = item.dateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = subTextColor,
                        )
                    }
                    Column(
                        modifier = Modifier.width(44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(item.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        if (item.precipProbText != null) {
                            Text(
                                text = item.precipProbText,
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                            )
                        }
                    }
                    Text(
                        text = item.lowText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subTextColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(38.dp),
                    )
                    // 全局温差温度条（含今日当前温度白点）
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                            .height(10.dp),
                    ) {
                        val barH = 5.dp.toPx()
                        val topY = (size.height - barH) / 2f
                        val radius = CornerRadius(barH / 2f, barH / 2f)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, barH),
                            cornerRadius = radius,
                        )
                        val startX = size.width * item.barStartFraction
                        val rawW = size.width * (item.barEndFraction - item.barStartFraction)
                        val barW = rawW.coerceAtLeast(barH)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF4FC3F7), Color(0xFF4DD0E1), Color(0xFFFFB74D)),
                            ),
                            topLeft = Offset(startX.coerceAtMost(size.width - barW), topY),
                            size = Size(barW, barH),
                            cornerRadius = radius,
                        )
                        item.currentTempFraction?.let { cf ->
                            val cx = (size.width * cf).coerceIn(barH, size.width - barH)
                            val cy = size.height / 2f
                            drawCircle(color = dotFill, radius = 4.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(
                                color = dotStroke.copy(alpha = 0.7f),
                                radius = 4.dp.toPx(),
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }
                    Text(
                        text = item.highText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(38.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClothingCard(advice: ClothingAdvice, darkBackdrop: Boolean) {
    SectionCard(title = stringResource(R.string.home_clothing_title), darkBackdrop = darkBackdrop) {
        Text(
            text = stringResource(advice.headlineRes),
            style = MaterialTheme.typography.titleMedium,
        )
        if (advice.tipResList.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                advice.tipResList.forEach { tipRes ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = stringResource(tipRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AqiCard(aqi: AqiDisplay, darkBackdrop: Boolean) {
    val dotFill = Color.White
    val dotStroke = Color(0xFF101828)
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.78f) else Color(0xFF475569)
    val chipBg = if (darkBackdrop) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
    val chipFg = if (darkBackdrop) Color(0xFF90CAF9) else MaterialTheme.colorScheme.onSecondaryContainer

    SectionCard(title = stringResource(R.string.home_air_quality), darkBackdrop = darkBackdrop) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 第一行：仅放 AQI 主数值 + 等级 + 右侧标准徽标，彻底不与污染物拥挤
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = aqi.aqi?.toString() ?: "—",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    aqi.levelRes?.let { res ->
                        Text(
                            text = stringResource(res),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (darkBackdrop) Color(0xFF90CAF9) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
                if (aqi.standard.isNotBlank()) {
                    Surface(shape = CircleShape, color = chipBg) {
                        Text(
                            text = aqi.standard,
                            style = MaterialTheme.typography.labelSmall,
                            color = chipFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // 第二行：彩虹渐变刻度条 + 当前 AQI 位置指示点
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
            ) {
                val barH = 5.5.dp.toPx()
                val topY = (size.height - barH) / 2f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF4CAF50), // 优
                            Color(0xFFFFEB3B), // 良
                            Color(0xFFFF9800), // 轻度
                            Color(0xFFF44336), // 中度
                            Color(0xFF9C27B0), // 重度
                            Color(0xFF7B1FA2), // 严重
                        ),
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                )
                if (aqi.aqi != null) {
                    val cx = (size.width * aqi.progressFraction).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
                    val cy = size.height / 2f
                    drawCircle(color = dotFill, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(
                        color = dotStroke.copy(alpha = 0.75f),
                        radius = 4.5.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }
            // 第三行：独立一行展示 PM2.5 / PM10 细分指标，舒朗易读
            if (aqi.pm25 != null || aqi.pm10 != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    aqi.pm25?.let {
                        Text(
                            text = "PM2.5  $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = subColor,
                        )
                    }
                    aqi.pm10?.let {
                        Text(
                            text = "PM10  $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = subColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MetricsGrid(metrics: List<MetricItem>, darkBackdrop: Boolean) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        metrics.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { item ->
                    GlassCard(
                        darkBackdrop = darkBackdrop,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = metricLabel(item.kind),
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalContentColor.current.copy(alpha = 0.72f),
                            )
                            Spacer(Modifier.height(6.dp))
                            val extra = item.windDirDeg?.let {
                                " · ${WeatherResources.windDirection(context, it)}"
                            }.orEmpty()
                            Text(
                                text = item.value + extra,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun metricLabel(kind: MetricKind): String = when (kind) {
    MetricKind.FEELS_LIKE -> stringResource(R.string.metric_feels_like)
    MetricKind.HUMIDITY -> stringResource(R.string.metric_humidity)
    MetricKind.WIND -> stringResource(R.string.metric_wind)
    MetricKind.PRESSURE -> stringResource(R.string.metric_pressure)
    MetricKind.UV -> stringResource(R.string.metric_uv)
    MetricKind.VISIBILITY -> stringResource(R.string.metric_visibility)
    MetricKind.DEW_POINT -> stringResource(R.string.metric_dew_point)
    MetricKind.PRECIPITATION -> stringResource(R.string.metric_precipitation)
    MetricKind.CLOUD_COVER -> stringResource(R.string.metric_cloud_cover)
}

/**
 * 磨砂玻璃质感卡片：半透明底色 + 顶部微高光 1dp 精准切割边框，
 * 与背后的全屏实时天气动画清晰分离，全版本安卓保持高可读性与 60/120fps 流畅度。
 */
@Composable
internal fun GlassCard(
    darkBackdrop: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fill = if (darkBackdrop) {
        Color(0xFF141B2D).copy(alpha = 0.80f)
    } else {
        Color.White.copy(alpha = 0.84f)
    }
    val borderBrush = if (darkBackdrop) {
        Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.03f)),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.75f), Color(0xFF94A3B8).copy(alpha = 0.18f)),
        )
    }
    // 深色卡片纯浅色字、浅色卡片纯深色字，保证高对比度易读
    val contentColor = if (darkBackdrop) Color.White else Color(0xFF111827)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(0.75.dp, borderBrush, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = fill,
        contentColor = contentColor,
    ) {
        content()
    }
}

@Composable
internal fun SectionCard(title: String, darkBackdrop: Boolean, content: @Composable () -> Unit) {
    GlassCard(darkBackdrop = darkBackdrop) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (darkBackdrop) Color.White.copy(alpha = 0.86f) else Color(0xFF273449),
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** 当前数据源不提供空气质量时保留卡片位置，清晰提示并支持一键切换数据源（切换前说明影响）。 */
@Composable
internal fun AqiUnavailableCard(
    darkBackdrop: Boolean,
    onQuickSwitch: () -> Unit,
    onOpenAllSources: () -> Unit,
) {
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.86f) else Color(0xFF273449)
    SectionCard(title = stringResource(R.string.home_air_quality), darkBackdrop = darkBackdrop) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.aqi_unavailable_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.aqi_unavailable_desc),
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(onClick = onQuickSwitch) {
                    Text(stringResource(R.string.aqi_quick_switch_action))
                }
                OutlinedButton(onClick = onOpenAllSources) {
                    Text(stringResource(R.string.home_switch_source))
                }
            }
        }
    }
}

/** 切换数据源前的影响确认弹窗：明确对比新增功能、不再提供的功能与预报天数变化。 */
