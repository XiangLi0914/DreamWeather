package io.github.xiangli0914.dreamweather.data.provider.openmeteo

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.domain.model.AirQuality
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.DailyWeather
import io.github.xiangli0914.dreamweather.domain.model.HourlyWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot

object OpenMeteoMapper {
    fun map(
        forecast: OpenMeteoForecastDto,
        aqi: OpenMeteoAqiDto?,
        fetchedAtEpochSec: Long,
        sourceId: String = OpenMeteoProvider.ID,
    ): WeatherSnapshot {
        val cur = forecast.current ?: throw AppError.Parse(IllegalStateException("missing current"))

        val current = CurrentWeather(
            timeEpochSec = cur.time,
            condition = WeatherCondition.fromWmo(cur.weatherCode),
            isDay = cur.isDay == 1,
            temperatureC = cur.temperature2m,
            apparentC = cur.apparentTemperature,
            humidityPct = cur.relativeHumidity2m,
            windSpeedMs = cur.windSpeed10m,
            windDirDeg = cur.windDirection10m,
            windGustMs = cur.windGusts10m,
            pressureHpa = cur.pressureMsl,
            precipitationMm = cur.precipitation,
            cloudCoverPct = cur.cloudCover,
            visibilityKm = cur.visibility?.div(1000.0),
            uvIndex = cur.uvIndex,
            dewPointC = cur.dewPoint2m,
        )

        val hourly = buildList {
            val h = forecast.hourly ?: return@buildList
            val count = h.time.size
            for (i in 0 until count) {
                val temp = h.temperature2m.getOrNull(i) ?: continue
                add(
                    HourlyWeather(
                        timeEpochSec = h.time[i],
                        condition = WeatherCondition.fromWmo(h.weatherCode.getOrNull(i) ?: -1),
                        isDay = (h.isDay.getOrNull(i) ?: 1) == 1,
                        temperatureC = temp,
                        precipitationProbPct = h.precipitationProbability.getOrNull(i),
                        precipitationMm = h.precipitation.getOrNull(i),
                        windSpeedMs = h.windSpeed10m.getOrNull(i),
                    ),
                )
            }
        }.take(24)

        val daily = buildList {
            val d = forecast.daily ?: return@buildList
            val count = d.time.size
            for (i in 0 until count) {
                val maxT = d.temperature2mMax.getOrNull(i) ?: continue
                val minT = d.temperature2mMin.getOrNull(i) ?: continue
                add(
                    DailyWeather(
                        dateEpochSec = d.time[i],
                        condition = WeatherCondition.fromWmo(d.weatherCode.getOrNull(i) ?: -1),
                        tempMaxC = maxT,
                        tempMinC = minT,
                        precipitationProbPct = d.precipitationProbabilityMax.getOrNull(i),
                        precipitationSumMm = d.precipitationSum.getOrNull(i),
                        sunriseEpochSec = d.sunrise.getOrNull(i),
                        sunsetEpochSec = d.sunset.getOrNull(i),
                        uvIndexMax = d.uvIndexMax.getOrNull(i),
                        windSpeedMaxMs = d.windSpeed10mMax.getOrNull(i),
                    ),
                )
            }
        }

        val airQuality = aqi?.current?.let { c ->
            if (c.usAqi == null && c.pm25 == null && c.pm10 == null) null
            else AirQuality(
                aqi = c.usAqi ?: c.europeanAqi,
                standard = if (c.usAqi != null) "US" else "EU",
                pm25 = c.pm25,
                pm10 = c.pm10,
                o3 = c.ozone,
                no2 = c.nitrogenDioxide,
            )
        }

        return WeatherSnapshot(
            sourceId = sourceId,
            fetchedAtEpochSec = fetchedAtEpochSec,
            utcOffsetSec = forecast.utcOffsetSeconds,
            current = current,
            hourly = hourly,
            daily = daily,
            airQuality = airQuality,
        )
    }
}
