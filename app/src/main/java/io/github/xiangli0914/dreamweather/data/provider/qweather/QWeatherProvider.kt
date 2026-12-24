package io.github.xiangli0914.dreamweather.data.provider.qweather

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.core.units.UnitConverter
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.HourlyWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale

@Serializable
data class QwNowResp(val code: String = "", val now: QwNowDto? = null)

@Serializable
data class QwNowDto(
    val obsTime: String = "",
    val temp: String = "0",
    val feelsLike: String? = null,
    val icon: String = "999",
    val wind360: String? = null,
    val windSpeed: String? = null,
    val humidity: String? = null,
    val precip: String? = null,
    val pressure: String? = null,
    val vis: String? = null,
    val cloud: String? = null,
    val dew: String? = null,
)

@Serializable
data class QwHourlyResp(val code: String = "", val hourly: List<QwHourlyDto> = emptyList())

@Serializable
data class QwHourlyDto(
    val fxTime: String = "",
    val temp: String = "0",
    val icon: String = "999",
    val windSpeed: String? = null,
    val pop: String? = null,
    val precip: String? = null,
)

@Serializable
data class QwDailyResp(val code: String = "", val daily: List<QwDailyDto> = emptyList())

@Serializable
data class QwDailyDto(
    val fxDate: String = "",
    val tempMax: String = "0",
    val tempMin: String = "0",
    val iconDay: String = "999",
    val windSpeedDay: String? = null,
    val precip: String? = null,
    val uvIndex: String? = null,
)

@Serializable
data class QwAirResp(val code: String = "", val now: QwAirNowDto? = null)

@Serializable
data class QwAirNowDto(
    val aqi: String? = null,
    val pm2p5: String? = null,
    val pm10: String? = null,
    val no2: String? = null,
    val o3: String? = null,
)

object QWeatherMapper {
    fun map(
        nowResp: QwNowResp,
        hourlyResp: QwHourlyResp?,
        dailyResp: QwDailyResp?,
        airResp: QwAirResp?,
        fetchedAtEpochSec: Long,
    ): WeatherSnapshot {
        if (nowResp.code != "200" || nowResp.now == null) {
            throw AppError.Http(nowResp.code.toIntOrNull() ?: 400)
        }
        val n = nowResp.now
        val parsedObs = runCatching { OffsetDateTime.parse(n.obsTime) }.getOrNull()
        val utcOffsetSec = parsedObs?.offset?.totalSeconds ?: 8 * 3600
        val obsEpoch = parsedObs?.toEpochSecond() ?: fetchedAtEpochSec
        val (curCond, isDay) = mapIcon(n.icon)

        val current = CurrentWeather(
            timeEpochSec = obsEpoch,
            condition = curCond,
            isDay = isDay,
            temperatureC = n.temp.toDoubleOrNull() ?: 0.0,
            apparentC = n.feelsLike?.toDoubleOrNull(),
            humidityPct = n.humidity?.toIntOrNull(),
            windSpeedMs = n.windSpeed?.toDoubleOrNull()?.let(UnitConverter::kmhToMs),
            windDirDeg = n.wind360?.toIntOrNull(),
            pressureHpa = n.pressure?.toDoubleOrNull(),
            precipitationMm = n.precip?.toDoubleOrNull(),
            cloudCoverPct = n.cloud?.toIntOrNull(),
            visibilityKm = n.vis?.toDoubleOrNull(),
            dewPointC = n.dew?.toDoubleOrNull(),
        )

        val hourly = hourlyResp?.hourly.orEmpty().take(24).mapNotNull { h ->
            val t = runCatching { TimeFormat.parseIso(h.fxTime) }.getOrNull() ?: return@mapNotNull null
            val (cond, hDay) = mapIcon(h.icon)
            HourlyWeather(
                timeEpochSec = t,
                condition = cond,
                isDay = hDay,
                temperatureC = h.temp.toDoubleOrNull() ?: return@mapNotNull null,
                precipitationProbPct = h.pop?.toIntOrNull(),
                precipitationMm = h.precip?.toDoubleOrNull(),
                windSpeedMs = h.windSpeed?.toDoubleOrNull()?.let(UnitConverter::kmhToMs),
            )
        }

        val zoneOffset = ZoneOffset.ofTotalSeconds(utcOffsetSec)
        val daily = dailyResp?.daily.orEmpty().mapNotNull { d ->
            val date = runCatching { LocalDate.parse(d.fxDate) }.getOrNull() ?: return@mapNotNull null
            val (cond, _) = mapIcon(d.iconDay)
            DailyWeather(
                dateEpochSec = date.atStartOfDay().toEpochSecond(zoneOffset),
                condition = cond,
                tempMaxC = d.tempMax.toDoubleOrNull() ?: return@mapNotNull null,
                tempMinC = d.tempMin.toDoubleOrNull() ?: return@mapNotNull null,
                precipitationSumMm = d.precip?.toDoubleOrNull(),
                uvIndexMax = d.uvIndex?.toDoubleOrNull(),
                windSpeedMaxMs = d.windSpeedDay?.toDoubleOrNull()?.let(UnitConverter::kmhToMs),
            )
        }

        val aqi = airResp?.takeIf { it.code == "200" }?.now?.let { a ->
            AirQuality(
                aqi = a.aqi?.toIntOrNull(),
                standard = "CN",
                pm25 = a.pm2p5?.toDoubleOrNull(),
                pm10 = a.pm10?.toDoubleOrNull(),
                o3 = a.o3?.toDoubleOrNull(),
                no2 = a.no2?.toDoubleOrNull(),
            )
        }

        return WeatherSnapshot(
            sourceId = QWeatherProvider.ID,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = utcOffsetSec,
            current = current,
            hourly = hourly,
            daily = daily,
            airQuality = aqi,
        )
    }

