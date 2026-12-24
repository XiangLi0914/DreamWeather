package io.github.xiangli0914.dreamweather.data.provider.cma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CnAqiCalculatorTest {

    @Test
    fun pm25BreakpointsMatchGbHj633Standard() {
        // PM2.5 = 35 μg/m³ -> 国标 50（优上限）
        assertEquals(50, CnAqiCalculator.computeCnAqi(pm25 = 35.0, pm10 = null))
        // PM2.5 = 75 μg/m³ -> 国标 100（良上限）
        assertEquals(100, CnAqiCalculator.computeCnAqi(pm25 = 75.0, pm10 = null))
        // PM2.5 = 115 μg/m³ -> 国标 150（轻度污染上限）
        assertEquals(150, CnAqiCalculator.computeCnAqi(pm25 = 115.0, pm10 = null))
        // 多污染物取最高分指数 IAQI
        val aqi = CnAqiCalculator.computeCnAqi(pm25 = 20.0, pm10 = 150.0)
        assertEquals(100, aqi)
    }

    @Test
    fun emptyPollutantsReturnsNull() {
        assertNull(CnAqiCalculator.computeCnAqi(null, null, null, null))
        assertTrue((CnAqiCalculator.computeCnAqi(pm25 = 18.0, pm10 = 32.0) ?: 0) in 1..50)
    }

    @Test
    fun cmaStationGuardRejectsCrossProvinceMismatch() {
        // 上海 (31.23, 121.47) vs 山西上党 (36.05, 113.05) -> 必须拒绝
        org.junit.Assert.assertFalse(CmaProvider.isStationNearby(31.23, 121.47, 36.05, 113.05))
        // 上海 (31.23, 121.47) vs 徐家汇 (31.19, 121.43) -> 必须通过
        assertTrue(CmaProvider.isStationNearby(31.23, 121.47, 31.19, 121.43))
        assertEquals("58367", CmaProvider.DIRECT_CITY_STATION["上海"])
    }
}
