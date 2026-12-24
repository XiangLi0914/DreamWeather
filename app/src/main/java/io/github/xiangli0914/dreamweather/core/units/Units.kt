package io.github.xiangli0914.dreamweather.core.units

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TempUnit { CELSIUS, FAHRENHEIT }
enum class WindUnit { MS, KMH, MPH }
enum class PressureUnit { HPA, MMHG }
enum class PrecipUnit { MM, INCH }

data class UnitPrefs(
    val temp: TempUnit = TempUnit.CELSIUS,
    val wind: WindUnit = WindUnit.MS,
    val pressure: PressureUnit = PressureUnit.HPA,
    val precip: PrecipUnit = PrecipUnit.MM,
)

/** 单位换算。内部标准单位：℃、m/s、hPa、mm。 */
object UnitConverter {
    fun temperature(celsius: Double, unit: TempUnit): Double = when (unit) {
        TempUnit.CELSIUS -> celsius
        TempUnit.FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
    }

    fun wind(ms: Double, unit: WindUnit): Double = when (unit) {
        WindUnit.MS -> ms
        WindUnit.KMH -> ms * 3.6
        WindUnit.MPH -> ms * 2.2369362920544
    }

    fun pressure(hpa: Double, unit: PressureUnit): Double = when (unit) {
        PressureUnit.HPA -> hpa
        PressureUnit.MMHG -> hpa * 0.750061683
    }

    fun precipitation(mm: Double, unit: PrecipUnit): Double = when (unit) {
        PrecipUnit.MM -> mm
        PrecipUnit.INCH -> mm / 25.4
    }

    // —— 供各数据源 Mapper 转为标准单位 ——
    fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0
    fun kelvinToCelsius(k: Double): Double = k - 273.15
    fun kmhToMs(kmh: Double): Double = kmh / 3.6
    fun mphToMs(mph: Double): Double = mph / 2.2369362920544
    fun inchToMm(inch: Double): Double = inch * 25.4
    fun inHgToHpa(inHg: Double): Double = inHg * 33.8638866667
}

/** 展示层格式化（只在 UI 前一步调用）。 */
object UnitFormatter {
    fun temperature(celsius: Double, unit: TempUnit): String {
        val v = UnitConverter.temperature(celsius, unit).roundToInt()
        return "$v°"
    }

    fun wind(ms: Double, unit: WindUnit): String {
        val v = UnitConverter.wind(ms, unit)
        return when (unit) {
            WindUnit.MS -> "${oneDecimal(v)} m/s"
            WindUnit.KMH -> "${v.roundToInt()} km/h"
            WindUnit.MPH -> "${v.roundToInt()} mph"
        }
    }

    fun pressure(hpa: Double, unit: PressureUnit): String {
        val v = UnitConverter.pressure(hpa, unit).roundToInt()
        return when (unit) {
            PressureUnit.HPA -> "$v hPa"
            PressureUnit.MMHG -> "$v mmHg"
        }
    }

    fun precipitation(mm: Double, unit: PrecipUnit): String {
        val v = UnitConverter.precipitation(mm, unit)
        return when (unit) {
            PrecipUnit.MM -> "${oneDecimal(v)} mm"
            PrecipUnit.INCH -> "${String.format(Locale.US, "%.2f", v)} in"
        }
    }

    fun percent(value: Int): String = "$value%"

    fun visibilityKm(km: Double): String =
        if (km >= 10) "${km.roundToInt()} km" else "${oneDecimal(km)} km"

    fun oneDecimal(v: Double): String {
        val s = String.format(Locale.US, "%.1f", v)
        // 避免出现 "-0.0"
        return if (abs(v) < 0.05) "0.0" else s
    }
}
