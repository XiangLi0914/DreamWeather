package io.github.xiangli0914.dreamweather.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.astronomy.AstronomyUtils
import io.github.xiangli0914.dreamweather.core.astronomy.MoonInfo
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.core.units.UnitFormatter
import io.github.xiangli0914.dreamweather.core.units.UnitPrefs
import io.github.xiangli0914.dreamweather.data.update.AppUpdateInfo
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.HomeCardId
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import io.github.xiangli0914.dreamweather.ui.sources.SourceItem
import java.util.Locale

data class HomeUiState(
    val locations: List<SavedLocation> = emptyList(),
    val dockLocations: List<SavedLocation> = emptyList(),
    val activeLocation: SavedLocation? = null,
    val selectedSourceId: String = "",
    val sourceName: String = "",
    val attribution: String = "",
    val availableSources: List<SourceItem> = emptyList(),
    val availableUpdate: AppUpdateInfo? = null,
    val cardOrder: List<HomeCardId> = HomeCardId.entries,
    val hiddenCards: Set<HomeCardId> = emptySet(),
    val isRefreshing: Boolean = false,
    val fromCache: Boolean = false,
    val error: AppError? = null,
    val display: WeatherDisplay? = null,
)

data class WeatherDisplay(
    val currentTemp: String,
    val condition: WeatherCondition,
    val isDay: Boolean,
    @StringRes val conditionRes: Int,
    @DrawableRes val iconRes: Int,
    val highTemp: String?,
    val lowTemp: String?,
    val feelsLike: String?,
    val updatedTime: String,
    val hourly: List<HourlyItem>,
    val daily: List<DailyItem>,
    val metrics: List<MetricItem>,
    val aqi: AqiDisplay?,
    val clothing: ClothingAdvice,
    val detail: WeatherDetailDisplay,
)

/** 丰富的可视化详情卡片展示模型（风向罗盘、月相、日出轨迹、UV 刻度、气压仪表盘等）。 */
data class WeatherDetailDisplay(
    val wind: WindDetail?,
    val moon: MoonInfo,
    val sun: SunDetail?,
    val uv: UvDetail?,
    val feelsLikeValue: String?,
    val feelsLikeDeltaC: Double?,
    val precipTodayText: String?,
    val nextRainDayLabel: String?,
    val nextRainAmountText: String?,
    val visibilityKm: Double?,
    val visibilityText: String?,
    val humidityText: String?,
    val dewPointText: String?,
    val pressureHpa: Double?,
    val pressureText: String?,
    val minutelyPeakText: String?,
    val hasMinutelyRain: Boolean,
    val alerts: List<String>,
    val hazards: List<HazardNotice>,
)

data class HazardNotice(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val argText: String? = null,
    val argInt: Int? = null,
    val isSevere: Boolean = false,
)

data class WindDetail(
    val beaufort: Int,
    val speedMs: Double,
    val speedText: String,
    val gustText: String?,
    val dirDeg: Int?,
)

data class SunDetail(
    val sunriseText: String,
    val sunsetText: String,
    /** 当前时刻在日出到日落间的进度（<0 未出，0..1 白天，>1 已落）。 */
    val progress: Float,
)

data class UvDetail(
    val value: Double,
    val maxToday: Double,
    val isEstimated: Boolean = false,
)

data class ClothingAdvice(
    @StringRes val headlineRes: Int,
    val tipResList: List<Int>,
)

data class HourlyItem(
    val timeText: String,
    val isNow: Boolean,
    @DrawableRes val iconRes: Int,
    val tempText: String,
    val tempC: Double,
    val precipProbPct: Int,
    val precipProbText: String?,
    val precipAmountText: String?,
    val windSpeedMs: Double,
    val windText: String?,
)

data class DailyItem(
    val dayLabel: String,
    val dateLabel: String,
    val isToday: Boolean,
    @DrawableRes val iconRes: Int,
    val precipProbText: String?,
    val lowText: String,
    val highText: String,
    /** 在多日全局温差范围中的起点/终点比例（0f..1f）。 */
    val barStartFraction: Float,
    val barEndFraction: Float,
    /** 仅“今天”有效：当前温度在全局温差条上的位置比例（0f..1f）。 */
    val currentTempFraction: Float? = null,
)

