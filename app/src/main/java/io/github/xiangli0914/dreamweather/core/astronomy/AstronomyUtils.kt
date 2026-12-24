package io.github.xiangli0914.dreamweather.core.astronomy

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MoonPhase {
    NEW_MOON,
    WAXING_CRESCENT,
    FIRST_QUARTER,
    WAXING_GIBBOUS,
    FULL_MOON,
    WANING_GIBBOUS,
    LAST_QUARTER,
    WANING_CRESCENT,
}

data class MoonInfo(
    val phase: MoonPhase,
    val illuminationPct: Int,
    val daysToFullMoon: Int,
    /** 月龄占比：0.0=新月，0.5=满月，1.0=下次新月。 */
    val ageFraction: Float,
)

/** 纯端侧轻量天文计算（零外部依赖）：精确估算月相、照射百分比与蒲福风级。 */
object AstronomyUtils {
    private const val SYNODIC_MONTH_DAYS = 29.53058867
    // 参考新月时刻：2000-01-06T18:14:00Z（epoch 秒）
    private const val KNOWN_NEW_MOON_EPOCH_SEC = 947_182_440L

    fun moonInfo(epochSec: Long): MoonInfo {
        val daysSince = (epochSec - KNOWN_NEW_MOON_EPOCH_SEC) / 86_400.0
        val cycles = daysSince / SYNODIC_MONTH_DAYS
        val frac = (cycles - floor(cycles)).coerceIn(0.0, 1.0)
        val illumination = ((1.0 - cos(2.0 * PI * frac)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)

        val ageDays = frac * SYNODIC_MONTH_DAYS
        val halfCycle = SYNODIC_MONTH_DAYS / 2.0
        val daysToFull = if (ageDays <= halfCycle) {
            (halfCycle - ageDays).roundToInt()
        } else {
            (SYNODIC_MONTH_DAYS - ageDays + halfCycle).roundToInt()
        }

        val phase = when {
            frac < 0.03 || frac >= 0.97 -> MoonPhase.NEW_MOON
            frac < 0.22 -> MoonPhase.WAXING_CRESCENT
            frac < 0.28 -> MoonPhase.FIRST_QUARTER
            frac < 0.47 -> MoonPhase.WAXING_GIBBOUS
            frac < 0.53 -> MoonPhase.FULL_MOON
            frac < 0.72 -> MoonPhase.WANING_GIBBOUS
            frac < 0.78 -> MoonPhase.LAST_QUARTER
            else -> MoonPhase.WANING_CRESCENT
        }

        return MoonInfo(
            phase = phase,
            illuminationPct = illumination,
            daysToFullMoon = daysToFull,
            ageFraction = frac.toFloat(),
        )
    }

    /** 风速（m/s）转为蒲福风级（0–12 级）。 */
    fun beaufortScale(ms: Double): Int = when {
        ms < 0.3 -> 0
        ms < 1.6 -> 1
        ms < 3.4 -> 2
        ms < 5.5 -> 3
        ms < 8.0 -> 4
        ms < 10.8 -> 5
        ms < 13.9 -> 6
        ms < 17.2 -> 7
        ms < 20.8 -> 8
        ms < 24.5 -> 9
        ms < 28.5 -> 10
        ms < 32.7 -> 11
        else -> 12
    }

    /**
     * 计算指定 UTC 时刻与经纬度的太阳高度角（弧度）。
     * 综合考虑年内日期（季节/太阳赤纬）、经度与均时差（真太阳时），完全不依赖设备本地时区，
     * 能准确处理冬季低太阳高度角、高纬度极昼/极夜及跨时区场景。
     */
    fun solarElevationRad(epochSec: Long, latDeg: Double, lonDeg: Double): Double {
        val utc = Instant.ofEpochSecond(epochSec).atOffset(ZoneOffset.UTC)
        val dayOfYear = utc.dayOfYear
        val utcHours = utc.hour + utc.minute / 60.0 + utc.second / 3600.0

        // Spencer 分数年角（弧度）
        val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1 + (utcHours - 12.0) / 24.0)
        // 太阳赤纬角（弧度，约 -23.44°..+23.44°）
        val decl = 0.006918 -
            0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) + 0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) + 0.00148 * sin(3.0 * gamma)
        // 均时差（分钟）
        val eqTimeMin = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) - 0.040849 * sin(2.0 * gamma)
            )

        // 当地真太阳时（小时，0..24）
        val solarTimeHours = ((utcHours + lonDeg / 15.0 + eqTimeMin / 60.0) % 24.0 + 24.0) % 24.0
        val hourAngleRad = (solarTimeHours - 12.0) * 15.0 * PI / 180.0
        val latRad = latDeg.coerceIn(-90.0, 90.0) * PI / 180.0

        val sinElev = (sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * cos(hourAngleRad))
            .coerceIn(-1.0, 1.0)
        return asin(sinElev)
    }

    /**
     * 当天气源未返回紫外线数据时，按纬度、季节太阳赤纬、当地真太阳时高度角与云量做物理推算。
     * - 太阳在地平线以下（夜晚或极夜）直接返回 0.0；
     * - 晴空 UV 遵循经验幂律 `12.5 * sin(elevation)^1.3`（与中低纬正午和冬季高纬实测趋势一致）；
     * - 云量衰减采用气象常用的非线性系数 `1 - 0.75 * (cloud)^3.4`（薄云衰减较弱，厚阴云显著衰减）。
     */
    fun estimateUvIndex(
        epochSec: Long,
        latDeg: Double,
        lonDeg: Double,
        cloudCoverPct: Int?,
    ): Double {
        val elev = solarElevationRad(epochSec, latDeg, lonDeg)
        if (elev <= 0.0) return 0.0
        val sinElev = sin(elev).coerceIn(0.0, 1.0)
        val clearSkyUv = 12.5 * sinElev.pow(1.3)
        val cloudFrac = (cloudCoverPct ?: 20).coerceIn(0, 100) / 100.0
        val cloudFactor = (1.0 - 0.75 * cloudFrac.pow(3.4)).coerceIn(0.20, 1.0)
        return (clearSkyUv * cloudFactor).coerceIn(0.0, 12.0)
    }

    /**
     * 估算指定日期（按目标城市时区 `utcOffsetSec` 的当地日期）的日间太阳中天最高 UV。
     * 用于在源未返回日最高 UV 时给出合理参考。
     */
    fun estimateDailyMaxUvIndex(
        epochSec: Long,
        utcOffsetSec: Int,
        latDeg: Double,
        lonDeg: Double,
        cloudCoverPct: Int?,
    ): Double {
        val zone = ZoneOffset.ofTotalSeconds(utcOffsetSec)
        val localDate = Instant.ofEpochSecond(epochSec).atOffset(zone).toLocalDate()
        // 取当地 06:00..18:00 逐小时太阳高度角峰值，兼容经度与行政时区存在偏差的跨时区城市（如乌鲁木齐/西班牙）
        val startOfDayUtc = localDate.atStartOfDay().toEpochSecond(zone)
        var maxUv = 0.0
        for (h in 0..23) {
            val sample = estimateUvIndex(startOfDayUtc + h * 3600L + 1800L, latDeg, lonDeg, cloudCoverPct)
            if (sample > maxUv) maxUv = sample
        }
        return maxUv
    }
}
