package io.github.xiangli0914.dreamweather.data.provider.caiyun

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.core.units.UnitConverter
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.HourlyWeather
import io.github.xiangli0914.dreamweather.domain.model.MinutelyPoint
import io.github.xiangli0914.dreamweather.domain.model.WeatherAlert
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class CyResponseDto(
    val status: String = "",
    val tzshift: Int = 28800,
    val result: CyResultDto? = null,
)

@Serializable
data class CyResultDto(
    val realtime: CyRealtimeDto? = null,
    val minutely: CyMinutelyDto? = null,
    val hourly: CyHourlyDto? = null,
    val daily: CyDailyDto? = null,
    val alert: CyAlertWrapperDto? = null,
)

@Serializable
data class CyRealtimeDto(
    val temperature: Double = 0.0,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    val humidity: Double? = null,
    val cloudrate: Double? = null,
    val skycon: String = "",
    val visibility: Double? = null,
    val pressure: Double? = null,
    val wind: CyWindDto? = null,
    @SerialName("air_quality") val airQuality: CyAirQualityDto? = null,
)

@Serializable
data class CyWindDto(val speed: Double? = null, val direction: Double? = null)

@Serializable
data class CyAirQualityDto(
    val pm25: Double? = null,
    val pm10: Double? = null,
    val o3: Double? = null,
    val no2: Double? = null,
    val aqi: CyAqiPairDto? = null,
)

@Serializable
data class CyAqiPairDto(val chn: Int? = null, val usa: Int? = null)

@Serializable
data class CyMinutelyDto(
    @SerialName("precipitation_2h") val precipitation2h: List<Double> = emptyList(),
)

@Serializable
data class CyHourlyDto(
    val temperature: List<CyTimeDouble> = emptyList(),
    val skycon: List<CyTimeString> = emptyList(),
    val precipitation: List<CyHourlyPrecip> = emptyList(),
)

@Serializable
data class CyTimeDouble(val datetime: String = "", val value: Double = 0.0)

@Serializable
data class CyTimeString(val datetime: String = "", val value: String = "")

@Serializable
data class CyHourlyPrecip(val datetime: String = "", val value: Double = 0.0, val probability: Int? = null)

@Serializable
data class CyDailyDto(
    val temperature: List<CyDailyTemp> = emptyList(),
    val skycon: List<CyTimeString> = emptyList(),
)

@Serializable
data class CyDailyTemp(val date: String = "", val max: Double = 0.0, val min: Double = 0.0)

@Serializable
data class CyAlertWrapperDto(val content: List<CyAlertItem> = emptyList())

@Serializable
data class CyAlertItem(val title: String = "", val description: String = "")