enum class MetricKind {
    FEELS_LIKE, HUMIDITY, WIND, PRESSURE, UV, VISIBILITY, DEW_POINT, PRECIPITATION, CLOUD_COVER
}

data class MetricItem(
    val kind: MetricKind,
    val value: String,
    val windDirDeg: Int? = null,
)

data class AqiDisplay(
    val aqi: Int?,
    val standard: String,
    @StringRes val levelRes: Int?,
    /** 归一化到 0f..1f，用于彩虹刻度条指示点位置。 */
    val progressFraction: Float,
    val pm25: String?,
    val pm10: String?,
)

/** 纯展示层映射：将标准单位的 [WeatherSnapshot] 按用户单位设置格式化为 UI 模型。 */
object WeatherDisplayMapper {
    fun map(
        snapshot: WeatherSnapshot,
        units: UnitPrefs,
        capabilities: ProviderCapabilities?,
        lat: Double = 35.0,
        lon: Double = 105.0,
        locale: Locale = Locale.getDefault(),
    ): WeatherDisplay {
        val cur = snapshot.current
        val offset = snapshot.utcOffsetSec
        val today = TimeFormat.localDate(cur.timeEpochSec, offset)
        val firstDay = snapshot.daily.firstOrNull()

        val hourly = snapshot.hourly.mapIndexed { idx, h ->
            HourlyItem(
                timeText = TimeFormat.hourMinute(h.timeEpochSec, offset),
                isNow = idx == 0,
                iconRes = WeatherResources.iconRes(h.condition, h.isDay),
                tempText = UnitFormatter.temperature(h.temperatureC, units.temp),
                tempC = h.temperatureC,
                precipProbPct = (h.precipitationProbPct ?: 0).coerceIn(0, 100),
                precipProbText = h.precipitationProbPct?.takeIf { it > 0 }?.let(UnitFormatter::percent),
                precipAmountText = h.precipitationMm?.let { UnitFormatter.precipitation(it, units.precip) },
                windSpeedMs = (h.windSpeedMs ?: 0.0).coerceAtLeast(0.0),
                windText = h.windSpeedMs?.let { UnitFormatter.wind(it, units.wind) },
            )
        }

        val globalMin = snapshot.daily.minOfOrNull { it.tempMinC } ?: cur.temperatureC
        val globalMax = snapshot.daily.maxOfOrNull { it.tempMaxC } ?: cur.temperatureC
        val span = (globalMax - globalMin).coerceAtLeast(1.0)

        val daily = snapshot.daily.mapIndexed { idx, d ->
            val date = TimeFormat.localDate(d.dateEpochSec, offset)
            val isToday = idx == 0 && date == today
            val startFrac = ((d.tempMinC - globalMin) / span).toFloat().coerceIn(0f, 1f)
            val endFrac = ((d.tempMaxC - globalMin) / span).toFloat().coerceIn(startFrac, 1f)
            val curFrac = if (isToday) {
                ((cur.temperatureC - globalMin) / span).toFloat().coerceIn(startFrac, endFrac)
            } else null
            DailyItem(
                dayLabel = TimeFormat.weekdayShort(date, locale),
                dateLabel = TimeFormat.monthDay(date),
                isToday = isToday,
                iconRes = WeatherResources.iconRes(d.condition, isDay = true),
                precipProbText = d.precipitationProbPct?.takeIf { it > 0 }?.let(UnitFormatter::percent),
                lowText = UnitFormatter.temperature(d.tempMinC, units.temp),
                highText = UnitFormatter.temperature(d.tempMaxC, units.temp),
                barStartFraction = startFrac,
                barEndFraction = endFrac,
                currentTempFraction = curFrac,
            )
        }

        val metrics = buildList {
            cur.apparentC?.let { add(MetricItem(MetricKind.FEELS_LIKE, UnitFormatter.temperature(it, units.temp))) }
            cur.humidityPct?.let { add(MetricItem(MetricKind.HUMIDITY, UnitFormatter.percent(it))) }
            cur.windSpeedMs?.let { add(MetricItem(MetricKind.WIND, UnitFormatter.wind(it, units.wind), cur.windDirDeg)) }
            cur.pressureHpa?.let { add(MetricItem(MetricKind.PRESSURE, UnitFormatter.pressure(it, units.pressure))) }
            cur.uvIndex?.let { add(MetricItem(MetricKind.UV, UnitFormatter.oneDecimal(it))) }
            cur.visibilityKm?.let { add(MetricItem(MetricKind.VISIBILITY, UnitFormatter.visibilityKm(it))) }
            cur.dewPointC?.let { add(MetricItem(MetricKind.DEW_POINT, UnitFormatter.temperature(it, units.temp))) }
            cur.precipitationMm?.takeIf { it > 0.0 }?.let {
                add(MetricItem(MetricKind.PRECIPITATION, UnitFormatter.precipitation(it, units.precip)))
            }
            cur.cloudCoverPct?.let { add(MetricItem(MetricKind.CLOUD_COVER, UnitFormatter.percent(it))) }
        }

        val showAqi = capabilities?.hasAirQuality != false
        val aqi = if (showAqi) snapshot.airQuality?.toDisplay() else null
        val clothing = buildClothingAdvice(snapshot)
        val detail = buildDetail(snapshot, units, lat, lon, locale)

        return WeatherDisplay(
            currentTemp = UnitFormatter.temperature(cur.temperatureC, units.temp),
            condition = cur.condition,
            isDay = cur.isDay,
            conditionRes = WeatherResources.labelRes(cur.condition),
            iconRes = WeatherResources.iconRes(cur.condition, cur.isDay),
            highTemp = firstDay?.let { UnitFormatter.temperature(it.tempMaxC, units.temp) },
            lowTemp = firstDay?.let { UnitFormatter.temperature(it.tempMinC, units.temp) },
            feelsLike = cur.apparentC?.let { UnitFormatter.temperature(it, units.temp) },
            updatedTime = TimeFormat.hourMinute(snapshot.fetchedAtEpochSec, offset),
            hourly = hourly,
            daily = daily,
            metrics = metrics,
            aqi = aqi,
            clothing = clothing,
            detail = detail,
        )
    }

