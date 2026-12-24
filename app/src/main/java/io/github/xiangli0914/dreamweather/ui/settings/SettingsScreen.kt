package io.github.xiangli0914.dreamweather.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.BuildConfig
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.units.PrecipUnit
import io.github.xiangli0914.dreamweather.core.units.PressureUnit
import io.github.xiangli0914.dreamweather.core.units.TempUnit
import io.github.xiangli0914.dreamweather.core.units.WindUnit
import io.github.xiangli0914.dreamweather.data.alerts.WeatherAlertScheduler
import io.github.xiangli0914.dreamweather.domain.model.AlertPrefs
import io.github.xiangli0914.dreamweather.domain.model.AnimationSpeed
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.ThemeMode
import io.github.xiangli0914.dreamweather.ui.theme.ThemePresets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    locations: List<SavedLocation>,
    currentSourceName: String,
    onGetCacheBytes: suspend () -> Long,
    onClearCache: suspend () -> Unit,
    onTestAlertCheck: suspend () -> Int,
    onOpenSources: () -> Unit,
    onOpenCardCustomize: () -> Unit,
    onOpenAboutAuthor: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val alertsPermDeniedText = stringResource(R.string.alerts_perm_denied)
    val alertsTestNoneText = stringResource(R.string.alerts_test_none)
    val alertsTestSentFormat = stringResource(R.string.alerts_test_sent, 0)
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var showFocusCityDialog by remember { mutableStateOf(false) }
    var alertFeedback by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            alertFeedback = alertsPermDeniedText
        }
    }

    fun updateAlerts(transform: (AlertPrefs) -> AlertPrefs) {
        val nextAlerts = transform(settings.alerts)
        if (nextAlerts.anyEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !WeatherAlertScheduler.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onUpdate { it.copy(alerts = nextAlerts) }
        WeatherAlertScheduler.syncSchedule(context, nextAlerts)
    }

    if (showFocusCityDialog && locations.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showFocusCityDialog = false },
            title = { Text(stringResource(R.string.alerts_focus_city_pick)) },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.alerts_focus_city_auto)) },
                        trailingContent = {
                            RadioButton(
                                selected = settings.alerts.focusCityId == null,
                                onClick = {
                                    updateAlerts { it.copy(focusCityId = null) }
                                    showFocusCityDialog = false
                                },
                            )
                        },
                        modifier = Modifier.clickable {
                            updateAlerts { it.copy(focusCityId = null) }
                            showFocusCityDialog = false
                        },
                    )
                    locations.forEach { loc ->
                        ListItem(
                            headlineContent = { Text(loc.name) },
                            trailingContent = {
                                RadioButton(
                                    selected = settings.alerts.focusCityId == loc.id,
                                    onClick = {
                                        updateAlerts { it.copy(focusCityId = loc.id) }
                                        showFocusCityDialog = false
                                    },
                                )
                            },
                            modifier = Modifier.clickable {
                                updateAlerts { it.copy(focusCityId = loc.id) }
                                showFocusCityDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFocusCityDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        cacheBytes = onGetCacheBytes()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 数据源入口
            item(key = "source") {
                SettingsGroup(title = stringResource(R.string.settings_source)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSources)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sources_title),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.settings_source_current, currentSourceName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 外观（主题模式 + 动态取色 / 自定义主色 + 主页卡片自定义）
            item(key = "appearance") {
                SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenCardCustomize)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.cards_title),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.cards_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedOptionRow(
                        options = listOf(
                            ThemeMode.TIME_AUTO to stringResource(R.string.settings_theme_time),
                            ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                            ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                            ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                        ),
                        selected = settings.themeMode,
                        onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } },
                    )
                    AnimatedVisibility(
                        visible = settings.themeMode == ThemeMode.TIME_AUTO,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.settings_theme_time_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.settings_anim_speed),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedOptionRow(
                        options = listOf(
                            AnimationSpeed.SOFT to stringResource(R.string.settings_anim_soft),
                            AnimationSpeed.STANDARD to stringResource(R.string.settings_anim_standard),
                            AnimationSpeed.FAST to stringResource(R.string.settings_anim_fast),
                        ),
                        selected = settings.animationSpeed,
                        onSelect = { spd -> onUpdate { it.copy(animationSpeed = spd) } },
                    )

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
                                onUpdate { it.copy(useDynamicColor = enabled) }
                            },
                            enabled = supportsDynamicColor,
                        )
                    }

                    // 未开启跟随壁纸（或低于 Android 12）时，丝滑展开预设色与自定义色相滑块
                    AnimatedVisibility(
                        visible = !supportsDynamicColor || !settings.useDynamicColor,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.settings_color),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(10.dp))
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
                                                        width = 2.5.dp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        shape = CircleShape,
                                                    )
                                                } else Modifier,
                                            )
                                            .clickable { onUpdate { it.copy(seedColor = argb) } },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.settings_color_custom),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = ThemePresets.hueOf(settings.seedColor),
                                onValueChange = { hue ->
                                    onUpdate { it.copy(seedColor = ThemePresets.colorFromHue(hue)) }
                                },
                                valueRange = 0f..360f,
                            )
                        }
                    }
                }
            }

            // 单位设置
            item(key = "units") {
                SettingsGroup(title = stringResource(R.string.settings_units)) {
                    UnitRow(
                        label = stringResource(R.string.settings_unit_temperature),
                        options = listOf(TempUnit.CELSIUS to "℃", TempUnit.FAHRENHEIT to "℉"),
                        selected = settings.units.temp,
                        onSelect = { u -> onUpdate { it.copy(units = it.units.copy(temp = u)) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    UnitRow(
                        label = stringResource(R.string.settings_unit_wind),
                        options = listOf(WindUnit.MS to "m/s", WindUnit.KMH to "km/h", WindUnit.MPH to "mph"),
                        selected = settings.units.wind,
                        onSelect = { u -> onUpdate { it.copy(units = it.units.copy(wind = u)) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    UnitRow(
                        label = stringResource(R.string.settings_unit_pressure),
                        options = listOf(PressureUnit.HPA to "hPa", PressureUnit.MMHG to "mmHg"),
                        selected = settings.units.pressure,
                        onSelect = { u -> onUpdate { it.copy(units = it.units.copy(pressure = u)) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    UnitRow(
                        label = stringResource(R.string.settings_unit_precip),
                        options = listOf(PrecipUnit.MM to "mm", PrecipUnit.INCH to "in"),
                        selected = settings.units.precip,
                        onSelect = { u -> onUpdate { it.copy(units = it.units.copy(precip = u)) } },
                    )
                }
            }

            // 天气提醒（默认全部关闭，仅按用户主动开启本地通知）
            item(key = "alerts") {
                SettingsGroup(title = stringResource(R.string.settings_alerts_title)) {
                    Text(
                        text = stringResource(R.string.settings_alerts_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    AlertSwitchRow(
                        title = stringResource(R.string.alerts_severe_title),
                        subtitle = stringResource(R.string.alerts_severe_desc),
                        checked = settings.alerts.severeWeather,
                        onCheckedChange = { on -> updateAlerts { it.copy(severeWeather = on) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    AlertSwitchRow(
                        title = stringResource(R.string.alerts_rain_1h_title),
                        subtitle = stringResource(R.string.alerts_rain_1h_desc),
                        checked = settings.alerts.rainNextHour,
                        onCheckedChange = { on -> updateAlerts { it.copy(rainNextHour = on) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    AlertSwitchRow(
                        title = stringResource(R.string.alerts_morning_title),
                        subtitle = stringResource(
                            R.string.alerts_morning_desc,
                            String.format(Locale.US, "%02d:%02d", settings.alerts.morningHour, settings.alerts.morningMinute),
                        ),
                        checked = settings.alerts.morningBriefing,
                        onCheckedChange = { on -> updateAlerts { it.copy(morningBriefing = on) } },
                    )
                    AnimatedVisibility(
                        visible = settings.alerts.morningBriefing,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        val timeText = String.format(
                            Locale.US,
                            "%02d:%02d",
                            settings.alerts.morningHour,
                            settings.alerts.morningMinute,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clickable {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            updateAlerts { it.copy(morningHour = h, morningMinute = m) }
                                        },
                                        settings.alerts.morningHour,
                                        settings.alerts.morningMinute,
                                        true,
                                    ).show()
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.alerts_morning_time_label),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AlertSwitchRow(
                        title = stringResource(R.string.alerts_city_care_title),
                        subtitle = stringResource(R.string.alerts_city_care_desc),
                        checked = settings.alerts.citySwingAndAqi,
                        onCheckedChange = { on -> updateAlerts { it.copy(citySwingAndAqi = on) } },
                    )

                    AnimatedVisibility(
                        visible = settings.alerts.citySwingAndAqi && locations.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        val focusName = locations.firstOrNull { it.id == settings.alerts.focusCityId }?.name
                            ?: stringResource(R.string.alerts_focus_city_auto)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clickable { showFocusCityDialog = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.alerts_focus_city_label),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = focusName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (settings.alerts.anyEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.alerts_keep_alive_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null),
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.alerts_keep_alive_btn))
                            }
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val count = onTestAlertCheck()
                                        alertFeedback = if (count > 0) {
                                            alertsTestSentFormat.replace("0", count.toString())
                                        } else {
                                            alertsTestNoneText
                                        }
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.alerts_test_now))
                            }
                        }
                        alertFeedback?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            // 缓存管理（自动封顶 8 MB，可一键清理）
            item(key = "storage") {
                SettingsGroup(title = stringResource(R.string.settings_storage)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_cache_desc, formatCacheSize(cacheBytes)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    onClearCache()
                                    cacheBytes = onGetCacheBytes()
                                }
                            },
                        ) {
                            Text(stringResource(R.string.settings_cache_clear))
                        }
                    }
                }
            }

            // 关于
            item(key = "about") {
                SettingsGroup(title = stringResource(R.string.settings_about)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAboutAuthor)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.about_author_title),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.about_author_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    InfoLine(stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
                    Spacer(Modifier.height(8.dp))
                    InfoLine(stringResource(R.string.settings_license), "GPL-3.0")
                    Spacer(Modifier.height(8.dp))
                    InfoLine(stringResource(R.string.settings_source_code), "github.com/XiangLi0914/DreamWeather")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun <T> UnitRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(6.dp))
    SegmentedOptionRow(options = options, selected = selected, onSelect = onSelect)
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { idx, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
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
}

@Composable
private fun AlertSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val stateDesc = stringResource(if (checked) R.string.a11y_state_on else R.string.a11y_state_off)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = stateDesc
            },
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatCacheSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}
