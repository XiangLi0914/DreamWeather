package io.github.xiangli0914.dreamweather.data.map

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/**
 * 纯端侧轻量高德地图瓦片加载器：
 * - 零第三方地图 SDK，复用全局 OkHttp（自带合规 User-Agent 与 4 MB 磁盘缓存）；
 * - 优先加载高德中文标准底图（国内秒开、中文路网地名清晰），异常时回退 CartoDB 公开底图；
 * - 内存 LruCache 严格限制最多 36 张瓦片，防止低内存设备 OOM。
 */
class WeatherMapLoader(
    private val client: OkHttpClient,
) {
    private val memoryCache = object : LruCache<String, Bitmap>(36) {}

    /**
     * 加载单张底图瓦片：
     * - 中国境内：优先高德中文标准底图（中文路网地名全、国内秒开）；
     * - 海外地区：直接加载 Esri World_Topo_Map 全球高清底图（国内直连 200ms 可达，含完整海外道路与地名），
     *   避免高德海外高缩放级别返回 179B 空白纯色瓦片。
     */
    suspend fun loadBaseTile(zoom: Int, x: Int, y: Int, dark: Boolean): Bitmap? {
        val n = 1 shl zoom
        if (y < 0 || y >= n) return null
        val wrappedX = ((x % n) + n) % n
        val (tileLat, tileLon) = tileXYToLatLon(wrappedX + 0.5, y + 0.5, zoom)
        val inChina = !isOutsideChina(tileLat, tileLon)

        val amapSub = ((wrappedX + y) and 3) + 1
        val amapUrl = "https://webrd0$amapSub.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=$wrappedX&y=$y&z=$zoom"
        val esriUrl = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$zoom/$y/$wrappedX"

        if (inChina) {
            loadBitmap("amap_${zoom}_${wrappedX}_$y", amapUrl, minBytes = 400)?.let { return it }
            loadBitmap("esri_${zoom}_${wrappedX}_$y", esriUrl)?.let { return it }
        } else {
            loadBitmap("esri_${zoom}_${wrappedX}_$y", esriUrl)?.let { return it }
            loadBitmap("amap_${zoom}_${wrappedX}_$y", amapUrl)?.let { return it }
        }

        val style = if (dark) "dark_all" else "rastertiles/voyager"
        val sub = SUBDOMAINS[(wrappedX + y) and 3]
        val fallbackUrl = "https://$sub.basemaps.cartocdn.com/$style/$zoom/$wrappedX/$y.png"
        return loadBitmap("base_${if (dark) "d" else "l"}_${zoom}_${wrappedX}_$y", fallbackUrl)
    }

    private suspend fun loadBitmap(cacheKey: String, url: String, minBytes: Int = 1): Bitmap? {
        memoryCache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body.bytes()
                    if (bytes.size < minBytes) return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                        memoryCache.put(cacheKey, bmp)
                    }
                }
            }.getOrNull()
        }
    }

    fun clearMemoryCache() {
        memoryCache.evictAll()
    }

    companion object {
        private val SUBDOMAINS = arrayOf("a", "b", "c", "d")

        /** 经纬度转 Web Mercator 连续瓦片坐标（浮点数）。 */
        fun latLonToTileXY(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
            val clampedLat = lat.coerceIn(-85.0511, 85.0511)
            val n = 2.0.pow(zoom)
            val x = (lon + 180.0) / 360.0 * n
            val latRad = clampedLat * PI / 180.0
            val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
            return x to y
        }

        /** Web Mercator 连续瓦片坐标转回经纬度（用于拖拽平移更新中心点）。 */
        fun tileXYToLatLon(x: Double, y: Double, zoom: Int): Pair<Double, Double> {
            val n = 2.0.pow(zoom)
            val lon = (x / n * 360.0 - 180.0).let {
                var v = it
                while (v > 180.0) v -= 360.0
                while (v < -180.0) v += 360.0
                v
            }
            val latRad = atan(sinh(PI * (1.0 - 2.0 * y / n)))
            val lat = (latRad * 180.0 / PI).coerceIn(-85.0, 85.0)
            return lat to lon
        }

        fun tileIndex(coord: Double): Int = floor(coord).toInt()

        /** WGS-84 转 GCJ-02（高德中文底图坐标系），中国大陆外原样返回。 */
        fun wgs84ToGcj02(lat: Double, lon: Double): Pair<Double, Double> {
            if (isOutsideChina(lat, lon)) return lat to lon
            val a = 6378245.0
            val ee = 0.00669342162296594323
            var dLat = transformLat(lon - 105.0, lat - 35.0)
            var dLon = transformLon(lon - 105.0, lat - 35.0)
            val radLat = lat / 180.0 * PI
            var magic = kotlin.math.sin(radLat)
            magic = 1.0 - ee * magic * magic
            val sqrtMagic = kotlin.math.sqrt(magic)
            dLat = (dLat * 180.0) / ((a * (1.0 - ee)) / (magic * sqrtMagic) * PI)
            dLon = (dLon * 180.0) / (a / sqrtMagic * cos(radLat) * PI)
            return (lat + dLat) to (lon + dLon)
        }

        /** GCJ-02 转回 WGS-84，中国大陆外原样返回。 */
        fun gcj02ToWgs84(lat: Double, lon: Double): Pair<Double, Double> {
            if (isOutsideChina(lat, lon)) return lat to lon
            val (gLat, gLon) = wgs84ToGcj02(lat, lon)
            return (lat * 2.0 - gLat) to (lon * 2.0 - gLon)
        }

        private fun isOutsideChina(lat: Double, lon: Double): Boolean =
            lon < 72.004 || lon > 137.8347 || lat < 0.8293 || lat > 55.8271

        private fun transformLat(x: Double, y: Double): Double {
            var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * kotlin.math.sqrt(kotlin.math.abs(x))
            ret += (20.0 * kotlin.math.sin(6.0 * x * PI) + 20.0 * kotlin.math.sin(2.0 * x * PI)) * 2.0 / 3.0
            ret += (20.0 * kotlin.math.sin(y * PI) + 40.0 * kotlin.math.sin(y / 3.0 * PI)) * 2.0 / 3.0
            ret += (160.0 * kotlin.math.sin(y / 12.0 * PI) + 320.0 * kotlin.math.sin(y * PI / 30.0)) * 2.0 / 3.0
            return ret
        }

        private fun transformLon(x: Double, y: Double): Double {
            var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * kotlin.math.sqrt(kotlin.math.abs(x))
            ret += (20.0 * kotlin.math.sin(6.0 * x * PI) + 20.0 * kotlin.math.sin(2.0 * x * PI)) * 2.0 / 3.0
            ret += (20.0 * kotlin.math.sin(x * PI) + 40.0 * kotlin.math.sin(x / 3.0 * PI)) * 2.0 / 3.0
            ret += (150.0 * kotlin.math.sin(x / 12.0 * PI) + 300.0 * kotlin.math.sin(x / 30.0 * PI)) * 2.0 / 3.0
            return ret
        }
    }
}
