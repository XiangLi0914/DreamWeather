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
internal fun HomeBottomDock(
    dockLocations: List<SavedLocation>,
    activeLocationId: String?,
    darkBackdrop: Boolean,
    onSelectLocation: (String) -> Unit,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val dockFill = if (darkBackdrop) {
        Color(0xFF1A2234).copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
    }
    val dockBorder = if (darkBackdrop) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.70f)
    }
    val inactiveFg = if (darkBackdrop) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = dockFill,
            border = BorderStroke(0.75.dp, dockBorder),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (dockLocations.isEmpty()) {
                    // 无城市时，Dock 左侧提供快捷添加城市按钮
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenCities),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_add_city),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                } else {
                    // 横向可自由滑动的城市胶囊栏：定位城市在首位，向右可滑到所有已添加城市（严格在 Dock 内部）
                    val listState = rememberLazyListState()
                    val selectedIndex = dockLocations.indexOfFirst { it.id == activeLocationId }.coerceAtLeast(0)
                    LaunchedEffect(selectedIndex, dockLocations.size) {
                        if (dockLocations.isNotEmpty()) {
                            listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
                        }
                    }

                    if (dockLocations.size <= 3) {
                        // 1~3 个城市时均匀铺满 Dock 宽度，点击带柔和缩放反馈
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            dockLocations.forEach { loc ->
                                DockCityPill(
                                    loc = loc,
                                    selected = loc.id == activeLocationId,
                                    inactiveFg = inactiveFg,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onSelectLocation(loc.id) },
                                )
                            }
                        }
                    } else {
                        // 超过 3 个城市时可向右无限横向滑动浏览所有已添加城市
                        LazyRow(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            itemsIndexed(dockLocations, key = { _, loc -> "dock_${loc.id}" }) { _, loc ->
                                DockCityPill(
                                    loc = loc,
                                    selected = loc.id == activeLocationId,
                                    inactiveFg = inactiveFg,
                                    modifier = Modifier,
                                    onClick = { onSelectLocation(loc.id) },
                                )
                            }
                        }
                    }
                }

                // Dock 最右侧：设置按钮
                Surface(
                    shape = CircleShape,
                    color = if (darkBackdrop) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSettings),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.action_settings),
                            tint = inactiveFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockCityPill(
    loc: SavedLocation,
    selected: Boolean,
    inactiveFg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
        label = "dock_pill_scale",
    )
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else inactiveFg

    Surface(
        shape = CircleShape,
        color = bg,
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loc.isCurrentGps) {
                Icon(
                    painter = painterResource(R.drawable.ic_my_location),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = loc.name,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun UpdateBanner(
    update: AppUpdateInfo,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_update),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.update_title, update.latestVersion),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            if (update.releaseNotes.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_dismiss))
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onUpdateClick) {
                    Text(stringResource(R.string.update_action))
                }
            }
        }
    }
}

@Composable
internal fun SwitchSourceImpactDialog(
    currentSource: SourceItem?,
    targetSource: SourceItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val curCap = currentSource?.capabilities
    val tgtCap = targetSource.capabilities

    val gained = buildList {
        if (tgtCap.hasAirQuality && curCap?.hasAirQuality != true) add(stringResource(R.string.sources_cap_aqi))
        if (tgtCap.hasMinutelyRain && curCap?.hasMinutelyRain != true) add(stringResource(R.string.sources_cap_minutely))
        if (tgtCap.hasAlerts && curCap?.hasAlerts != true) add(stringResource(R.string.sources_cap_alerts))
    }
    val lost = buildList {
        if (curCap?.hasAirQuality == true && !tgtCap.hasAirQuality) add(stringResource(R.string.sources_cap_aqi))
        if (curCap?.hasMinutelyRain == true && !tgtCap.hasMinutelyRain) add(stringResource(R.string.sources_cap_minutely))
        if (curCap?.hasAlerts == true && !tgtCap.hasAlerts) add(stringResource(R.string.sources_cap_alerts))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.switch_impact_title, targetSource.displayName))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (gained.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.switch_impact_gained, gained.joinToString("、")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (lost.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.switch_impact_lost, lost.joinToString("、")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.switch_impact_no_loss),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (curCap != null) {
                    Text(
                        text = stringResource(
                            R.string.switch_impact_days,
                            curCap.maxForecastDays,
                            tgtCap.maxForecastDays,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.switch_impact_cache_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.switch_impact_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
