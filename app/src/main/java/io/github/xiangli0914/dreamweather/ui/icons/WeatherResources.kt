package io.github.xiangli0914.dreamweather.ui.icons

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import kotlin.math.roundToInt

object WeatherResources {

    @DrawableRes
    fun iconRes(condition: WeatherCondition, isDay: Boolean = true): Int = when (condition) {
        WeatherCondition.CLEAR, WeatherCondition.MAINLY_CLEAR ->
            if (isDay) R.drawable.ic_wx_clear_day else R.drawable.ic_wx_clear_night
        WeatherCondition.PARTLY_CLOUDY ->
            if (isDay) R.drawable.ic_wx_partly_cloudy_day else R.drawable.ic_wx_partly_cloudy_night
        WeatherCondition.OVERCAST -> R.drawable.ic_wx_cloudy
        WeatherCondition.FOG -> R.drawable.ic_wx_fog
        WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE -> R.drawable.ic_wx_drizzle
        WeatherCondition.RAIN_LIGHT, WeatherCondition.RAIN, WeatherCondition.RAIN_HEAVY,
        WeatherCondition.FREEZING_RAIN, WeatherCondition.RAIN_SHOWERS -> R.drawable.ic_wx_rain
        WeatherCondition.SNOW_LIGHT, WeatherCondition.SNOW, WeatherCondition.SNOW_HEAVY,
        WeatherCondition.SNOW_GRAINS, WeatherCondition.SNOW_SHOWERS -> R.drawable.ic_wx_snow
        WeatherCondition.SLEET -> R.drawable.ic_wx_sleet
        WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL -> R.drawable.ic_wx_thunder
        WeatherCondition.HAZE, WeatherCondition.DUST -> R.drawable.ic_wx_haze
        WeatherCondition.WINDY -> R.drawable.ic_wx_windy
        WeatherCondition.UNKNOWN -> R.drawable.ic_wx_cloudy
    }

    @StringRes
    fun labelRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR -> R.string.wx_clear
        WeatherCondition.MAINLY_CLEAR -> R.string.wx_mainly_clear
        WeatherCondition.PARTLY_CLOUDY -> R.string.wx_partly_cloudy
        WeatherCondition.OVERCAST -> R.string.wx_overcast
        WeatherCondition.FOG -> R.string.wx_fog
        WeatherCondition.DRIZZLE -> R.string.wx_drizzle
        WeatherCondition.FREEZING_DRIZZLE -> R.string.wx_freezing_drizzle
        WeatherCondition.RAIN_LIGHT -> R.string.wx_rain_light
        WeatherCondition.RAIN -> R.string.wx_rain
        WeatherCondition.RAIN_HEAVY -> R.string.wx_rain_heavy
        WeatherCondition.FREEZING_RAIN -> R.string.wx_freezing_rain
        WeatherCondition.SNOW_LIGHT -> R.string.wx_snow_light
        WeatherCondition.SNOW -> R.string.wx_snow
        WeatherCondition.SNOW_HEAVY -> R.string.wx_snow_heavy
        WeatherCondition.SNOW_GRAINS -> R.string.wx_snow_grains
        WeatherCondition.SLEET -> R.string.wx_sleet
        WeatherCondition.RAIN_SHOWERS -> R.string.wx_rain_showers
        WeatherCondition.SNOW_SHOWERS -> R.string.wx_snow_showers
        WeatherCondition.THUNDERSTORM -> R.string.wx_thunderstorm
        WeatherCondition.THUNDERSTORM_HAIL -> R.string.wx_thunderstorm_hail
        WeatherCondition.HAZE -> R.string.wx_haze
        WeatherCondition.DUST -> R.string.wx_dust
        WeatherCondition.WINDY -> R.string.wx_windy
        WeatherCondition.UNKNOWN -> R.string.wx_unknown
    }

    fun errorMessage(context: Context, error: AppError): String = when (error) {
        is AppError.Network -> context.getString(R.string.error_network)
        is AppError.RateLimited -> context.getString(R.string.error_rate_limited)
        is AppError.Http -> context.getString(R.string.error_http, error.code)
        is AppError.Parse -> context.getString(R.string.error_parse)
        is AppError.LocationUnavailable -> context.getString(R.string.error_location)
        is AppError.LocationDisabled -> context.getString(R.string.error_location_disabled)
        is AppError.PermissionDenied -> context.getString(R.string.error_permission)
        is AppError.MissingCredentials -> context.getString(R.string.error_missing_credentials)
        else -> context.getString(R.string.error_unknown)
    }

    fun windDirection(context: Context, degrees: Int): String {
        val dirs = context.resources.getStringArray(R.array.wind_directions)
        val idx = (((degrees % 360) + 360) % 360 / 45.0).roundToInt() % 8
        return dirs[idx]
    }

    @StringRes
    fun aqiLabelRes(usAqi: Int): Int = when {
        usAqi <= 50 -> R.string.aqi_good
        usAqi <= 100 -> R.string.aqi_moderate
        usAqi <= 150 -> R.string.aqi_usg
        usAqi <= 200 -> R.string.aqi_unhealthy
        usAqi <= 300 -> R.string.aqi_very_unhealthy
        else -> R.string.aqi_hazardous
    }
}
