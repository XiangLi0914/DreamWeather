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
                            @Suppress("UnusedContentLambdaTargetStateParameter")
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

