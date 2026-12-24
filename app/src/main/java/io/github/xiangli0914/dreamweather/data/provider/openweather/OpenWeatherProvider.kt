package io.github.xiangli0914.dreamweather.data.provider.openweather

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.data.network.executeText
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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class OwmWeatherItem(val id: Int = 0, val icon: String = "01d")

@Serializable
data class OwmMainDto(
    val temp: Double = 0.0,
    @SerialName("feels_like") val feelsLike: Double? = null,
    @SerialName("temp_min") val tempMin: Double? = null,
    @SerialName("temp_max") val tempMax: Double? = null,
    val pressure: Double? = null,
    val humidity: Int? = null,
)

@Serializable
data class OwmWindDto(val speed: Double? = null, val deg: Int? = null, val gust: Double? = null)

@Serializable
data class OwmCloudsDto(val all: Int? = null)

@Serializable
data class OwmCurrentResp(
    val dt: Long = 0,
    val timezone: Int = 0,
    val weather: List<OwmWeatherItem> = emptyList(),
    val main: OwmMainDto? = null,
    val wind: OwmWindDto? = null,
    val clouds: OwmCloudsDto? = null,
    val visibility: Double? = null,
)

@Serializable
data class OwmForecastEntry(
    val dt: Long = 0,
    val main: OwmMainDto? = null,
    val weather: List<OwmWeatherItem> = emptyList(),
    val wind: OwmWindDto? = null,
    val pop: Double? = null,
)

@Serializable
data class OwmForecastResp(val list: List<OwmForecastEntry> = emptyList())

object OpenWeatherMapper {
    fun map(
        currentDto: OwmCurrentResp,
        forecastDto: OwmForecastResp?,
        fetchedAtEpochSec: Long,
    ): WeatherSnapshot {
        val m = currentDto.main ?: throw AppError.Parse(IllegalStateException("missing main"))
        val wItem = currentDto.weather.firstOrNull()
        val isDay = wItem?.icon?.endsWith("d") ?: true
        val offset = currentDto.timezone

        val current = CurrentWeather(
            timeEpochSec = currentDto.dt.takeIf { it > 0 } ?: fetchedAtEpochSec,
            condition = mapCondition(wItem?.id ?: 0),
            isDay = isDay,
            temperatureC = m.temp,
            apparentC = m.feelsLike,
            humidityPct = m.humidity,
            windSpeedMs = currentDto.wind?.speed,
            windDirDeg = currentDto.wind?.deg,
            windGustMs = currentDto.wind?.gust,
            pressureHpa = m.pressure,
            cloudCoverPct = currentDto.clouds?.all,
            visibilityKm = currentDto.visibility?.div(1000.0),
        )

        val entries = forecastDto?.list.orEmpty()
        val hourly = entries.take(16).mapNotNull { e ->
            val em = e.main ?: return@mapNotNull null
            val ew = e.weather.firstOrNull()
            HourlyWeather(
                timeEpochSec = e.dt,
                condition = mapCondition(ew?.id ?: 0),
                isDay = ew?.icon?.endsWith("d") ?: true,
                temperatureC = em.temp,
                precipitationProbPct = e.pop?.times(100.0)?.roundToInt(),
                windSpeedMs = e.wind?.speed,
            )
        }

        val zoneOffset = ZoneOffset.ofTotalSeconds(offset)
        val daily = entries
            .groupBy { TimeFormat.localDate(it.dt, offset) }
            .entries
            .sortedBy { it.key }
            .take(5)
            .map { (date, list) ->
                val minT = list.mapNotNull { it.main?.tempMin ?: it.main?.temp }.minOrNull() ?: m.temp
                val maxT = list.mapNotNull { it.main?.tempMax ?: it.main?.temp }.maxOrNull() ?: m.temp
                val rep = list[list.size / 2]
                DailyWeather(
                    dateEpochSec = date.atStartOfDay().toEpochSecond(zoneOffset),
                    condition = mapCondition(rep.weather.firstOrNull()?.id ?: 0),
                    tempMaxC = maxT,
                    tempMinC = minT,
                    precipitationProbPct = list.mapNotNull { it.pop }.maxOrNull()?.times(100.0)?.roundToInt(),
                    windSpeedMaxMs = list.mapNotNull { it.wind?.speed }.maxOrNull(),
                )
            }

        return WeatherSnapshot(
            sourceId = OpenWeatherProvider.ID,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = offset,
            current = current,
            hourly = hourly,
            daily = daily,
        )
    }

    fun mapCondition(id: Int): WeatherCondition = when (id) {
        in 200..232 -> WeatherCondition.THUNDERSTORM
        in 300..321 -> WeatherCondition.DRIZZLE
        500 -> WeatherCondition.RAIN_LIGHT
        501 -> WeatherCondition.RAIN
        in 502..504 -> WeatherCondition.RAIN_HEAVY
        511 -> WeatherCondition.FREEZING_RAIN
        in 520..531 -> WeatherCondition.RAIN_SHOWERS
        600 -> WeatherCondition.SNOW_LIGHT
        601 -> WeatherCondition.SNOW
        602 -> WeatherCondition.SNOW_HEAVY
        in 611..616 -> WeatherCondition.SLEET
        in 620..622 -> WeatherCondition.SNOW_SHOWERS
        701, 741 -> WeatherCondition.FOG
        711, 721 -> WeatherCondition.HAZE
        731, 751, 761 -> WeatherCondition.DUST
        771, 781 -> WeatherCondition.WINDY
        800 -> WeatherCondition.CLEAR
        801 -> WeatherCondition.MAINLY_CLEAR
        802 -> WeatherCondition.PARTLY_CLOUDY
        803, 804 -> WeatherCondition.OVERCAST
        else -> WeatherCondition.UNKNOWN
    }
}

/** OpenWeatherMap BYOK 适配器（使用免费 Key 兼容的 Current + 5-day Forecast 接口）。 */
class OpenWeatherProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "OpenWeatherMap"
    override val attribution: String = "OpenWeatherMap"
    override val attributionUrl: String = "https://openweathermap.org/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = false,
        hasAlerts = false,
        maxForecastDays = 5,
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

        fun buildReq(endpoint: String): Request {
            val url = "https://api.openweathermap.org/data/2.5/$endpoint".toHttpUrl().newBuilder()
                .addQueryParameter("lat", String.format(Locale.US, "%.4f", lat))
                .addQueryParameter("lon", String.format(Locale.US, "%.4f", lon))
                .addQueryParameter("units", "metric")
                .addQueryParameter("appid", creds.key)
                .build()
            return Request.Builder().url(url).build()
        }

        coroutineScope {
            val curD = async {
                json.decodeFromString(OwmCurrentResp.serializer(), client.executeText(buildReq("weather")))
            }
            val fcD = async {
                runCatching {
                    json.decodeFromString(OwmForecastResp.serializer(), client.executeText(buildReq("forecast")))
                }.getOrNull()
            }
            OpenWeatherMapper.map(curD.await(), fcD.await(), clock())
        }
    }

    companion object {
        const val ID = "openweathermap"
    }
}
