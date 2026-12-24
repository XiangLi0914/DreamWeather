package io.github.xiangli0914.dreamweather.data.provider.weatherapi

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.core.units.UnitConverter
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.AlertSeverity
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.HourlyWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherAlert
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Serializable
data class WaResponseDto(
    val location: WaLocationDto? = null,
    val current: WaCurrentDto? = null,
    val forecast: WaForecastDto? = null,
    val alerts: WaAlertsWrapperDto? = null,
)

@Serializable
data class WaLocationDto(@SerialName("tz_id") val tzId: String? = null)

@Serializable
data class WaConditionDto(val code: Int = 0)

@Serializable
data class WaAirDto(
    val pm2_5: Double? = null,
    val pm10: Double? = null,
    val o3: Double? = null,
    val no2: Double? = null,
    @SerialName("us-epa-index") val usEpaIndex: Int? = null,
)

@Serializable
data class WaCurrentDto(
    @SerialName("last_updated_epoch") val lastUpdatedEpoch: Long = 0,
    @SerialName("temp_c") val tempC: Double = 0.0,
    @SerialName("feelslike_c") val feelslikeC: Double? = null,
    @SerialName("is_day") val isDay: Int = 1,
    val condition: WaConditionDto? = null,
    @SerialName("wind_kph") val windKph: Double? = null,
    @SerialName("wind_degree") val windDegree: Int? = null,
    @SerialName("gust_kph") val gustKph: Double? = null,
    @SerialName("pressure_mb") val pressureMb: Double? = null,
    @SerialName("precip_mm") val precipMm: Double? = null,
    val humidity: Int? = null,
    val cloud: Int? = null,
    @SerialName("vis_km") val visKm: Double? = null,
    val uv: Double? = null,
    @SerialName("dewpoint_c") val dewpointC: Double? = null,
    @SerialName("air_quality") val airQuality: WaAirDto? = null,
)

@Serializable
data class WaForecastDto(val forecastday: List<WaForecastDayDto> = emptyList())

@Serializable
data class WaForecastDayDto(
    @SerialName("date_epoch") val dateEpoch: Long = 0,
    val day: WaDayDto? = null,
    val hour: List<WaHourDto> = emptyList(),
)

@Serializable
data class WaDayDto(
    @SerialName("maxtemp_c") val maxtempC: Double = 0.0,
    @SerialName("mintemp_c") val mintempC: Double = 0.0,
    @SerialName("maxwind_kph") val maxwindKph: Double? = null,
    @SerialName("totalprecip_mm") val totalprecipMm: Double? = null,
    @SerialName("daily_chance_of_rain") val chanceOfRain: Int? = null,
    val uv: Double? = null,
    val condition: WaConditionDto? = null,
)

@Serializable
data class WaHourDto(
    @SerialName("time_epoch") val timeEpoch: Long = 0,
    @SerialName("temp_c") val tempC: Double = 0.0,
    @SerialName("is_day") val isDay: Int = 1,
    val condition: WaConditionDto? = null,
    @SerialName("wind_kph") val windKph: Double? = null,
    @SerialName("precip_mm") val precipMm: Double? = null,
    @SerialName("chance_of_rain") val chanceOfRain: Int? = null,
)

@Serializable
data class WaAlertsWrapperDto(val alert: List<WaAlertDto> = emptyList())

@Serializable
data class WaAlertDto(
    val headline: String = "",
    val event: String = "",
    val severity: String? = null,
    val desc: String = "",
)