object CaiyunMapper {
    fun map(dto: CyResponseDto, fetchedAtEpochSec: Long): WeatherSnapshot {
        val res = dto.result ?: throw AppError.Parse(IllegalStateException("missing result"))
        val rt = res.realtime ?: throw AppError.Parse(IllegalStateException("missing realtime"))
        val (curCond, isDay) = mapSkycon(rt.skycon)

        val current = CurrentWeather(
            timeEpochSec = fetchedAtEpochSec,
            condition = curCond,
            isDay = isDay,
            temperatureC = rt.temperature,
            apparentC = rt.apparentTemperature,
            humidityPct = rt.humidity?.times(100.0)?.roundToInt(),
            windSpeedMs = rt.wind?.speed?.let(UnitConverter::kmhToMs),
            windDirDeg = rt.wind?.direction?.roundToInt(),
            pressureHpa = rt.pressure?.div(100.0), // Pa -> hPa
            cloudCoverPct = rt.cloudrate?.times(100.0)?.roundToInt(),
            visibilityKm = rt.visibility,
        )

        val minutely = res.minutely?.precipitation2h.orEmpty().mapIndexed { idx, mmh ->
            MinutelyPoint(timeEpochSec = fetchedAtEpochSec + idx * 60L, precipitationMmPerHour = mmh)
        }

        val hTemps = res.hourly?.temperature.orEmpty()
        val hSky = res.hourly?.skycon.orEmpty()
        val hPrec = res.hourly?.precipitation.orEmpty()
        val hourly = hTemps.take(24).mapIndexedNotNull { idx, item ->
            val t = runCatching { TimeFormat.parseIso(item.datetime) }.getOrNull() ?: return@mapIndexedNotNull null
            val (cond, hDay) = mapSkycon(hSky.getOrNull(idx)?.value.orEmpty())
            val pr = hPrec.getOrNull(idx)
            HourlyWeather(
                timeEpochSec = t,
                condition = cond,
                isDay = hDay,
                temperatureC = item.value,
                precipitationProbPct = pr?.probability,
                precipitationMm = pr?.value,
            )
        }

        val dTemps = res.daily?.temperature.orEmpty()
        val dSky = res.daily?.skycon.orEmpty()
        val daily = dTemps.mapIndexedNotNull { idx, item ->
            val t = runCatching { TimeFormat.parseIso(item.date) }.getOrNull() ?: return@mapIndexedNotNull null
            val (cond, _) = mapSkycon(dSky.getOrNull(idx)?.value.orEmpty())
            DailyWeather(
                dateEpochSec = t,
                condition = cond,
                tempMaxC = item.max,
                tempMinC = item.min,
            )
        }

        val aqi = rt.airQuality?.let { a ->
            AirQuality(
                aqi = a.aqi?.chn ?: a.aqi?.usa,
                standard = if (a.aqi?.chn != null) "CN" else "US",
                pm25 = a.pm25,
                pm10 = a.pm10,
                o3 = a.o3,
                no2 = a.no2,
            )
        }

        val alerts = res.alert?.content.orEmpty().map { a ->
            WeatherAlert(title = a.title, description = a.description)
        }

        return WeatherSnapshot(
            sourceId = CaiyunProvider.ID,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = dto.tzshift,
            current = current,
            minutely = minutely,
            hourly = hourly,
            daily = daily,
            airQuality = aqi,
            alerts = alerts,
        )
    }

    fun mapSkycon(skycon: String): Pair<WeatherCondition, Boolean> {
        val isDay = !skycon.endsWith("_NIGHT")
        val cond = when (skycon) {
            "CLEAR_DAY", "CLEAR_NIGHT" -> WeatherCondition.CLEAR
            "PARTLY_CLOUDY_DAY", "PARTLY_CLOUDY_NIGHT" -> WeatherCondition.PARTLY_CLOUDY
            "CLOUDY" -> WeatherCondition.OVERCAST
            "LIGHT_HAZE", "MODERATE_HAZE", "HEAVY_HAZE" -> WeatherCondition.HAZE
            "LIGHT_RAIN" -> WeatherCondition.RAIN_LIGHT
            "MODERATE_RAIN" -> WeatherCondition.RAIN
            "HEAVY_RAIN", "STORM_RAIN" -> WeatherCondition.RAIN_HEAVY
            "FOG" -> WeatherCondition.FOG
            "LIGHT_SNOW" -> WeatherCondition.SNOW_LIGHT
            "MODERATE_SNOW" -> WeatherCondition.SNOW
            "HEAVY_SNOW", "STORM_SNOW" -> WeatherCondition.SNOW_HEAVY
            "DUST", "SAND" -> WeatherCondition.DUST
            "WIND" -> WeatherCondition.WINDY
            else -> WeatherCondition.UNKNOWN
        }
        return cond to isDay
    }
}

/** 彩云天气 BYOK 适配器（v2.6 REST 接口，支持未来 2 小时分钟级降水与预警）。 */
class CaiyunProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "彩云天气 (Caiyun)"
    override val attribution: String = "彩云天气 Caiyun"
    override val attributionUrl: String = "https://www.caiyunapp.com/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = true,
        hasAirQuality = true,
        hasAlerts = true,
        maxForecastDays = 7,
        requiresApiKey = true,
        cacheTtlSec = 20 * 60L,
        minRefreshIntervalSec = 60L,
    )

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        val creds = credentials as? ProviderCredentials.ApiKey
            ?: throw AppError.MissingCredentials(id)
        val coord = String.format(Locale.US, "%.4f,%.4f", lon, lat)
        val url = "https://api.caiyunapp.com/v2.6/${creds.key}/$coord/weather?dailysteps=7&hourlysteps=24&alert=true"
        val text = client.executeText(Request.Builder().url(url).build())
        val dto = json.decodeFromString(CyResponseDto.serializer(), text)
        CaiyunMapper.map(dto, clock())
    }

    companion object {
        const val ID = "caiyun"
    }
}