    fun mapIcon(code: String): Pair<WeatherCondition, Boolean> {
        val id = code.toIntOrNull() ?: return WeatherCondition.UNKNOWN to true
        val isDay = id !in setOf(150, 151, 152, 153, 350, 351, 456, 457)
        val cond = when (id) {
            100, 150 -> WeatherCondition.CLEAR
            101, 102, 103, 151, 152, 153 -> WeatherCondition.PARTLY_CLOUDY
            104 -> WeatherCondition.OVERCAST
            300, 301, 350, 351 -> WeatherCondition.RAIN_SHOWERS
            302, 303 -> WeatherCondition.THUNDERSTORM
            304 -> WeatherCondition.THUNDERSTORM_HAIL
            305, 309, 314 -> WeatherCondition.RAIN_LIGHT
            306, 315, 399 -> WeatherCondition.RAIN
            307, 308, 310, 311, 312, 316, 317, 318 -> WeatherCondition.RAIN_HEAVY
            313 -> WeatherCondition.FREEZING_RAIN
            400, 408 -> WeatherCondition.SNOW_LIGHT
            401, 409, 499 -> WeatherCondition.SNOW
            402, 403, 410 -> WeatherCondition.SNOW_HEAVY
            404, 405, 406, 456 -> WeatherCondition.SLEET
            407, 457 -> WeatherCondition.SNOW_SHOWERS
            500, 501, 509, 510, 514, 515 -> WeatherCondition.FOG
            502, 511, 512, 513 -> WeatherCondition.HAZE
            503, 504, 507, 508 -> WeatherCondition.DUST
            else -> WeatherCondition.UNKNOWN
        }
        return cond to isDay
    }
}

/**
 * 和风天气（QWeather）REST API 直连适配器：
 * 使用控制台分配的独立 API Host + X-QW-Api-Key Header（不使用已弃用旧公共域名或 SDK 4.x）。
 */
class QWeatherProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "和风天气 (QWeather)"
    override val attribution: String = "和风天气 QWeather"
    override val attributionUrl: String = "https://www.qweather.com/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = true,
        hasAlerts = false,
        maxForecastDays = 7,
        requiresApiKey = true,
        cacheTtlSec = 30 * 60L,
        minRefreshIntervalSec = 60L,
    )

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        val creds = credentials as? ProviderCredentials.HostAndKey
            ?: throw AppError.MissingCredentials(id)
        val locParam = String.format(Locale.US, "%.2f,%.2f", lon, lat)

        fun buildReq(path: String): Request {
            val url = "https://${creds.host}$path".toHttpUrl().newBuilder()
                .addQueryParameter("location", locParam)
                .build()
            return Request.Builder()
                .url(url)
                .header("X-QW-Api-Key", creds.key)
                .build()
        }

        coroutineScope {
            val nowD = async {
                json.decodeFromString(QwNowResp.serializer(), client.executeText(buildReq("/v7/weather/now")))
            }
            val hourlyD = async {
                runCatching {
                    json.decodeFromString(QwHourlyResp.serializer(), client.executeText(buildReq("/v7/weather/24h")))
                }.getOrNull()
            }
            val dailyD = async {
                runCatching {
                    json.decodeFromString(QwDailyResp.serializer(), client.executeText(buildReq("/v7/weather/7d")))
                }.getOrNull()
            }
            val airD = async {
                runCatching {
                    json.decodeFromString(QwAirResp.serializer(), client.executeText(buildReq("/v7/air/now")))
                }.getOrNull()
            }

            QWeatherMapper.map(
                nowResp = nowD.await(),
                hourlyResp = hourlyD.await(),
                dailyResp = dailyD.await(),
                airResp = airD.await(),
                fetchedAtEpochSec = clock(),
            )
        }
    }

    companion object {
        const val ID = "qweather"
    }
}
