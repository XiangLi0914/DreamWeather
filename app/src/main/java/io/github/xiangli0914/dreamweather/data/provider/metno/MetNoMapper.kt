package io.github.xiangli0914.dreamweather.data.provider.metno

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.HourlyWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import java.time.ZoneOffset
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

object MetNoMapper {

    fun map(
        dto: MetNoResponseDto,
        lat: Double,
        lon: Double,
        fetchedAtEpochSec: Long,
        sourceId: String = MetNoProvider.ID,
        utcOffsetSec: Int = estimateUtcOffsetSec(lon, fetchedAtEpochSec),
    ): WeatherSnapshot {
        val series = dto.properties?.timeseries.orEmpty()
        if (series.isEmpty()) throw AppError.Parse(IllegalStateException("empty timeseries"))

        val parsed = series.mapNotNull { item ->
            val epoch = runCatching { TimeFormat.parseIso(item.time) }.getOrNull() ?: return@mapNotNull null
            val instant = item.data?.instant?.details ?: return@mapNotNull null
            val temp = instant.airTemperature ?: return@mapNotNull null
            ParsedPoint(
                epochSec = epoch,
                tempC = temp,
                humidityPct = instant.relativeHumidity?.roundToInt(),
                pressureHpa = instant.airPressureAtSeaLevel,
                cloudCoverPct = instant.cloudAreaFraction?.roundToInt(),
                windSpeedMs = instant.windSpeed,
                windDirDeg = instant.windFromDirection?.roundToInt(),
                symbolCode = item.data.next1Hours?.summary?.symbolCode
                    ?: item.data.next6Hours?.summary?.symbolCode
                    ?: item.data.next12Hours?.summary?.symbolCode,
                precip1hMm = item.data.next1Hours?.details?.precipitationAmount,
                precip6hMm = item.data.next6Hours?.details?.precipitationAmount,
                hasNext1h = item.data.next1Hours != null,
            )
        }
        if (parsed.isEmpty()) throw AppError.Parse(IllegalStateException("no valid timeseries points"))

        // 选取最接近当前时间的条目作为实况
        val first = parsed.minByOrNull { abs(it.epochSec - fetchedAtEpochSec) } ?: parsed.first()
        val (curCond, curIsDay) = mapSymbol(first.symbolCode)

        val current = CurrentWeather(
            timeEpochSec = first.epochSec,
            condition = curCond,
            isDay = curIsDay,
            temperatureC = first.tempC,
            humidityPct = first.humidityPct,
            windSpeedMs = first.windSpeedMs,
            windDirDeg = first.windDirDeg,
            pressureHpa = first.pressureHpa,
            precipitationMm = first.precip1hMm,
            cloudCoverPct = first.cloudCoverPct,
        )

        // 未来 24 小时逐小时预报（从当前时间点往后取 24 个有 1 小时预报的点）
        val hourly = parsed
            .filter { it.epochSec >= first.epochSec && it.hasNext1h }
            .take(24)
            .map { p ->
                val (cond, isDay) = mapSymbol(p.symbolCode)
                HourlyWeather(
                    timeEpochSec = p.epochSec,
                    condition = cond,
                    isDay = isDay,
                    temperatureC = p.tempC,
                    precipitationMm = p.precip1hMm,
                    windSpeedMs = p.windSpeedMs,
                )
            }

        // 按当地日期聚合为多日预报
        val zoneOffset = ZoneOffset.ofTotalSeconds(utcOffsetSec)
        val daily = parsed
            .groupBy { TimeFormat.localDate(it.epochSec, utcOffsetSec) }
            .entries
            .sortedBy { it.key }
            .take(9)
            .map { (date, points) ->
                val minT = points.minOf { it.tempC }
                val maxT = points.maxOf { it.tempC }
                val maxWind = points.mapNotNull { it.windSpeedMs }.maxOrNull()
                // 优先取正午（12:00）附近的符号作为当日代表天气，否则取中间点
                val noonEpoch = date.atTime(12, 0).toEpochSecond(zoneOffset)
                val rep = points.minByOrNull { abs(it.epochSec - noonEpoch) } ?: points[points.size / 2]
                val (repCond, _) = mapSymbol(rep.symbolCode)
                val precipSum = points.mapNotNull { it.precip1hMm }.takeIf { it.isNotEmpty() }?.sum()
                    ?: points.mapNotNull { it.precip6hMm }.takeIf { it.isNotEmpty() }?.sum()

                DailyWeather(
                    dateEpochSec = date.atStartOfDay().toEpochSecond(zoneOffset),
                    condition = repCond,
                    tempMaxC = maxT,
                    tempMinC = minT,
                    precipitationSumMm = precipSum,
                    windSpeedMaxMs = maxWind,
                )
            }

        return WeatherSnapshot(
            sourceId = sourceId,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = utcOffsetSec,
            current = current,
            hourly = hourly,
            daily = daily,
        )
    }

    /** 将 MET Norway symbol_code 归一化为内部 [WeatherCondition] 及昼夜标记。 */
    fun mapSymbol(symbolCode: String?): Pair<WeatherCondition, Boolean> {
        if (symbolCode.isNullOrBlank()) return WeatherCondition.UNKNOWN to true
        val isDay = !symbolCode.endsWith("_night")
        val base = symbolCode
            .removeSuffix("_day")
            .removeSuffix("_night")
            .removeSuffix("_polartwilight")

        val condition = when {
            base == "clearsky" -> WeatherCondition.CLEAR
            base == "fair" -> WeatherCondition.MAINLY_CLEAR
            base == "partlycloudy" -> WeatherCondition.PARTLY_CLOUDY
            base == "cloudy" -> WeatherCondition.OVERCAST
            base == "fog" -> WeatherCondition.FOG
            base.contains("thunder") -> WeatherCondition.THUNDERSTORM
            base.contains("sleet") -> WeatherCondition.SLEET
            base.contains("snowshowers") -> WeatherCondition.SNOW_SHOWERS
            base == "lightsnow" -> WeatherCondition.SNOW_LIGHT
            base == "heavysnow" -> WeatherCondition.SNOW_HEAVY
            base.contains("snow") -> WeatherCondition.SNOW
            base.contains("rainshowers") -> WeatherCondition.RAIN_SHOWERS
            base == "lightrain" -> WeatherCondition.RAIN_LIGHT
            base == "heavyrain" -> WeatherCondition.RAIN_HEAVY
            base.contains("rain") -> WeatherCondition.RAIN
            else -> WeatherCondition.UNKNOWN
        }
        return condition to isDay
    }

    /**
     * MET Norway 返回 UTC 时间而不返回时区偏移：
     * 若设备时区与经度估算相差在 1.5 小时内，直接用设备时区（保证本地完全准确）；
     * 否则按经度估算时区偏移（每 15° 一小时）。
     */
    internal fun estimateUtcOffsetSec(lon: Double, epochSec: Long): Int {
        val approxOffset = (lon / 15.0).roundToInt() * 3600
        val deviceOffset = TimeZone.getDefault().getOffset(epochSec * 1000L) / 1000
        return if (abs(deviceOffset - approxOffset) <= 5400) deviceOffset else approxOffset
    }

    private data class ParsedPoint(
        val epochSec: Long,
        val tempC: Double,
        val humidityPct: Int?,
        val pressureHpa: Double?,
        val cloudCoverPct: Int?,
        val windSpeedMs: Double?,
        val windDirDeg: Int?,
        val symbolCode: String?,
        val precip1hMm: Double?,
        val precip6hMm: Double?,
        val hasNext1h: Boolean,
    )
}
