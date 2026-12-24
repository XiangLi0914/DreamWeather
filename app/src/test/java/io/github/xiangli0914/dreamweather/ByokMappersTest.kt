package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.core.astronomy.AstronomyUtils
import io.github.xiangli0914.dreamweather.data.provider.caiyun.CaiyunMapper
import io.github.xiangli0914.dreamweather.data.provider.openweather.OpenWeatherMapper
import io.github.xiangli0914.dreamweather.data.provider.qweather.QWeatherMapper
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ByokMappersTest {

    @Test
    fun astronomyMoonAndBeaufortAreValid() {
        val moon = AstronomyUtils.moonInfo(1_797_865_500L)
        assertTrue(moon.illuminationPct in 0..100)
        assertTrue(moon.daysToFullMoon in 0..30)
        assertEquals(0, AstronomyUtils.beaufortScale(0.1))
        assertEquals(1, AstronomyUtils.beaufortScale(1.1))
        assertEquals(4, AstronomyUtils.beaufortScale(6.0))
        assertEquals(12, AstronomyUtils.beaufortScale(35.0))
    }

    @Test
    fun qweatherIconMapping() {
        assertEquals(WeatherCondition.CLEAR to true, QWeatherMapper.mapIcon("100"))
        assertEquals(WeatherCondition.CLEAR to false, QWeatherMapper.mapIcon("150"))
        assertEquals(WeatherCondition.RAIN_HEAVY to true, QWeatherMapper.mapIcon("307"))
        assertEquals(WeatherCondition.SLEET to true, QWeatherMapper.mapIcon("404"))
        assertEquals(WeatherCondition.HAZE to true, QWeatherMapper.mapIcon("502"))
    }

    @Test
    fun openWeatherConditionMapping() {
        assertEquals(WeatherCondition.CLEAR, OpenWeatherMapper.mapCondition(800))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenWeatherMapper.mapCondition(802))
        assertEquals(WeatherCondition.THUNDERSTORM, OpenWeatherMapper.mapCondition(211))
        assertEquals(WeatherCondition.RAIN_LIGHT, OpenWeatherMapper.mapCondition(500))
        assertEquals(WeatherCondition.SNOW_HEAVY, OpenWeatherMapper.mapCondition(602))
    }

    @Test
    fun caiyunSkyconMapping() {
        assertEquals(WeatherCondition.CLEAR to true, CaiyunMapper.mapSkycon("CLEAR_DAY"))
        assertEquals(WeatherCondition.CLEAR to false, CaiyunMapper.mapSkycon("CLEAR_NIGHT"))
        assertEquals(WeatherCondition.RAIN_HEAVY to true, CaiyunMapper.mapSkycon("HEAVY_RAIN"))
        assertEquals(WeatherCondition.HAZE to true, CaiyunMapper.mapSkycon("MODERATE_HAZE"))
        assertEquals(WeatherCondition.WINDY to true, CaiyunMapper.mapSkycon("WIND"))
    }
}