    private fun buildDetail(
        snapshot: WeatherSnapshot,
        units: UnitPrefs,
        lat: Double,
        lon: Double,
        locale: Locale,
    ): WeatherDetailDisplay {
        val cur = snapshot.current
        val offset = snapshot.utcOffsetSec
        val today = snapshot.daily.firstOrNull()

        val wind = cur.windSpeedMs?.let { ms ->
            WindDetail(
                beaufort = AstronomyUtils.beaufortScale(ms),
                speedMs = ms,
                speedText = UnitFormatter.wind(ms, units.wind),
                gustText = cur.windGustMs?.let { UnitFormatter.wind(it, units.wind) },
                dirDeg = cur.windDirDeg,
            )
        }

        val sun = if (today?.sunriseEpochSec != null && today.sunsetEpochSec != null) {
            val sr = today.sunriseEpochSec
            val ss = today.sunsetEpochSec
            val progress = if (ss > sr) {
                ((cur.timeEpochSec - sr).toFloat() / (ss - sr).toFloat()).coerceIn(-0.15f, 1.15f)
            } else 0.5f
            SunDetail(
                sunriseText = TimeFormat.hourMinute(sr, offset),
                sunsetText = TimeFormat.hourMinute(ss, offset),
                progress = progress,
            )
        } else null

        // 数据源提供实测 UV 时优先使用；仅在源未提供时按纬度、季节太阳高度角与云量推算
        val uv = (cur.uvIndex ?: today?.uvIndexMax)?.let { v ->
            UvDetail(value = v, maxToday = maxOf(v, today?.uvIndexMax ?: v), isEstimated = false)
        } ?: run {
            val est = AstronomyUtils.estimateUvIndex(cur.timeEpochSec, lat, lon, cur.cloudCoverPct)
            val estMax = AstronomyUtils.estimateDailyMaxUvIndex(cur.timeEpochSec, offset, lat, lon, cur.cloudCoverPct)
            UvDetail(value = est, maxToday = maxOf(est, estMax), isEstimated = true)
        }

        val hazards = detectHazards(snapshot, offset)

        val precipToday = today?.precipitationSumMm ?: cur.precipitationMm
        val nextRain = snapshot.daily.drop(1).firstOrNull { (it.precipitationSumMm ?: 0.0) >= 0.5 }
        val nextRainDay = nextRain?.let { TimeFormat.weekdayShort(TimeFormat.localDate(it.dateEpochSec, offset), locale) }
        val nextRainAmt = nextRain?.precipitationSumMm?.let { UnitFormatter.precipitation(it, units.precip) }

        val peakMinutely = snapshot.minutely.maxOfOrNull { it.precipitationMmPerHour } ?: 0.0

        return WeatherDetailDisplay(
            wind = wind,
            moon = AstronomyUtils.moonInfo(cur.timeEpochSec),
            sun = sun,
            uv = uv,
            feelsLikeValue = cur.apparentC?.let { UnitFormatter.temperature(it, units.temp) },
            feelsLikeDeltaC = cur.apparentC?.let { it - cur.temperatureC },
            precipTodayText = precipToday?.let { UnitFormatter.precipitation(it, units.precip) },
            nextRainDayLabel = nextRainDay,
            nextRainAmountText = nextRainAmt,
            visibilityKm = cur.visibilityKm,
            visibilityText = cur.visibilityKm?.let(UnitFormatter::visibilityKm),
            humidityText = cur.humidityPct?.let(UnitFormatter::percent),
            dewPointText = cur.dewPointC?.let { UnitFormatter.temperature(it, units.temp) },
            pressureHpa = cur.pressureHpa,
            pressureText = cur.pressureHpa?.let { UnitFormatter.pressure(it, units.pressure) },
            minutelyPeakText = if (snapshot.minutely.isNotEmpty() && peakMinutely > 0.05) {
                UnitFormatter.precipitation(peakMinutely, units.precip)
            } else null,
            hasMinutelyRain = snapshot.minutely.isNotEmpty(),
            alerts = snapshot.alerts.map { it.title }.filter { it.isNotBlank() },
            hazards = hazards,
        )
    }

