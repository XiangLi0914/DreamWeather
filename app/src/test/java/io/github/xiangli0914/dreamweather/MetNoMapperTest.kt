package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.data.network.HttpClientFactory
import io.github.xiangli0914.dreamweather.data.provider.metno.MetNoMapper
import io.github.xiangli0914.dreamweather.data.provider.metno.MetNoProvider
import io.github.xiangli0914.dreamweather.data.provider.metno.MetNoResponseDto
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetNoMapperTest {
    private val json = HttpClientFactory.json

    private fun readFixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "missing fixture $name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun mapsSymbolCodesWithDayNight() {
        assertEquals(WeatherCondition.CLEAR to true, MetNoMapper.mapSymbol("clearsky_day"))
        assertEquals(WeatherCondition.CLEAR to false, MetNoMapper.mapSymbol("clearsky_night"))
        assertEquals(WeatherCondition.MAINLY_CLEAR to false, MetNoMapper.mapSymbol("fair_night"))
        assertEquals(WeatherCondition.PARTLY_CLOUDY to true, MetNoMapper.mapSymbol("partlycloudy_day"))
        assertEquals(WeatherCondition.OVERCAST to true, MetNoMapper.mapSymbol("cloudy"))
        assertEquals(WeatherCondition.FOG to true, MetNoMapper.mapSymbol("fog"))
        assertEquals(WeatherCondition.RAIN_LIGHT to true, MetNoMapper.mapSymbol("lightrain"))
        assertEquals(WeatherCondition.RAIN_HEAVY to true, MetNoMapper.mapSymbol("heavyrain"))
        assertEquals(WeatherCondition.RAIN_SHOWERS to false, MetNoMapper.mapSymbol("rainshowers_night"))
        assertEquals(WeatherCondition.SNOW_HEAVY to true, MetNoMapper.mapSymbol("heavysnow"))
        assertEquals(WeatherCondition.SLEET to true, MetNoMapper.mapSymbol("sleet"))
        assertEquals(WeatherCondition.THUNDERSTORM to true, MetNoMapper.mapSymbol("heavyrainandthunder"))
        assertEquals(WeatherCondition.UNKNOWN to true, MetNoMapper.mapSymbol(null))
    }

    @Test
    fun mapsRealMetNoCompactFixture() {
        val dto = json.decodeFromString(MetNoResponseDto.serializer(), readFixture("metno_compact.json"))
        // 2026-12-21T15:05:00Z
        val fetchedAt = 1_797_865_500L
        val snap = MetNoMapper.map(
            dto = dto,
            lat = 39.9042,
            lon = 116.4074,
            fetchedAtEpochSec = fetchedAt,
            utcOffsetSec = 8 * 3600,
        )

        assertEquals(MetNoProvider.ID, snap.sourceId)
        assertEquals(8 * 3600, snap.utcOffsetSec)
        assertEquals(-3.8, snap.current.temperatureC, 1e-6)
        assertEquals(51, snap.current.humidityPct)
        assertEquals(1026.6, snap.current.pressureHpa!!, 1e-6)
        assertFalse(snap.current.isDay)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, snap.current.condition)
        assertNull(snap.airQuality)
        assertEquals(24, snap.hourly.size)
        assertTrue(snap.daily.size in 7..9)
        snap.daily.forEach { d ->
            assertTrue("tempMax >= tempMin", d.tempMaxC >= d.tempMinC)
        }
    }

    @Test
    fun metNoEnforcesThreeHourCacheAndThrottle() {
        val provider = MetNoProvider(HttpClientFactory.create(isDebug = false), json)
        assertFalse(provider.capabilities.requiresApiKey)
        assertFalse(provider.capabilities.hasAirQuality)
        assertTrue(provider.capabilities.cacheTtlSec >= 3 * 3600L)
        assertTrue(provider.capabilities.minRefreshIntervalSec >= 3 * 3600L)
    }
}
