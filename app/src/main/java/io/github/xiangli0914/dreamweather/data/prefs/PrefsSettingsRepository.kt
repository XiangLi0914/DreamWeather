package io.github.xiangli0914.dreamweather.data.prefs

import android.content.Context
import android.content.SharedPreferences
import io.github.xiangli0914.dreamweather.core.units.PrecipUnit
import io.github.xiangli0914.dreamweather.core.units.PressureUnit
import io.github.xiangli0914.dreamweather.core.units.TempUnit
import io.github.xiangli0914.dreamweather.core.units.UnitPrefs
import io.github.xiangli0914.dreamweather.core.units.WindUnit
import io.github.xiangli0914.dreamweather.domain.model.AlertPrefs
import io.github.xiangli0914.dreamweather.domain.model.AnimationSpeed
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.HomeCardId
import io.github.xiangli0914.dreamweather.domain.model.ThemeMode
import io.github.xiangli0914.dreamweather.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 轻量偏好存储：SharedPreferences + StateFlow，零额外依赖。 */
class PrefsSettingsRepository(context: Context) : SettingsRepository {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("dw_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        write(next)
        _settings.value = next
    }

    private fun read(): AppSettings = AppSettings(
        units = UnitPrefs(
            temp = enumOrDefault(prefs.getString(K_TEMP, null), TempUnit.CELSIUS),
            wind = enumOrDefault(prefs.getString(K_WIND, null), WindUnit.MS),
            pressure = enumOrDefault(prefs.getString(K_PRESSURE, null), PressureUnit.HPA),
            precip = enumOrDefault(prefs.getString(K_PRECIP, null), PrecipUnit.MM),
        ),
        themeMode = enumOrDefault(prefs.getString(K_THEME, null), ThemeMode.TIME_AUTO),
        animationSpeed = enumOrDefault(prefs.getString(K_ANIM_SPEED, null), AnimationSpeed.SOFT),
        useDynamicColor = prefs.getBoolean(K_DYNAMIC_COLOR, true),
        seedColor = prefs.getInt(K_SEED_COLOR, AppSettings.DEFAULT_SEED_COLOR),
        selectedLocationId = prefs.getString(K_LOCATION_ID, null),
        selectedSourceId = prefs.getString(K_SOURCE_ID, AppSettings.DEFAULT_SOURCE_ID)
            ?: AppSettings.DEFAULT_SOURCE_ID,
        onboardingCompleted = prefs.getBoolean(K_ONBOARDING, false),
        cardOrder = parseCardOrder(prefs.getString(K_CARD_ORDER, null)),
        hiddenCards = parseHiddenCards(prefs.getString(K_HIDDEN_CARDS, null)),
        alerts = AlertPrefs(
            severeWeather = prefs.getBoolean(K_ALERT_SEVERE, false),
            rainNextHour = prefs.getBoolean(K_ALERT_RAIN_1H, false),
            morningBriefing = prefs.getBoolean(K_ALERT_MORNING, false),
            morningHour = prefs.getInt(K_ALERT_MORNING_HOUR, 7).coerceIn(0, 23),
            morningMinute = prefs.getInt(K_ALERT_MORNING_MIN, 30).coerceIn(0, 59),
            citySwingAndAqi = prefs.getBoolean(K_ALERT_SWING_AQI, false),
            focusCityId = prefs.getString(K_ALERT_CITY_ID, null),
        ),
    )

    private fun write(s: AppSettings) {
        prefs.edit()
            .putString(K_TEMP, s.units.temp.name)
            .putString(K_WIND, s.units.wind.name)
            .putString(K_PRESSURE, s.units.pressure.name)
            .putString(K_PRECIP, s.units.precip.name)
            .putString(K_THEME, s.themeMode.name)
            .putString(K_ANIM_SPEED, s.animationSpeed.name)
            .putBoolean(K_DYNAMIC_COLOR, s.useDynamicColor)
            .putInt(K_SEED_COLOR, s.seedColor)
            .putString(K_LOCATION_ID, s.selectedLocationId)
            .putString(K_SOURCE_ID, s.selectedSourceId)
            .putBoolean(K_ONBOARDING, s.onboardingCompleted)
            .putString(K_CARD_ORDER, s.cardOrder.joinToString(",") { it.name })
            .putString(K_HIDDEN_CARDS, s.hiddenCards.joinToString(",") { it.name })
            .putBoolean(K_ALERT_SEVERE, s.alerts.severeWeather)
            .putBoolean(K_ALERT_RAIN_1H, s.alerts.rainNextHour)
            .putBoolean(K_ALERT_MORNING, s.alerts.morningBriefing)
            .putInt(K_ALERT_MORNING_HOUR, s.alerts.morningHour)
            .putInt(K_ALERT_MORNING_MIN, s.alerts.morningMinute)
            .putBoolean(K_ALERT_SWING_AQI, s.alerts.citySwingAndAqi)
            .putString(K_ALERT_CITY_ID, s.alerts.focusCityId)
            .apply()
    }

    private fun parseCardOrder(raw: String?): List<HomeCardId> {
        if (raw.isNullOrBlank()) return HomeCardId.entries
        val saved = raw.split(',').mapNotNull { runCatching { HomeCardId.valueOf(it) }.getOrNull() }.distinct()
        val missing = HomeCardId.entries.filterNot { it in saved }
        return saved + missing
    }

    private fun parseHiddenCards(raw: String?): Set<HomeCardId> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',').mapNotNull { runCatching { HomeCardId.valueOf(it) }.getOrNull() }.toSet()
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(raw: String?, default: E): E =
        raw?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    companion object {
        private const val K_TEMP = "unit_temp"
        private const val K_WIND = "unit_wind"
        private const val K_PRESSURE = "unit_pressure"
        private const val K_PRECIP = "unit_precip"
        private const val K_THEME = "theme_mode"
        private const val K_ANIM_SPEED = "animation_speed"
        private const val K_DYNAMIC_COLOR = "use_dynamic_color"
        private const val K_SEED_COLOR = "seed_color"
        private const val K_LOCATION_ID = "selected_location_id"
        private const val K_SOURCE_ID = "selected_source_id"
        private const val K_ONBOARDING = "onboarding_completed"
        private const val K_CARD_ORDER = "card_order"
        private const val K_HIDDEN_CARDS = "hidden_cards"
        private const val K_ALERT_SEVERE = "alert_severe"
        private const val K_ALERT_RAIN_1H = "alert_rain_1h"
        private const val K_ALERT_MORNING = "alert_morning"
        private const val K_ALERT_MORNING_HOUR = "alert_morning_hour"
        private const val K_ALERT_MORNING_MIN = "alert_morning_min"
        private const val K_ALERT_SWING_AQI = "alert_swing_aqi"
        private const val K_ALERT_CITY_ID = "alert_city_id"
    }
}
