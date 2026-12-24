package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.data.geo.OpenMeteoGeoResponseDto
import io.github.xiangli0914.dreamweather.data.geo.OpenMeteoGeocodingMapper
import io.github.xiangli0914.dreamweather.data.network.HttpClientFactory
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoAqiDto
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoForecastDto
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoMapper
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoMapperTest {
    private val json = HttpClientFactory.json

    private fun readFixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "missing fixture $name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun mapsRealForecastAndAqiFixtures() {
        val forecast = json.decodeFromString(OpenMeteoForecastDto.serializer(), readFixture("om_forecast.json"))
        val aqi = json.decodeFromString(OpenMeteoAqiDto.serializer(), readFixture("om_aqi.json"))

        val snap = OpenMeteoMapper.map(forecast, aqi, fetchedAtEpochSec = 1_797_863_500L)

        assertEquals("open-meteo", snap.sourceId)
        assertEquals(28800, snap.utcOffsetSec)
        assertEquals(-3.6, snap.current.temperatureC, 1e-6)
        assertEquals(-7.3, snap.current.apparentC!!, 1e-6)
        assertEquals(50, snap.current.humidityPct)
        assertFalse(snap.current.isDay)
        assertEquals(WeatherCondition.MAINLY_CLEAR, snap.current.condition)
        // 能见度应从米（18540 m）转为千米（18.54 km）
        assertEquals(18.54, snap.current.visibilityKm!!, 1e-4)
        assertEquals(24, snap.hourly.size)
        assertTrue(snap.daily.isNotEmpty())

        val aq = snap.airQuality
        assertNotNull(aq)
        assertEquals(224, aq!!.aqi)
        assertEquals("US", aq.standard)
        assertEquals(329.7, aq.pm25!!, 1e-6)
    }

    @Test
    fun toleratesMissingAqi() {
        val forecast = json.decodeFromString(OpenMeteoForecastDto.serializer(), readFixture("om_forecast.json"))
        val snap = OpenMeteoMapper.map(forecast, aqi = null, fetchedAtEpochSec = 1000L)
        assertNull(snap.airQuality)
        assertEquals(-3.6, snap.current.temperatureC, 1e-6)
    }

    @Test
    fun mapsGeocodingFixture() {
        val dto = json.decodeFromString(OpenMeteoGeoResponseDto.serializer(), readFixture("om_geo.json"))
        val results = OpenMeteoGeocodingMapper.map(dto)
        assertEquals(3, results.size)
        assertEquals("北京", results.first().displayName)
        assertEquals("中国", results.first().country)
        assertEquals(39.9075, results.first().lat, 1e-4)
    }
}