    /** 纯端侧扫描当前与未来 12 小时预报，及时生成降雨/降雪/雷暴/大风/极端温度提醒。 */
    private fun detectHazards(snapshot: WeatherSnapshot, utcOffsetSec: Int): List<HazardNotice> = buildList {
        val cur = snapshot.current
        val next12h = snapshot.hourly.take(12)

        val thunderSet = setOf(WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL)
        val snowSet = setOf(
            WeatherCondition.SNOW_LIGHT, WeatherCondition.SNOW, WeatherCondition.SNOW_HEAVY,
            WeatherCondition.SNOW_GRAINS, WeatherCondition.SNOW_SHOWERS, WeatherCondition.SLEET,
        )
        val rainSet = setOf(
            WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE, WeatherCondition.RAIN_LIGHT,
            WeatherCondition.RAIN, WeatherCondition.RAIN_HEAVY, WeatherCondition.FREEZING_RAIN,
            WeatherCondition.RAIN_SHOWERS,
        )

        if (cur.condition in thunderSet || next12h.any { it.condition in thunderSet }) {
            add(HazardNotice(R.string.hazard_thunder_title, R.string.hazard_thunder_desc, isSevere = true))
        } else {
            val snowHour = next12h.firstOrNull { it.condition in snowSet }
            val rainHour = next12h.firstOrNull {
                it.condition in rainSet || (it.precipitationProbPct ?: 0) >= 60 || (it.precipitationMm ?: 0.0) >= 0.8
            }
            if (cur.condition in snowSet || snowHour != null) {
                val time = snowHour?.let { TimeFormat.hourMinute(it.timeEpochSec, utcOffsetSec) } ?: "当前"
                add(HazardNotice(R.string.hazard_snow_title, R.string.hazard_snow_desc, argText = time, isSevere = true))
            } else if (cur.condition in rainSet || rainHour != null) {
                val time = rainHour?.let { TimeFormat.hourMinute(it.timeEpochSec, utcOffsetSec) } ?: "当前"
                add(HazardNotice(R.string.hazard_rain_title, R.string.hazard_rain_desc, argText = time))
            }
        }

        val maxWind = maxOf(
            cur.windSpeedMs ?: 0.0,
            next12h.mapNotNull { it.windSpeedMs }.maxOrNull() ?: 0.0,
        )
        if (maxWind >= 10.8) {
            add(
                HazardNotice(
                    R.string.hazard_wind_title,
                    R.string.hazard_wind_desc,
                    argInt = AstronomyUtils.beaufortScale(maxWind),
                    isSevere = true,
                ),
            )
        }

        val today = snapshot.daily.firstOrNull()
        val maxT = maxOf(cur.temperatureC, today?.tempMaxC ?: cur.temperatureC)
        val minT = minOf(cur.temperatureC, today?.tempMinC ?: cur.temperatureC)
        if (maxT >= 35.0) {
            add(HazardNotice(R.string.hazard_extreme_heat_title, R.string.hazard_extreme_heat_desc, isSevere = true))
        } else if (minT <= -10.0) {
            add(HazardNotice(R.string.hazard_extreme_cold_title, R.string.hazard_extreme_cold_desc, isSevere = true))
        }
    }