object WeatherApiMapper {
    fun map(dto: WaResponseDto, fetchedAtEpochSec: Long): WeatherSnapshot {
        val c = dto.current ?: throw AppError.Parse(IllegalStateException("missing current"))
        val offset = dto.location?.tzId?.let { tz ->
            runCatching { ZoneId.of(tz).rules.getOffset(Instant.ofEpochSecond(fetchedAtEpochSec)).totalSeconds }.getOrNull()
        } ?: 0

        val current = CurrentWeather(
            timeEpochSec = c.lastUpdatedEpoch.takeIf { it > 0 } ?: fetchedAtEpochSec,
            condition = mapCode(c.condition?.code ?: 0),
            isDay = c.isDay == 1,
            temperatureC = c.tempC,
            apparentC = c.feelslikeC,
            humidityPct = c.humidity,
            windSpeedMs = c.windKph?.let(UnitConverter::kmhToMs),
            windDirDeg = c.windDegree,
            windGustMs = c.gustKph?.let(UnitConverter::kmhToMs),
            pressureHpa = c.pressureMb,
            precipitationMm = c.precipMm,
            cloudCoverPct = c.cloud,
            visibilityKm = c.visKm,
            uvIndex = c.uv,
            dewPointC = c.dewpointC,
        )

        val days = dto.forecast?.forecastday.orEmpty()
        val hourly = days.flatMap { it.hour }
            .filter { it.timeEpoch >= fetchedAtEpochSec - 3600 }
            .take(24)
            .map { h ->
                HourlyWeather(
                    timeEpochSec = h.timeEpoch,
                    condition = mapCode(h.condition?.code ?: 0),
                    isDay = h.isDay == 1,
                    temperatureC = h.tempC,
                    precipitationProbPct = h.chanceOfRain,
                    precipitationMm = h.precipMm,
                    windSpeedMs = h.windKph?.let(UnitConverter::kmhToMs),
                )
            }

        val daily = days.mapNotNull { fd ->
            val d = fd.day ?: return@mapNotNull null
            DailyWeather(
                dateEpochSec = fd.dateEpoch,
                condition = mapCode(d.condition?.code ?: 0),
                tempMaxC = d.maxtempC,
                tempMinC = d.mintempC,
                precipitationProbPct = d.chanceOfRain,
                precipitationSumMm = d.totalprecipMm,
                uvIndexMax = d.uv,
                windSpeedMaxMs = d.maxwindKph?.let(UnitConverter::kmhToMs),
            )
        }

        val aqi = c.airQuality?.let { a ->
            val approxAqi = when (a.usEpaIndex) {
                1 -> 25; 2 -> 75; 3 -> 125; 4 -> 175; 5 -> 250; 6 -> 350; else -> null
            }
            if (approxAqi == null && a.pm2_5 == null) null
            else AirQuality(aqi = approxAqi, standard = "US", pm25 = a.pm2_5, pm10 = a.pm10, o3 = a.o3, no2 = a.no2)
        }

        val alerts = dto.alerts?.alert.orEmpty().map { a ->
            WeatherAlert(
                title = a.event.ifBlank { a.headline },
                severity = when (a.severity?.lowercase()) {
                    "minor" -> AlertSeverity.MINOR
                    "moderate" -> AlertSeverity.MODERATE
                    "severe" -> AlertSeverity.SEVERE
                    "extreme" -> AlertSeverity.EXTREME
                    else -> AlertSeverity.UNKNOWN
                },
                description = a.desc,
            )
        }

        return WeatherSnapshot(
            sourceId = WeatherApiProvider.ID,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = offset,
            current = current,
            hourly = hourly,
            daily = daily,
            airQuality = aqi,
            alerts = alerts,
        )
    }

    private fun mapCode(code: Int): WeatherCondition = when (code) {
        1000 -> WeatherCondition.CLEAR
        1003 -> WeatherCondition.PARTLY_CLOUDY
        1006, 1009 -> WeatherCondition.OVERCAST
        1030, 1135, 1147 -> WeatherCondition.FOG
        1063, 1180, 1183, 1240 -> WeatherCondition.RAIN_LIGHT
        1150, 1153 -> WeatherCondition.DRIZZLE
        1168, 1171 -> WeatherCondition.FREEZING_DRIZZLE
        1186, 1189, 1243 -> WeatherCondition.RAIN
        1192, 1195, 1246 -> WeatherCondition.RAIN_HEAVY
        1198, 1201 -> WeatherCondition.FREEZING_RAIN
        1066, 1210, 1213, 1255 -> WeatherCondition.SNOW_LIGHT
        1216, 1219 -> WeatherCondition.SNOW
        1222, 1225, 1258 -> WeatherCondition.SNOW_HEAVY
        1069, 1204, 1207, 1249, 1252 -> WeatherCondition.SLEET
        1087, 1273, 1276 -> WeatherCondition.THUNDERSTORM
        1279, 1282 -> WeatherCondition.THUNDERSTORM_HAIL
        else -> WeatherCondition.UNKNOWN
    }
}

class WeatherApiProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "WeatherAPI.com"
    override val attribution: String = "Powered by WeatherAPI.com"
    override val attributionUrl: String = "https://www.weatherapi.com/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = true,
        hasAlerts = true,
        maxForecastDays = 3,
        requiresApiKey = true,
        cacheTtlSec = 30 * 60L,
        minRefreshIntervalSec = 60L,
    )

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        val creds = credentials as? ProviderCredentials.ApiKey
            ?: throw AppError.MissingCredentials(id)
        val url = "https://api.weatherapi.com/v1/forecast.json".toHttpUrl().newBuilder()
            .addQueryParameter("key", creds.key)
            .addQueryParameter("q", String.format(Locale.US, "%.4f,%.4f", lat, lon))
            .addQueryParameter("days", "3")
            .addQueryParameter("aqi", "yes")
            .addQueryParameter("alerts", "yes")
            .build()
        val text = client.executeText(Request.Builder().url(url).build())
        val dto = json.decodeFromString(WaResponseDto.serializer(), text)
        WeatherApiMapper.map(dto, clock())
    }

    companion object {
        const val ID = "weatherapi"
    }
}
