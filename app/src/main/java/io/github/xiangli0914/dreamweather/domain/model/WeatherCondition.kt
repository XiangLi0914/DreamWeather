package io.github.xiangli0914.dreamweather.domain.model

import kotlinx.serialization.Serializable

/** 标准天气状况（对齐 WMO 4677 / Open-Meteo weather code 分组）。UI 图标只依赖此枚举。 */
@Serializable
enum class WeatherCondition {
    CLEAR, MAINLY_CLEAR, PARTLY_CLOUDY, OVERCAST, FOG,
    DRIZZLE, FREEZING_DRIZZLE, RAIN_LIGHT, RAIN, RAIN_HEAVY, FREEZING_RAIN,
    SNOW_LIGHT, SNOW, SNOW_HEAVY, SNOW_GRAINS, SLEET,
    RAIN_SHOWERS, SNOW_SHOWERS, THUNDERSTORM, THUNDERSTORM_HAIL,
    HAZE, DUST, WINDY, UNKNOWN;

    companion object {
        fun fromWmo(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1 -> MAINLY_CLEAR
            2 -> PARTLY_CLOUDY
            3 -> OVERCAST
            4, 5 -> HAZE
            6, 7, 8, 9 -> DUST
            10, 45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57 -> FREEZING_DRIZZLE
            61 -> RAIN_LIGHT
            63 -> RAIN
            65 -> RAIN_HEAVY
            66, 67 -> FREEZING_RAIN
            71 -> SNOW_LIGHT
            73 -> SNOW
            75 -> SNOW_HEAVY
            77 -> SNOW_GRAINS
            80, 81, 82 -> RAIN_SHOWERS
            85, 86 -> SNOW_SHOWERS
            95 -> THUNDERSTORM
            96, 99 -> THUNDERSTORM_HAIL
            else -> UNKNOWN
        }
    }
}