    private fun buildClothingAdvice(snapshot: WeatherSnapshot): ClothingAdvice {
        val cur = snapshot.current
        val today = snapshot.daily.firstOrNull()
        val effectiveTemp = cur.apparentC ?: cur.temperatureC
        val headlineRes = when {
            effectiveTemp < 0.0 -> R.string.clothing_freezing
            effectiveTemp < 10.0 -> R.string.clothing_cold
            effectiveTemp < 17.0 -> R.string.clothing_chilly
            effectiveTemp < 23.0 -> R.string.clothing_mild
            effectiveTemp < 29.0 -> R.string.clothing_warm
            else -> R.string.clothing_hot
        }

        val tips = buildList {
            if (today != null && (today.tempMaxC - today.tempMinC) >= 10.0) {
                add(R.string.clothing_tip_temp_swing)
            }
            val isSnowy = cur.condition in setOf(
                WeatherCondition.SNOW_LIGHT, WeatherCondition.SNOW, WeatherCondition.SNOW_HEAVY,
                WeatherCondition.SNOW_GRAINS, WeatherCondition.SNOW_SHOWERS, WeatherCondition.SLEET,
            )
            val isRainy = cur.condition in setOf(
                WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE, WeatherCondition.RAIN_LIGHT,
                WeatherCondition.RAIN, WeatherCondition.RAIN_HEAVY, WeatherCondition.FREEZING_RAIN,
                WeatherCondition.RAIN_SHOWERS, WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL,
            ) || (today?.precipitationProbPct ?: 0) >= 50 || (cur.precipitationMm ?: 0.0) > 0.1
            if (isSnowy) {
                add(R.string.clothing_tip_snow)
            } else if (isRainy) {
                add(R.string.clothing_tip_rain)
            }
            if ((cur.windSpeedMs ?: 0.0) >= 7.0 || cur.condition == WeatherCondition.WINDY) {
                add(R.string.clothing_tip_wind)
            }
            val uv = maxOf(cur.uvIndex ?: 0.0, today?.uvIndexMax ?: 0.0)
            if (uv >= 6.0) {
                add(R.string.clothing_tip_uv)
            }
        }
        return ClothingAdvice(headlineRes = headlineRes, tipResList = tips)
    }

    private fun AirQuality.toDisplay(): AqiDisplay = AqiDisplay(
        aqi = aqi,
        standard = standard,
        levelRes = aqi?.let(WeatherResources::aqiLabelRes),
        progressFraction = ((aqi ?: 0) / 300f).coerceIn(0f, 1f),
        pm25 = pm25?.let { "${UnitFormatter.oneDecimal(it)} μg/m³" },
        pm10 = pm10?.let { "${UnitFormatter.oneDecimal(it)} μg/m³" },
    )
}
