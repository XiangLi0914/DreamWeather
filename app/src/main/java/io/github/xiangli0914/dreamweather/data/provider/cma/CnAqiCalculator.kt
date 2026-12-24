package io.github.xiangli0914.dreamweather.data.provider.cma

import kotlin.math.ceil

/**
 * 中国环境监测总站国标《环境空气质量指数（AQI）技术规定（HJ 633-2012）》计算器：
 * 根据 PM2.5、PM10、O3、NO2 实时浓度（μg/m³）精确计算分指数 IAQI 并取最大值作为国标 CN AQI。
 */
object CnAqiCalculator {

    private val AQI_BP = doubleArrayOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0, 400.0, 500.0)
    private val PM25_BP = doubleArrayOf(0.0, 35.0, 75.0, 115.0, 150.0, 250.0, 350.0, 500.0)
    private val PM10_BP = doubleArrayOf(0.0, 50.0, 150.0, 250.0, 350.0, 420.0, 500.0, 600.0)
    private val O3_1H_BP = doubleArrayOf(0.0, 160.0, 200.0, 300.0, 400.0, 800.0, 1000.0, 1200.0)
    private val NO2_1H_BP = doubleArrayOf(0.0, 100.0, 200.0, 700.0, 1200.0, 2340.0, 3090.0, 3840.0)

    fun computeCnAqi(
        pm25: Double?,
        pm10: Double?,
        o3: Double? = null,
        no2: Double? = null,
    ): Int? {
        val list = buildList {
            pm25?.takeIf { it >= 0.0 }?.let { add(calcIaqi(it, PM25_BP)) }
            pm10?.takeIf { it >= 0.0 }?.let { add(calcIaqi(it, PM10_BP)) }
            o3?.takeIf { it >= 0.0 }?.let { add(calcIaqi(it, O3_1H_BP)) }
            no2?.takeIf { it >= 0.0 }?.let { add(calcIaqi(it, NO2_1H_BP)) }
        }
        return list.maxOrNull()
    }

    private fun calcIaqi(value: Double, bp: DoubleArray): Int {
        if (value <= 0.0) return 0
        for (i in 0 until bp.lastIndex) {
            val lo = bp[i]
            val hi = bp[i + 1]
            if (value <= hi) {
                val aqiLo = AQI_BP[i]
                val aqiHi = AQI_BP[i + 1]
                val raw = (aqiHi - aqiLo) / (hi - lo) * (value - lo) + aqiLo
                return ceil(raw).toInt().coerceIn(0, 500)
            }
        }
        return 500
    }
}
