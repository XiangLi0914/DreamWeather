package io.github.xiangli0914.dreamweather.data.provider.openmeteo

import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/**
 * Open-Meteo 免 Key 默认天气源（非商用开源）。
 * 同时并发请求天气预报与空气质量；若空气质量请求失败，不影响主天气展示。
 */
class OpenMeteoProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
    override val id: String = ID,
    override val displayName: String = "Open-Meteo",
    override val attribution: String = "Open-Meteo (CC BY 4.0)",
    override val attributionUrl: String = "https://open-meteo.com/",
    private val modelParam: String? = null,
) : WeatherProvider {
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = true,
        hasAlerts = false,
        maxForecastDays = 7,
        requiresApiKey = false,
        cacheTtlSec = 30 * 60L,           // 30 分钟内自动加载直接命中缓存
        minRefreshIntervalSec = 60L,      // 手动刷新 60 秒内防抖
    )

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        coroutineScope {
            val forecastDeferred = async {
                val text = client.executeText(Request.Builder().url(buildForecastUrl(lat, lon)).build())
                json.decodeFromString(OpenMeteoForecastDto.serializer(), text)
            }
            val aqiDeferred = async {
                runCatching {
                    val text = client.executeText(Request.Builder().url(buildAqiUrl(lat, lon)).build())
                    json.decodeFromString(OpenMeteoAqiDto.serializer(), text)
                }.getOrNull()
            }
            OpenMeteoMapper.map(
                forecast = forecastDeferred.await(),
                aqi = aqiDeferred.await(),
                fetchedAtEpochSec = clock(),
                sourceId = id,
            )
        }
    }

    private fun buildForecastUrl(lat: Double, lon: Double) =
        "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", formatCoord(lat))
            .addQueryParameter("longitude", formatCoord(lon))
            .apply {
                if (!modelParam.isNullOrBlank()) {
                    addQueryParameter("models", modelParam)
                }
            }
            .addQueryParameter(
                "current",
                "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
                    "weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m," +
                    "wind_gusts_10m,visibility,uv_index,dew_point_2m",
            )
            .addQueryParameter(
                "hourly",
                "temperature_2m,precipitation_probability,precipitation,weather_code,wind_speed_10m,is_day",
            )
            .addQueryParameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max," +
                    "precipitation_sum,precipitation_probability_max,wind_speed_10m_max",
            )
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("wind_speed_unit", "ms")
            .addQueryParameter("forecast_days", "7")
            .addQueryParameter("forecast_hours", "24")
            .build()

    private fun buildAqiUrl(lat: Double, lon: Double) =
        "https://air-quality-api.open-meteo.com/v1/air-quality".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", formatCoord(lat))
            .addQueryParameter("longitude", formatCoord(lon))
            .addQueryParameter("current", "us_aqi,european_aqi,pm2_5,pm10,ozone,nitrogen_dioxide")
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("timeformat", "unixtime")
            .build()

    private fun formatCoord(v: Double): String = String.format(Locale.US, "%.4f", v)

    companion object {
        const val ID = "open-meteo"
        const val ID_ECMWF = "ecmwf"
        const val ID_DWD_ICON = "dwd-icon"
        const val ID_NOAA_GFS = "noaa-gfs"
    }
}
