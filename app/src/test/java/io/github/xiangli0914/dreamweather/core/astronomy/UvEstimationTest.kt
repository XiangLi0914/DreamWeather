package io.github.xiangli0914.dreamweather.core.astronomy

import io.github.xiangli0914.dreamweather.core.units.UnitPrefs
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.ui.home.WeatherDisplayMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 覆盖冬季、高纬度极夜/极昼、跨时区真太阳时、云量衰减以及“有实测 UV 优先用实测”等核心场景。
 */
class UvEstimationTest {

    @Test
    fun winterSolsticeNoonIsMuchLowerThanSummerSolsticeInBeijing() {
        // 北京 (39.9°N, 116.4°E) 地方正午约 UTC 04:15
        val summerNoon = Instant.parse("2026-06-21T04:15:00Z").epochSecond
        val winterNoon = Instant.parse("2026-12-21T04:15:00Z").epochSecond

        val summerUv = AstronomyUtils.estimateUvIndex(summerNoon, 39.9, 116.4, cloudCoverPct = 0)
        val winterUv = AstronomyUtils.estimateUvIndex(winterNoon, 39.9, 116.4, cloudCoverPct = 0)

        assertTrue("夏季晴空正午 UV 应较高 ($summerUv)", summerUv > 8.5)
        assertTrue("冬季晴空正午 UV 应明显偏低 ($winterUv)", winterUv in 1.5..4.5)
        assertTrue("冬季应显著低于夏季", winterUv < summerUv * 0.5)
    }

    @Test
    fun highLatitudePolarNightHasZeroUvAllDay() {
        // 挪威特罗姆瑟 (69.65°N, 18.96°E) 冬至全天处于极夜，太阳永不升起
        val winterDayStart = Instant.parse("2026-12-21T00:00:00Z").epochSecond
        val dailyMax = AstronomyUtils.estimateDailyMaxUvIndex(
            epochSec = winterDayStart,
            utcOffsetSec = 3600,
            latDeg = 69.65,
            lonDeg = 18.96,
            cloudCoverPct = 0,
        )
        assertEquals("北极圈冬至极夜全天 UV 应严格为 0", 0.0, dailyMax, 1e-6)
    }

    @Test
    fun highLatitudeSummerHasPositiveMiddayUv() {
        // 特罗姆瑟夏至正午（UTC 10:45）太阳高度角约 43.8°
        val summerNoon = Instant.parse("2026-06-21T10:45:00Z").epochSecond
        val uv = AstronomyUtils.estimateUvIndex(summerNoon, 69.65, 18.96, cloudCoverPct = 0)
        assertTrue("高纬度夏至正午应有中等 UV ($uv)", uv in 4.0..8.5)
    }

    @Test
    fun crossTimezoneSameUtcInstantProducesOppositeDayNightUv() {
        // 2026-06-21 04:00 UTC：东京(139.7°E)接近正午，纽约(-74.0°W)处于深夜
        val utcInstant = Instant.parse("2026-06-21T04:00:00Z").epochSecond
        val tokyoUv = AstronomyUtils.estimateUvIndex(utcInstant, 35.68, 139.77, cloudCoverPct = 0)
        val newYorkUv = AstronomyUtils.estimateUvIndex(utcInstant, 40.71, -74.01, cloudCoverPct = 0)

        assertTrue("东京正午应有高 UV ($tokyoUv)", tokyoUv > 8.0)
        assertEquals("同一 UTC 时刻纽约深夜 UV 应为 0", 0.0, newYorkUv, 1e-6)
    }

    @Test
    fun administrativeTimezoneOffsetCityStillTracksTrueSolarNoon() {
        // 乌鲁木齐 (43.8°N, 87.6°E) 使用 UTC+8 行政时区，真太阳正午约在北京时间 14:10 (UTC 06:10)
        val bjt0700 = Instant.parse("2026-12-21T23:00:00Z").epochSecond // 北京时间 07:00（天未亮）
        val bjt1410 = Instant.parse("2026-12-21T06:10:00Z").epochSecond // 北京时间 14:10（真太阳正午）

        val uvEarly = AstronomyUtils.estimateUvIndex(bjt0700, 43.82, 87.62, cloudCoverPct = 0)
        val uvNoon = AstronomyUtils.estimateUvIndex(bjt1410, 43.82, 87.62, cloudCoverPct = 0)

        assertEquals("乌鲁木齐冬至早 7 点尚未日出，UV 应为 0", 0.0, uvEarly, 1e-6)
        assertTrue("乌鲁木齐冬至 14:10 真太阳正午 UV 应 > 1.0 ($uvNoon)", uvNoon > 1.0)
    }

    @Test
    fun heavyCloudCoverSignificantlyAttenuatesUv() {
        val noon = Instant.parse("2026-06-21T04:15:00Z").epochSecond
        val clearUv = AstronomyUtils.estimateUvIndex(noon, 39.9, 116.4, cloudCoverPct = 0)
        val overcastUv = AstronomyUtils.estimateUvIndex(noon, 39.9, 116.4, cloudCoverPct = 100)

        assertTrue("100% 阴天 UV ($overcastUv) 应显著低于晴空 ($clearUv)", overcastUv < clearUv * 0.4)
    }

    @Test
    fun mapperPrefersRealProviderUvOverEstimation() {
        val snapWithRealUv = WeatherSnapshot(
            sourceId = "open-meteo",
            fetchedAtEpochSec = Instant.parse("2026-06-21T04:15:00Z").epochSecond,
            utcOffsetSec = 8 * 3600,
            current = CurrentWeather(
                timeEpochSec = Instant.parse("2026-06-21T04:15:00Z").epochSecond,
                temperatureC = 28.0,
                condition = WeatherCondition.CLEAR,
                isDay = true,
                uvIndex = 7.4,
            ),
        )
        val displayReal = WeatherDisplayMapper.map(snapWithRealUv, UnitPrefs(), null, lat = 39.9, lon = 116.4)
        val realUv = requireNotNull(displayReal.detail.uv)
        assertFalse("有实测 UV 时不应标记为估算", realUv.isEstimated)
        assertEquals(7.4, realUv.value, 1e-6)

        val snapNoUv = snapWithRealUv.copy(current = snapWithRealUv.current.copy(uvIndex = null))
        val displayEst = WeatherDisplayMapper.map(snapNoUv, UnitPrefs(), null, lat = 39.9, lon = 116.4)
        val estUv = requireNotNull(displayEst.detail.uv)
        assertTrue("源无 UV 时应启用推算并标注", estUv.isEstimated)
        assertTrue(estUv.value > 5.0)
    }
}
