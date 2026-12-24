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
fun HomeScreen(
    state: HomeUiState,
    transitionMs: Int,
    mapLoader: WeatherMapLoader,
    onRefresh: () -> Unit,
    onSelectLocation: (String) -> Unit,
    onSelectSource: (String) -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenCardCustomize: () -> Unit,
    onOpenWeatherMap: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var showSourceSheet by remember { mutableStateOf(false) }
    var pendingSwitchTarget by remember { mutableStateOf<SourceItem?>(null) }

    pendingSwitchTarget?.let { target ->
        val current = state.availableSources.firstOrNull { it.id == state.selectedSourceId }
        SwitchSourceImpactDialog(
            currentSource = current,
            targetSource = target,
            onConfirm = {
                onSelectSource(target.id)
                pendingSwitchTarget = null
            },
            onDismiss = { pendingSwitchTarget = null },
        )
    }

    if (showSourceSheet && state.availableSources.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showSourceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_switch_source),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(4.dp))
                state.availableSources.forEach { src ->
                    val selected = src.id == state.selectedSourceId
                    ListItem(
                        headlineContent = { Text(src.displayName) },
                        supportingContent = {
                            Column {
                                Spacer(Modifier.height(4.dp))
                                CapabilityBadges(src.capabilities)
                            }
                        },
                        trailingContent = {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onSelectSource(src.id)
                                    showSourceSheet = false
                                },
                            )
                        },
                        modifier = Modifier.clickable {
                            onSelectSource(src.id)
                            showSourceSheet = false
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            showSourceSheet = false
                            onOpenSources()
                        },
                    ) {
                        Text(stringResource(R.string.home_manage_sources))
                    }
                }
            }
        }
    }

    val darkBackdrop = isDarkWeatherBackdrop(state.display?.condition, state.display?.isDay ?: true)
    val heroPrimaryText = if (darkBackdrop) Color.White else Color(0xFF0F172A)
    val heroSecondaryText = if (darkBackdrop) Color.White.copy(alpha = 0.88f) else Color(0xFF273449)

    // 主页状态栏图标随实时天气背景明暗自动切换（夜空背景用白字，晴空白天用黑字）
    val view = LocalView.current
    val surfaceIsDark = MaterialTheme.colorScheme.surface.red < 0.5f
    if (!view.isInEditMode) {
        DisposableEffect(darkBackdrop, surfaceIsDark) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = !darkBackdrop
            onDispose {
                controller?.isAppearanceLightStatusBars = !surfaceIsDark
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 全屏实时天气动态背景（与前景毛玻璃卡片精准分层）
        WeatherSceneBackground(
            condition = state.display?.condition,
            isDay = state.display?.isDay ?: true,
        )

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onOpenCardCustomize) {
                            Icon(
                                painter = painterResource(R.drawable.ic_cards_layout),
                                contentDescription = stringResource(R.string.cards_title),
                                tint = heroPrimaryText,
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (state.activeLocation?.isCurrentGps == true) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_my_location),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = heroPrimaryText,
                                )
                            }
                            Text(
                                text = state.activeLocation?.name ?: stringResource(R.string.app_name),
                                color = heroPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenCities) {
                            Icon(
                                painter = painterResource(R.drawable.ic_location_city),
                                contentDescription = stringResource(R.string.action_manage_cities),
                                tint = heroPrimaryText,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                )
            },
            bottomBar = {
                HomeBottomDock(
                    dockLocations = state.dockLocations,
                    activeLocationId = state.activeLocation?.id,
                    darkBackdrop = darkBackdrop,
                    onSelectLocation = onSelectLocation,
                    onOpenCities = onOpenCities,
                    onOpenSettings = onOpenSettings,
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // 醒目的版本更新提示横幅（检测到 GitHub Releases 新版本时显示）
                state.availableUpdate?.let { update ->
                    UpdateBanner(
                        update = update,
                        onUpdateClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                                context.startActivity(intent)
                            }
                        },
                        onDismiss = onDismissUpdate,
                    )
                }

                when {
                    state.activeLocation == null -> {
                        EmptyCitiesState(
                            modifier = Modifier.fillMaxSize(),
                            onAddCity = onOpenCities,
                        )
                    }
                    state.display == null && state.isRefreshing -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.display == null && state.error != null -> {
                        ErrorState(
                            modifier = Modifier.fillMaxSize(),
                            message = WeatherResources.errorMessage(context, state.error),
                            onRetry = onRefresh,
                        )
                    }
                    state.display != null -> {
                        PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            AnimatedContent(
                                targetState = Pair(state.activeLocation.id, state.selectedSourceId),
                                transitionSpec = {
                                    (fadeIn(tween(transitionMs, easing = FastOutSlowInEasing)) +
                                        scaleIn(tween(transitionMs, easing = FastOutSlowInEasing), initialScale = 0.975f))
                                        .togetherWith(fadeOut(tween((transitionMs * 0.7f).toInt(), easing = FastOutSlowInEasing)))
                                },
                                label = "home_city_switch",
                            ) { _ ->
                                WeatherContent(
                                    state = state,
                                    display = state.display,
                                    mapLoader = mapLoader,
                                    darkBackdrop = darkBackdrop,
                                    heroPrimaryText = heroPrimaryText,
                                    heroSecondaryText = heroSecondaryText,
                                    staleErrorText = state.error?.let {
                                        stringResource(R.string.stale_notice, WeatherResources.errorMessage(context, it))
                                    },
                                    onRetry = onRefresh,
                                    onOpenSourceSheet = { showSourceSheet = true },
                                    onRequestSwitchAqiSource = {
                                        val suggested = state.availableSources.firstOrNull { it.id == OpenMeteoProvider.ID }
                                            ?: state.availableSources.firstOrNull { it.capabilities.hasAirQuality }
                                        if (suggested != null) {
                                            pendingSwitchTarget = suggested
                                        } else {
                                            showSourceSheet = true
                                        }
                                    },
                                    onOpenWeatherMap = onOpenWeatherMap,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 底部原生 Material 3 悬浮 Dock 栏：
 * - 左侧至中右：最多 3 个城市（存在定位城市时，定位城市固定在中间，自选城市分列两侧）
 * - 最右侧：设置按钮
 */
@Composable
private fun HomeBottomDock(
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
private fun UpdateBanner(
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
private fun EmptyCitiesState(modifier: Modifier, onAddCity: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedWeatherIcon(
            condition = WeatherCondition.PARTLY_CLOUDY,
            isDay = true,
            iconRes = R.drawable.ic_wx_partly_cloudy_day,
            contentDescription = null,
            size = 84.dp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAddCity) {
            Text(stringResource(R.string.action_add_city))
        }
    }
}

@Composable
private fun ErrorState(modifier: Modifier, message: String, onRetry: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun WeatherContent(
    state: HomeUiState,
    display: WeatherDisplay,
    mapLoader: WeatherMapLoader,
    darkBackdrop: Boolean,
    heroPrimaryText: Color,
    heroSecondaryText: Color,
    staleErrorText: String?,
    onRetry: () -> Unit,
    onOpenSourceSheet: () -> Unit,
    onRequestSwitchAqiSource: () -> Unit,
    onOpenWeatherMap: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (staleErrorText != null) {
            item(key = "stale") {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = staleErrorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }

        // 上中位置：醒目居中的天气图标与核心信息
        item(key = "hero") {
            HeroSection(
                display = display,
                fromCache = state.fromCache,
                sourceName = state.sourceName,
                primaryTextColor = heroPrimaryText,
                secondaryTextColor = heroSecondaryText,
                onSwitchSource = onOpenSourceSheet,
            )
        }

        // 降雨/降雪/雷暴/大风等灾害与恶劣天气及时提醒（置顶醒目展示）
        if (display.detail.alerts.isNotEmpty() || display.detail.hazards.isNotEmpty()) {
            item(key = "hazards") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (darkBackdrop) {
                        Color(0xFF3B1F2B).copy(alpha = 0.88f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
                    },
                    contentColor = if (darkBackdrop) Color(0xFFFFD9E2) else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_alerts_title),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        display.detail.alerts.forEach { title ->
                            Text(text = title, style = MaterialTheme.typography.titleMedium)
                        }
                        display.detail.hazards.forEach { h ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = stringResource(h.titleRes), style = MaterialTheme.typography.titleMedium)
                                val desc = when {
                                    h.argText != null -> stringResource(h.descRes, h.argText)
                                    h.argInt != null -> stringResource(h.descRes, h.argInt)
                                    else -> stringResource(h.descRes)
                                }
                                Text(text = desc, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // 分钟级降水简卡（支持分钟降水的源条件渲染）
        if (display.detail.hasMinutelyRain) {
            item(key = "minutely") {
                SectionCard(title = stringResource(R.string.home_minutely_title), darkBackdrop = darkBackdrop) {
                    val peak = display.detail.minutelyPeakText
                    Text(
                        text = if (peak != null) {
                            stringResource(R.string.home_minutely_wet, peak)
                        } else {
                            stringResource(R.string.home_minutely_dry)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // 按用户自定义顺序与显示开关动态渲染主页卡片
        val visibleCards = state.cardOrder.filterNot { it in state.hiddenCards }
        visibleCards.forEach { cardId ->
            when (cardId) {
                HomeCardId.HOURLY -> if (display.hourly.isNotEmpty()) {
                    item(key = "hourly") {
                        HourlyForecastCard(
                            hourly = display.hourly,
                            aqi = display.aqi,
                            darkBackdrop = darkBackdrop,
                        )
                    }
                }
                HomeCardId.DAILY -> if (display.daily.isNotEmpty()) {
                    item(key = "daily") {
                        DailyCard(daily = display.daily, darkBackdrop = darkBackdrop)
                    }
                }
                HomeCardId.WEATHER_MAP -> state.activeLocation?.let { loc ->
                    item(key = "weather_map") {
                        WeatherMapCard(
                            lat = loc.lat,
                            lon = loc.lon,
                            wind = display.detail.wind,
                            darkBackdrop = darkBackdrop,
                            mapLoader = mapLoader,
                            onOpenFullMap = onOpenWeatherMap,
                        )
                    }
                }
                HomeCardId.CLOTHING -> item(key = "clothing") {
                    ClothingCard(advice = display.clothing, darkBackdrop = darkBackdrop)
                }
                HomeCardId.UV -> display.detail.uv?.let { uv ->
                    item(key = "uv_wide") {
                        UvIndexWideCard(uv = uv, darkBackdrop = darkBackdrop)
                    }
                }
                HomeCardId.AQI -> item(key = "aqi") {
                    if (display.aqi != null) {
                        AqiCard(aqi = display.aqi, darkBackdrop = darkBackdrop)
                    } else {
                        AqiUnavailableCard(
                            darkBackdrop = darkBackdrop,
                            onQuickSwitch = onRequestSwitchAqiSource,
                            onOpenAllSources = onOpenSourceSheet,
                        )
                    }
                }
                HomeCardId.WIND -> display.detail.wind?.let { wind ->
                    item(key = "wind_compass") {
                        WindCompassCard(wind = wind, darkBackdrop = darkBackdrop)
                    }
                }
                HomeCardId.MOON -> item(key = "moon_phase") {
                    MoonPhaseCard(moon = display.detail.moon, darkBackdrop = darkBackdrop)
                }
                HomeCardId.DETAILS -> item(key = "detail_grid") {
                    DetailSquareCardsGrid(detail = display.detail, darkBackdrop = darkBackdrop)
                }
            }
        }

        if (state.attribution.isNotEmpty()) {
            item(key = "attribution") {
                Text(
                    text = stringResource(R.string.home_data_source, state.attribution),
                    style = MaterialTheme.typography.bodySmall,
                    color = heroSecondaryText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HeroSection(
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

private enum class HourlyMetricTab { TEMP, RAIN, WIND }

@Composable
private fun HourlyCard(hourly: List<HourlyItem>, darkBackdrop: Boolean) {
    var activeTab by remember { mutableStateOf(HourlyMetricTab.TEMP) }

    GlassCard(darkBackdrop = darkBackdrop) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_hourly),
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                )
                // 轻巧 3 维度切换胶囊（气温 / 降水 / 风速）
                Surface(
                    shape = CircleShape,
                    color = if (darkBackdrop) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf(
                            HourlyMetricTab.TEMP to R.string.home_hourly_tab_temp,
                            HourlyMetricTab.RAIN to R.string.home_hourly_tab_rain,
                            HourlyMetricTab.WIND to R.string.home_hourly_tab_wind,
                        ).forEach { (tab, labelRes) ->
                            val selected = activeTab == tab
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { activeTab = tab },
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        LocalContentColor.current.copy(alpha = 0.75f)
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            val subTextColor = LocalContentColor.current.copy(alpha = 0.72f)
            val accentColor = if (darkBackdrop) Color(0xFF90CAF9) else MaterialTheme.colorScheme.primary
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                items(hourly) { item ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (item.isNow) stringResource(R.string.home_hourly_now) else item.timeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.isNow) accentColor else subTextColor,
                        )
                        Image(
                            painter = painterResource(item.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                        when (activeTab) {
                            HourlyMetricTab.TEMP -> {
                                Text(text = item.tempText, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = item.precipProbText ?: " ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accentColor,
                                )
                            }
                            HourlyMetricTab.RAIN -> {
                                Text(
                                    text = item.precipProbText ?: "0%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accentColor,
                                )
                                Text(
                                    text = item.precipAmountText ?: "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subTextColor,
                                )
                            }
                            HourlyMetricTab.WIND -> {
                                Text(
                                    text = item.windText ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = item.tempText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subTextColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCard(daily: List<DailyItem>, darkBackdrop: Boolean) {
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
private fun ClothingCard(advice: ClothingAdvice, darkBackdrop: Boolean) {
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
private fun AqiCard(aqi: AqiDisplay, darkBackdrop: Boolean) {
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
private fun MetricsGrid(metrics: List<MetricItem>, darkBackdrop: Boolean) {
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
private fun AqiUnavailableCard(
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
@Composable
private fun SwitchSourceImpactDialog(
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
