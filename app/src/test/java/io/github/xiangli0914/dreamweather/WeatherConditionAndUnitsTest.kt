package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.core.units.PrecipUnit
import io.github.xiangli0914.dreamweather.core.units.PressureUnit
import io.github.xiangli0914.dreamweather.core.units.TempUnit
import io.github.xiangli0914.dreamweather.core.units.UnitConverter
import io.github.xiangli0914.dreamweather.core.units.UnitFormatter
import io.github.xiangli0914.dreamweather.core.units.WindUnit
import io.github.xiangli0914.dreamweather.data.network.RedactingLogInterceptor
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WeatherConditionAndUnitsTest {

    @Test
    fun wmoCodesMapToExpectedConditions() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmo(0))
        assertEquals(WeatherCondition.MAINLY_CLEAR, WeatherCondition.fromWmo(1))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmo(2))
        assertEquals(WeatherCondition.OVERCAST, WeatherCondition.fromWmo(3))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmo(45))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmo(53))
        assertEquals(WeatherCondition.RAIN_LIGHT, WeatherCondition.fromWmo(61))
        assertEquals(WeatherCondition.RAIN_HEAVY, WeatherCondition.fromWmo(65))
        assertEquals(WeatherCondition.SNOW_HEAVY, WeatherCondition.fromWmo(75))
        assertEquals(WeatherCondition.RAIN_SHOWERS, WeatherCondition.fromWmo(80))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmo(95))
        assertEquals(WeatherCondition.THUNDERSTORM_HAIL, WeatherCondition.fromWmo(99))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmo(999))
    }

    @Test
    fun unitConversionsAreAccurate() {
        assertEquals(32.0, UnitConverter.temperature(0.0, TempUnit.FAHRENHEIT), 1e-6)
        assertEquals(212.0, UnitConverter.temperature(100.0, TempUnit.FAHRENHEIT), 1e-6)
        assertEquals(-40.0, UnitConverter.temperature(-40.0, TempUnit.FAHRENHEIT), 1e-6)
        assertEquals(0.0, UnitConverter.fahrenheitToCelsius(32.0), 1e-6)
        assertEquals(0.0, UnitConverter.kelvinToCelsius(273.15), 1e-6)

        assertEquals(36.0, UnitConverter.wind(10.0, WindUnit.KMH), 1e-6)
        assertEquals(22.3693629, UnitConverter.wind(10.0, WindUnit.MPH), 1e-4)
        assertEquals(10.0, UnitConverter.kmhToMs(36.0), 1e-6)

        assertEquals(760.0, UnitConverter.pressure(1013.25, PressureUnit.MMHG), 0.1)
        assertEquals(1.0, UnitConverter.precipitation(25.4, PrecipUnit.INCH), 1e-6)
    }

    @Test
    fun formatterHandlesNegativeZero() {
        assertEquals("0.0", UnitFormatter.oneDecimal(-0.01))
        assertEquals("0.0 m/s", UnitFormatter.wind(-0.01, WindUnit.MS))
        assertEquals("0°", UnitFormatter.temperature(-0.2, TempUnit.CELSIUS))
    }

    @Test
    fun urlRedactionHidesSecrets() {
        val url = "https://example.com/v1?lat=39.9&key=SUPER_SECRET&token=ABC123&appid=XYZ".toHttpUrl()
        val redacted = RedactingLogInterceptor.redactUrl(url)
        assertFalse(redacted.contains("SUPER_SECRET"))
        assertFalse(redacted.contains("ABC123"))
        assertFalse(redacted.contains("XYZ"))
        assertEquals(true, redacted.contains("lat=39.9"))
    }
}
