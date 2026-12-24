package io.github.xiangli0914.dreamweather.domain.model

import kotlinx.serialization.Serializable

/**
 * 归一化后的天气快照。内部统一标准单位：温度 ℃、风速 m/s、气压 hPa、降水 mm、能见度 km。
 * 数据源不提供的字段为 null，UI 遇到 null 直接隐藏对应项。
 */
@Serializable
data class WeatherSnapshot(
    val schemaVersion: Int = SCHEMA_VERSION,
    val sourceId: String,
    val fetchedAtEpochSec: Long,
    /** 目标地点相对 UTC 的偏移（秒），用于按当地时间展示。 */
    val utcOffsetSec: Int = 0,
    val current: CurrentWeather,
    val minutely: List<MinutelyPoint> = emptyList(),
    val hourly: List<HourlyWeather> = emptyList(),
    val daily: List<DailyWeather> = emptyList(),
    val airQuality: AirQuality? = null,
    val alerts: List<WeatherAlert> = emptyList(),
) {
    companion object {
        /** 结构变更时递增，旧缓存会被视为失效。 */
        const val SCHEMA_VERSION = 1
    }
}

@Serializable
data class CurrentWeather(
    val timeEpochSec: Long,
    val condition: WeatherCondition,
    val isDay: Boolean = true,
    val temperatureC: Double,
    val apparentC: Double? = null,
    val humidityPct: Int? = null,
    val windSpeedMs: Double? = null,
    val windDirDeg: Int? = null,
    val windGustMs: Double? = null,
    val pressureHpa: Double? = null,
    val precipitationMm: Double? = null,
    val cloudCoverPct: Int? = null,
    val visibilityKm: Double? = null,
    val uvIndex: Double? = null,
    val dewPointC: Double? = null,
)

@Serializable
data class HourlyWeather(
    val timeEpochSec: Long,
    val condition: WeatherCondition,
    val isDay: Boolean = true,
    val temperatureC: Double,
    val precipitationProbPct: Int? = null,
    val precipitationMm: Double? = null,
    val windSpeedMs: Double? = null,
)

@Serializable
data class DailyWeather(
    val dateEpochSec: Long,
    val condition: WeatherCondition,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipitationProbPct: Int? = null,
    val precipitationSumMm: Double? = null,
    val sunriseEpochSec: Long? = null,
    val sunsetEpochSec: Long? = null,
    val uvIndexMax: Double? = null,
    val windSpeedMaxMs: Double? = null,
)

@Serializable
data class MinutelyPoint(
    val timeEpochSec: Long,
    val precipitationMmPerHour: Double,
)

@Serializable
data class AirQuality(
    /** 指数值（[standard] 指明口径，如 "US"、"CN"、"EU"）。 */
    val aqi: Int? = null,
    val standard: String = "US",
    val pm25: Double? = null,
    val pm10: Double? = null,
    val o3: Double? = null,
    val no2: Double? = null,
)

@Serializable
enum class AlertSeverity { MINOR, MODERATE, SEVERE, EXTREME, UNKNOWN }

@Serializable
data class WeatherAlert(
    val title: String,
    val severity: AlertSeverity = AlertSeverity.UNKNOWN,
    val description: String = "",
    val startEpochSec: Long? = null,
    val endEpochSec: Long? = null,
    val sender: String? = null,
)
