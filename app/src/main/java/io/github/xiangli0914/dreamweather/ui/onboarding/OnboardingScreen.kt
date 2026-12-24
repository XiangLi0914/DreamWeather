package io.github.xiangli0914.dreamweather.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.ThemeMode
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.ui.cities.CitiesUiState
import io.github.xiangli0914.dreamweather.ui.icons.AnimatedWeatherIcon
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import io.github.xiangli0914.dreamweather.ui.settings.SponsorQrCard
import io.github.xiangli0914.dreamweather.ui.theme.ThemePresets

private val QUICK_CITIES = listOf(
    GeoResult(39.9042, 116.4074, "北京", "北京市", "中国"),
    GeoResult(31.2304, 121.4737, "上海", "上海市", "中国"),
    GeoResult(23.1291, 113.2644, "广州", "广东省", "中国"),
    GeoResult(22.5431, 114.0579, "深圳", "广东省", "中国"),
    GeoResult(30.5728, 104.0668, "成都", "四川省", "中国"),
    GeoResult(30.2741, 120.1551, "杭州", "浙江省", "中国"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    citiesState: CitiesUiState,
    settings: AppSettings,
    hasLocationPermission: () -> Boolean,
    onQueryChange: (String) -> Unit,
    onLocate: (fallbackName: String, onDone: () -> Unit) -> Unit,
    onPermissionDenied: () -> Unit,
    onAddCity: (GeoResult) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val fallbackGpsName = stringResource(R.string.cities_current_location)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onLocate(fallbackGpsName) { step = 1 }
        } else {
            onPermissionDenied()
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_step, step + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onFinish) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                }
                LinearProgressIndicator(
                    progress = { (step + 1) / 4f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    TextButton(onClick = { step -= 1 }) {
                        Text(stringResource(R.string.action_back))
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Button(
                    onClick = {
                        if (step < 3) step += 1 else onFinish()
                    },
                ) {
                    Text(
                        stringResource(
                            if (step < 3) R.string.onboarding_next else R.string.onboarding_finish,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (fadeIn(tween(240, delayMillis = 50, easing = FastOutSlowInEasing)) +
                    scaleIn(tween(240, delayMillis = 50, easing = FastOutSlowInEasing), initialScale = 0.96f))
                    .togetherWith(fadeOut(tween(120, easing = FastOutSlowInEasing)))
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            label = "onboarding_step",
        ) { targetStep ->
            when (targetStep) {
                0 -> {
                    // 第 1 步：欢迎与定位权限申请
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AnimatedWeatherIcon(
                            condition = WeatherCondition.PARTLY_CLOUDY,
                            isDay = true,
                            iconRes = R.drawable.ic_wx_partly_cloudy_day,
                            contentDescription = null,
                            size = 92.dp,
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = stringResource(R.string.onboarding_loc_title),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.onboarding_loc_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(28.dp))
                        Button(
                            onClick = {
                                if (hasLocationPermission()) {
                                    onLocate(fallbackGpsName) { step = 1 }
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                        ),
                                    )
                                }
                            },
                            enabled = !citiesState.isLocating,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (citiesState.isLocating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.cities_locating))
                            } else {
                                Icon(painterResource(R.drawable.ic_my_location), contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.onboarding_loc_grant))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = { step = 1 },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.onboarding_loc_later))
                        }
                        citiesState.error?.let { err ->
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = WeatherResources.errorMessage(context, err),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                1 -> {
                    // 第 2 步：搜索与快速添加城市
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "header") {
                            Text(
                                text = stringResource(R.string.onboarding_city_title),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.onboarding_city_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item(key = "search") {
                            OutlinedTextField(
                                value = citiesState.query,
                                onValueChange = onQueryChange,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = MaterialTheme.shapes.large,
                                placeholder = { Text(stringResource(R.string.cities_search_hint)) },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                                trailingIcon = {
                                    when {
                                        citiesState.isSearching -> CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        citiesState.query.isNotEmpty() -> IconButton(onClick = { onQueryChange("") }) {
                                            Icon(painterResource(R.drawable.ic_close), contentDescription = null)
                                        }
                                    }
                                },
                            )
                        }
                        if (citiesState.savedLocations.isNotEmpty()) {
                            item(key = "picked") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    citiesState.savedLocations.forEach { loc ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    painterResource(
                                                        if (loc.isCurrentGps) R.drawable.ic_my_location else R.drawable.ic_check,
                                                    ),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                                Text(
                                                    text = loc.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (citiesState.query.trim().isNotEmpty()) {
                            itemsIndexed(
                                citiesState.searchResults,
                                key = { idx, r -> "ob_${idx}_${r.lat}_${r.lon}" },
                            ) { _, r ->
                                val sub = listOfNotNull(
                                    r.country?.takeIf { it.isNotBlank() },
                                    r.adminArea?.takeIf { it.isNotBlank() && it != r.country },
                                ).joinToString(" · ")
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAddCity(r) },
                                ) {
                                    ListItem(
                                        headlineContent = { Text(r.displayName) },
                                        supportingContent = if (sub.isNotEmpty()) {
                                            { Text(sub) }
                                        } else null,
                                        trailingContent = {
                                            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                                        },
                                    )
                                }
                            }
                        } else {
                            item(key = "popular") {
                                Text(
                                    text = stringResource(R.string.onboarding_city_popular),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    QUICK_CITIES.forEach { geo ->
                                        AssistChip(
                                            onClick = { onAddCity(geo) },
                                            label = { Text(geo.displayName) },
                                            leadingIcon = {
                                                Icon(
                                                    painterResource(R.drawable.ic_add),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // 第 3 步：主题模式与配色实时预览
                    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_theme_title),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = stringResource(R.string.onboarding_theme_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_theme),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(8.dp))
                                val themeOptions = listOf(
                                    ThemeMode.TIME_AUTO to stringResource(R.string.settings_theme_time),
                                    ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                                    ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                                    ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    themeOptions.forEachIndexed { idx, (mode, label) ->
                                        SegmentedButton(
                                            selected = settings.themeMode == mode,
                                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                            shape = SegmentedButtonDefaults.itemShape(idx, themeOptions.size),
                                            icon = {},
                                            label = {
                                                Text(
                                                    text = label,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }
                                if (settings.themeMode == ThemeMode.TIME_AUTO) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.settings_theme_time_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.settings_color_dynamic),
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Text(
                                            text = stringResource(
                                                if (supportsDynamicColor) R.string.settings_color_dynamic_desc
                                                else R.string.settings_color_dynamic_unsupported,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = supportsDynamicColor && settings.useDynamicColor,
                                        onCheckedChange = { enabled ->
                                            onUpdateSettings { it.copy(useDynamicColor = enabled) }
                                        },
                                        enabled = supportsDynamicColor,
                                    )
                                }
                                if (!supportsDynamicColor || !settings.useDynamicColor) {
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        ThemePresets.colors.forEach { argb ->
                                            val selected = settings.seedColor == argb
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(argb))
                                                    .then(
                                                        if (selected) {
                                                            Modifier.border(
                                                                2.5.dp,
                                                                MaterialTheme.colorScheme.onSurface,
                                                                CircleShape,
                                                            )
                                                        } else Modifier,
                                                    )
                                                    .clickable { onUpdateSettings { it.copy(seedColor = argb) } },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        painterResource(R.drawable.ic_check),
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Slider(
                                        value = ThemePresets.hueOf(settings.seedColor),
                                        onValueChange = { hue ->
                                            onUpdateSettings { it.copy(seedColor = ThemePresets.colorFromHue(hue)) }
                                        },
                                        valueRange = 0f..360f,
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_cards_tip),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_cards_layout),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.onboarding_tip_top_left),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_location_city),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.onboarding_tip_top_right),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }

                        // 按需天气提醒功能介绍卡（默认全关，可在设置中按需开启）
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_item_1),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_item_2),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_item_3),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_item_4),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_alerts_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                else -> {
                    // 第 4 步：支持开源作者（可选，微信/支付宝赞赏码）
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "sponsor_title") {
                            Text(
                                text = stringResource(R.string.onboarding_sponsor_title),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                        item(key = "sponsor_card") {
                            SponsorQrCard()
                        }
                    }
                }
            }
        }
    }
}
