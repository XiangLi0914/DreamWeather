package io.github.xiangli0914.dreamweather.data.provider.cma

import android.util.LruCache
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.data.geo.CnPlaceIndex
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoProvider
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.AlertSeverity
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherAlert
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@Serializable
private data class CmaAutocompleteDto(
    val code: Int = -1,
    val data: List<String> = emptyList(),
)

@Serializable
private data class CmaViewResponseDto(
    val code: Int = -1,
    val data: CmaViewDataDto? = null,
)

@Serializable
private data class CmaViewDataDto(
    val location: CmaLocationDto? = null,
    val now: CmaNowDto? = null,
    val daily: List<CmaDailyDto> = emptyList(),
    val alarm: List<CmaAlarmDto> = emptyList(),
)

@Serializable
private data class CmaLocationDto(
    val id: String = "",
    val name: String = "",
    val longitude: Double? = null,
    val latitude: Double? = null,
)

@Serializable
private data class CmaNowDto(
    val precipitation: Double? = null,
    val temperature: Double? = null,
    val pressure: Double? = null,
    val humidity: Double? = null,
    val windDirectionDegree: Double? = null,
    val windSpeed: Double? = null,
    val feelst: Double? = null,
)

@Serializable
private data class CmaDailyDto(
    val date: String = "",
    val high: Double? = null,
    val low: Double? = null,
    val dayText: String = "",
    val dayCode: Int = 9999,
)

@Serializable
private data class CmaAlarmDto(
    val title: String = "",
    val signaltype: String = "",
    val signallevel: String = "",
    val issuecontent: String = "",
)

/**
 * 中国气象局（CMA）国内直连免 Key 官方天气源（融合中国环境监测总站国标 HJ 633-2012 空气质量算法）：
 * - 实况观测、7 天权威预报与官方灾害预警直连中国气象局 weather.cma.cn（国内毫秒级秒开、免注册）；
 * - 并行融合逐小时气温/降雨概率/风速与实时污染物浓度，按国标 HJ 633-2012 换算 CN AQI；
 * - 若查询海外坐标或站点未命中，自动无缝降级为 Open-Meteo，确保全球可用。
 */
class CmaProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val openMeteoFallback: OpenMeteoProvider,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "中国气象局 (CMA)"
    override val attribution: String = "中国气象局 (CMA) · 国标 CN AQI"
    override val attributionUrl: String = "https://weather.cma.cn/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = true,
        hasAlerts = true,
        maxForecastDays = 7,
        requiresApiKey = false,
        cacheTtlSec = 25 * 60L,
        minRefreshIntervalSec = 60L,
    )

    private val stationCache = object : LruCache<String, String>(64) {}

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        coroutineScope {
            val cmaDeferred = async {
                withTimeoutOrNull(4_500L) { fetchCmaData(lat, lon) }
            }
            val baseDeferred = async {
                openMeteoFallback.fetchWeather(lat, lon, credentials).getOrNull()
            }

            val cma = cmaDeferred.await()
            val base = baseDeferred.await()

            if (cma == null && base == null) {
                throw IllegalStateException("CMA and fallback both failed")
            }
            if (cma == null) {
                return@coroutineScope convertToCnAqi(base!!, sourceId = id)
            }

            mergeCmaWithBase(cma = cma, base = base, fetchedAt = clock())
        }
    }

    private suspend fun fetchCmaData(lat: Double, lon: Double): CmaViewDataDto? {
        val nearest = CnPlaceIndex.findNearest(lat, lon) ?: return null
        val stationId = resolveStationId(nearest.name, nearest.adm2, nearest.adm1) ?: return null
        val url = "https://weather.cma.cn/api/weather/view".toHttpUrl().newBuilder()
            .addQueryParameter("stationid", stationId)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "https://weather.cma.cn/")
            .header("User-Agent", CMA_UA)
            .build()
        val raw = runCatching { client.executeText(req) }.getOrNull() ?: return null
        val dto = runCatching { json.decodeFromString(CmaViewResponseDto.serializer(), raw) }.getOrNull()
        val data = dto?.data?.takeIf { dto.code == 0 } ?: return null
        // 铁壁地理距离校验：若返回的气象站距离目标坐标超过 ~120km，绝不张冠李戴
        val stLat = data.location?.latitude
        val stLon = data.location?.longitude
        if (stLat != null && stLon != null && !isStationNearby(lat, lon, stLat, stLon)) {
            return null
        }
        return data
    }

    private suspend fun resolveStationId(countyName: String, cityName: String, provName: String): String? {
        val candidates = listOf(
            countyName,
            cityName.removeSuffix("市"),
            provName.removeSuffix("市"),
        )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        for (q in candidates) {
            DIRECT_CITY_STATION[q]?.let { return it }
            stationCache.get(q)?.let { return it }
            val url = "https://weather.cma.cn/api/autocomplete".toHttpUrl().newBuilder()
                .addQueryParameter("q", q)
                .addQueryParameter("limit", "10")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Referer", "https://weather.cma.cn/")
                .header("User-Agent", CMA_UA)
                .build()
            val raw = runCatching { client.executeText(req) }.getOrNull() ?: continue
            val dto = runCatching { json.decodeFromString(CmaAutocompleteDto.serializer(), raw) }.getOrNull()
                ?: continue
            // 必须严格精确匹配站点名（绝不盲目取第 1 条导致「上海→上党」「武陵→灵武」）
            val matched = dto.data.mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size >= 4 && parts[3].contains("中国")) parts[0] to parts[1] else null
            }.firstOrNull { (_, name) ->
                name == q || name.removeSuffix("市") == q.removeSuffix("市")
            }

            if (matched != null) {
                stationCache.put(q, matched.first)
                return matched.first
            }
        }
        return null
    }

    private fun mergeCmaWithBase(
        cma: CmaViewDataDto,
        base: WeatherSnapshot?,
        fetchedAt: Long,
    ): WeatherSnapshot {
        val now = cma.now
        val baseCur = base?.current
        val todayCode = cma.daily.firstOrNull()?.dayCode ?: 9999
        val cmaCondition = mapCmaCode(todayCode, baseCur?.condition ?: WeatherCondition.PARTLY_CLOUDY)

        val current = CurrentWeather(
            timeEpochSec = fetchedAt,
            condition = baseCur?.condition ?: cmaCondition,
            isDay = baseCur?.isDay ?: true,
            temperatureC = now?.temperature?.takeIf { it > -90 && it < 70 } ?: baseCur?.temperatureC ?: 0.0,
            apparentC = now?.feelst?.takeIf { it > -90 && it < 70 } ?: baseCur?.apparentC,
            humidityPct = now?.humidity?.takeIf { it in 0.0..100.0 }?.roundToInt() ?: baseCur?.humidityPct,
            windSpeedMs = now?.windSpeed?.takeIf { it in 0.0..100.0 } ?: baseCur?.windSpeedMs,
            windDirDeg = now?.windDirectionDegree?.takeIf { it in 0.0..360.0 }?.roundToInt() ?: baseCur?.windDirDeg,
            windGustMs = baseCur?.windGustMs,
            pressureHpa = now?.pressure?.takeIf { it in 800.0..1100.0 } ?: baseCur?.pressureHpa,
            precipitationMm = now?.precipitation?.takeIf { it >= 0.0 && it < 500.0 } ?: baseCur?.precipitationMm,
            cloudCoverPct = baseCur?.cloudCoverPct,
            visibilityKm = baseCur?.visibilityKm,
            uvIndex = baseCur?.uvIndex,
            dewPointC = baseCur?.dewPointC,
        )

        val firstCmaEpoch = cma.daily.firstOrNull()?.let { parseCmaDateEpoch(it.date) }
        val cmaDailyFresh = firstCmaEpoch != null && kotlin.math.abs(firstCmaEpoch - fetchedAt) <= 2 * 86_400L

        val daily = if (cma.daily.isNotEmpty() && cmaDailyFresh) {
            cma.daily.mapIndexedNotNull { idx, d ->
                val hi = d.high?.takeIf { it > -90 && it < 70 } ?: return@mapIndexedNotNull null
                val lo = d.low?.takeIf { it > -90 && it < 70 } ?: return@mapIndexedNotNull null
                val dateEpoch = parseCmaDateEpoch(d.date) ?: base?.daily?.getOrNull(idx)?.dateEpochSec
                    ?: (fetchedAt + idx * 86_400L)
                val baseDay = base?.daily?.getOrNull(idx)
                DailyWeather(
                    dateEpochSec = dateEpoch,
                    condition = mapCmaCode(d.dayCode, baseDay?.condition ?: WeatherCondition.PARTLY_CLOUDY),
                    tempMaxC = hi,
                    tempMinC = lo,
                    precipitationProbPct = baseDay?.precipitationProbPct,
                    precipitationSumMm = baseDay?.precipitationSumMm,
                    sunriseEpochSec = baseDay?.sunriseEpochSec,
                    sunsetEpochSec = baseDay?.sunsetEpochSec,
                    uvIndexMax = baseDay?.uvIndexMax,
                    windSpeedMaxMs = baseDay?.windSpeedMaxMs,
                )
            }
        } else {
            base?.daily.orEmpty()
        }

        val alerts = cma.alarm.mapNotNull { a ->
            val title = a.title.trim().ifBlank { "${a.signaltype}${a.signallevel}预警".trim() }
            if (title.isBlank()) null
            else WeatherAlert(
                title = title,
                description = a.issuecontent.trim(),
                severity = when {
                    a.signallevel.contains("红") -> AlertSeverity.EXTREME
                    a.signallevel.contains("橙") -> AlertSeverity.SEVERE
                    a.signallevel.contains("黄") -> AlertSeverity.MODERATE
                    a.signallevel.contains("蓝") -> AlertSeverity.MINOR
                    else -> AlertSeverity.UNKNOWN
                },
            )
        }

        val cnAqi = base?.airQuality?.let { aq ->
            val cnVal = CnAqiCalculator.computeCnAqi(aq.pm25, aq.pm10, aq.o3, aq.no2)
            if (cnVal != null) aq.copy(aqi = cnVal, standard = "CN") else aq
        }

        return WeatherSnapshot(
            sourceId = id,
            fetchedAtEpochSec = fetchedAt,
            utcOffsetSec = base?.utcOffsetSec ?: 8 * 3600,
            current = current,
            hourly = base?.hourly.orEmpty(),
            daily = daily,
            airQuality = cnAqi,
            alerts = alerts,
        )
    }

    private fun convertToCnAqi(snapshot: WeatherSnapshot, sourceId: String): WeatherSnapshot {
        val cnAqi = snapshot.airQuality?.let { aq ->
            val cnVal = CnAqiCalculator.computeCnAqi(aq.pm25, aq.pm10, aq.o3, aq.no2)
            if (cnVal != null) aq.copy(aqi = cnVal, standard = "CN") else aq
        }
        return snapshot.copy(sourceId = sourceId, airQuality = cnAqi)
    }

    private fun parseCmaDateEpoch(dateStr: String): Long? = runCatching {
        val parts = dateStr.trim().split('/', '-')
        if (parts.size < 3) return@runCatching null
        val ld = LocalDate.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        ld.atStartOfDay().toEpochSecond(ZoneOffset.ofHours(8))
    }.getOrNull()

    private fun mapCmaCode(code: Int, fallback: WeatherCondition): WeatherCondition = when (code) {
        0 -> WeatherCondition.CLEAR
        1 -> WeatherCondition.PARTLY_CLOUDY
        2 -> WeatherCondition.OVERCAST
        3 -> WeatherCondition.RAIN_SHOWERS
        4 -> WeatherCondition.THUNDERSTORM
        5 -> WeatherCondition.THUNDERSTORM_HAIL
        6 -> WeatherCondition.SLEET
        7 -> WeatherCondition.RAIN_LIGHT
        8 -> WeatherCondition.RAIN
        9, 10, 11, 12 -> WeatherCondition.RAIN_HEAVY
        13 -> WeatherCondition.SNOW_SHOWERS
        14 -> WeatherCondition.SNOW_LIGHT
        15 -> WeatherCondition.SNOW
        16, 17 -> WeatherCondition.SNOW_HEAVY
        18 -> WeatherCondition.FOG
        19 -> WeatherCondition.FREEZING_RAIN
        20, 29, 30, 31 -> WeatherCondition.DUST
        53 -> WeatherCondition.HAZE
        else -> fallback
    }

    companion object {
        const val ID = "cma-cn"
        private const val CMA_UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"

        /** 直辖市与特别行政区在 CMA 站网中的标准主站号（避免 autocomplete 不含直辖市名）。 */
        internal val DIRECT_CITY_STATION = mapOf(
            "上海" to "58367", // 徐家汇国家基准气候站
            "北京" to "54511", // 北京南郊观象台
            "天津" to "54527", // 天津市区
            "重庆" to "57516", // 重庆沙坪坝
            "香港" to "45007",
            "澳门" to "45011",
            "台北" to "58968",
        )

        /** 校验返回气象站与目标位置的坐标距离（约 <= 120km），防止跨省误匹配。 */
        internal fun isStationNearby(lat: Double, lon: Double, stLat: Double, stLon: Double): Boolean =
            kotlin.math.abs(lat - stLat) <= 1.0 && kotlin.math.abs(lon - stLon) <= 1.2
    }
}
