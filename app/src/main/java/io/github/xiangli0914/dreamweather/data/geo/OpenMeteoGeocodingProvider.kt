package io.github.xiangli0914.dreamweather.data.geo

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.provider.LocationSearchProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

@Serializable
data class OpenMeteoGeoResponseDto(
    val results: List<OpenMeteoGeoItemDto> = emptyList(),
)

@Serializable
data class OpenMeteoGeoItemDto(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
)

object OpenMeteoGeocodingMapper {
    fun map(dto: OpenMeteoGeoResponseDto): List<GeoResult> = dto.results.map { item ->
        val admin = listOfNotNull(
            item.admin1?.takeIf { it.isNotBlank() && it != item.name },
            item.admin2?.takeIf { it.isNotBlank() && it != item.name && it != item.admin1 },
        ).joinToString(" · ").ifBlank { null }
        GeoResult(
            lat = item.latitude,
            lon = item.longitude,
            displayName = item.name,
            adminArea = admin,
            country = item.country?.takeIf { it.isNotBlank() },
        )
    }
}

/**
 * 融合精准地点搜索提供器（零配置、免 API Key、国内极速优先）：
 * 1. 国内免 Key 乡镇/景点极速通道（中国天气网公开搜索 + 本地 3,577 县区坐标库，实测 ~0.35s）；
 * 2. ArcGIS World GeocodeServer（并行补充街道/小区/学校/商场等门牌级精确坐标，不阻塞国内快速结果上屏）；
 * 3. Open-Meteo Geocoding（仅在主通道均无结果时兜底全球小城市）；
 * 并行查询后按 500m 精细半径去重合并，同一街道上的不同具体地点均可独立展示。
 */
class OpenMeteoGeocodingProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val appContext: Context? = null,
    private val arcgisClient: ArcgisPlaceClient? = ArcgisPlaceClient(client, json),
    private val cnWeatherClient: CnWeatherPlaceClient? = CnWeatherPlaceClient(client, json),
) : LocationSearchProvider {

    override suspend fun search(query: String, language: String): Result<List<GeoResult>> = appResult {
        searchProgressive(query, language, onPartial = null)
    }

    /**
     * 渐进式搜索：国内乡镇通道（~0.35s）先回来就立刻通过 [onPartial] 上屏，
     * 同时并行等待 ArcGIS 返回街道/小区/地标级精确坐标后再合并更新，彻底告别白等转圈。
     */
    suspend fun searchProgressive(
        query: String,
        language: String,
        onPartial: ((List<GeoResult>) -> Unit)?,
    ): List<GeoResult> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        appContext?.let { CnPlaceIndex.ensureLoaded(it) }
        val lang = language.lowercase().take(2).ifBlank { "en" }
        val isChinese = trimmed.any { it in '\u4E00'..'\u9FFF' }

        val primaryResults = coroutineScope {
            val cnJob = if (isChinese && cnWeatherClient != null) {
                async {
                    withTimeoutOrNull(2_000L) { cnWeatherClient.searchPlaces(trimmed, limit = 12) }.orEmpty()
                }
            } else {
                null
            }
            val arcgisJob = async {
                withTimeoutOrNull(1_800L) {
                    arcgisClient?.searchPlaces(trimmed, preferChina = isChinese).orEmpty()
                }.orEmpty()
            }

            val cnResults = cnJob?.await().orEmpty()
            if (cnResults.isNotEmpty() && onPartial != null) {
                onPartial(dedupePlaces(cnResults))
            }
            // 国内快速源已命中时，最多只再静默等 ArcGIS 800ms 补充街道/小区，避免纯国内网络下被阻断拖慢
            val arcgisResults = if (cnResults.isNotEmpty()) {
                withTimeoutOrNull(800L) { arcgisJob.await() }.orEmpty()
            } else {
                arcgisJob.await()
            }
            // ArcGIS 坐标更精确排在前，国内乡镇列表紧随其后补全
            arcgisResults + cnResults
        }

        val all = if (primaryResults.isNotEmpty()) {
            primaryResults
        } else {
            val sysFallback = withTimeoutOrNull(1_500L) { searchSystemGeocoder(trimmed, isChinese) }.orEmpty()
            if (sysFallback.isNotEmpty()) {
                sysFallback
            } else {
                withTimeoutOrNull(3_500L) {
                    searchOpenMeteoSmart(trimmed, if (isChinese) "zh" else lang, isChinese)
                }.orEmpty()
            }
        }

        return dedupePlaces(all)
    }

    private fun dedupePlaces(all: List<GeoResult>): List<GeoResult> {
        val merged = mutableListOf<GeoResult>()
        fun addUnique(rawItem: GeoResult) {
            val item = CnPlaceIndex.enrichAdminArea(rawItem)
            val itemShort = stripAdminSuffix(item.displayName)
            val dup = merged.any {
                val itShort = stripAdminSuffix(it.displayName)
                val exactSame = abs(it.lat - item.lat) < 0.004 && abs(it.lon - item.lon) < 0.004 &&
                    it.displayName == item.displayName
                val samePlaceName = (it.displayName == item.displayName || itShort == itemShort) &&
                    abs(it.lat - item.lat) < 0.08 && abs(it.lon - item.lon) < 0.08
                exactSame || samePlaceName
            }
            if (!dup) merged += item
        }
        all.forEach(::addUnique)
        return merged.take(18)
    }

    suspend fun warmup() {
        arcgisClient?.warmup()
    }

    private fun isChinaResult(r: GeoResult): Boolean {
        val c = r.country.orEmpty()
        if (c.contains("中国") || c.equals("China", ignoreCase = true)) return true
        // 兜底按经纬度粗判中国范围
        return r.lat in 18.0..54.0 && r.lon in 73.0..135.5
    }

    private suspend fun searchOpenMeteoSmart(query: String, lang: String, isChinese: Boolean): List<GeoResult> {
        val candidates = buildList {
            add(query)
            val stripped = stripAdminSuffix(query)
            if (stripped.length >= 2 && stripped != query) add(stripped)
            // 支持「长沙 宁乡市」这类带空格的组合，提取最后一段具体区/县/镇名
            val lastToken = query.split(' ', '　').lastOrNull()?.trim().orEmpty()
            if (lastToken.length >= 2 && lastToken != query) {
                add(lastToken)
                val lastStripped = stripAdminSuffix(lastToken)
                if (lastStripped.length >= 2 && lastStripped != lastToken) add(lastStripped)
            }
        }.distinct()
        val combined = mutableListOf<GeoResult>()
        for (term in candidates) {
            val res = runCatching { queryOpenMeteoOnce(term, lang, isChinese) }.getOrDefault(emptyList())
            res.forEach { item ->
                if (combined.none { abs(it.lat - item.lat) < 0.015 && abs(it.lon - item.lon) < 0.015 }) {
                    combined += item
                }
            }
            if (combined.size >= 10) break
        }
        return combined
    }

    private suspend fun queryOpenMeteoOnce(term: String, lang: String, preferChina: Boolean): List<GeoResult> {
        val builder = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", term)
            .addQueryParameter("count", "10")
            .addQueryParameter("language", lang)
            .addQueryParameter("format", "json")
        if (preferChina) {
            builder.addQueryParameter("countryCode", "CN")
        }
        val text = client.executeText(Request.Builder().url(builder.build()).build())
        val dto = json.decodeFromString(OpenMeteoGeoResponseDto.serializer(), text)
        val mapped = OpenMeteoGeocodingMapper.map(dto)
        if (mapped.isNotEmpty() || !preferChina) return mapped
        // 若限定 CN 未命中（例如搜中文海外城市「东京」「纽约」），自动放开全球查询
        val globalUrl = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", term)
            .addQueryParameter("count", "10")
            .addQueryParameter("language", lang)
            .addQueryParameter("format", "json")
            .build()
        val globalText = client.executeText(Request.Builder().url(globalUrl).build())
        return OpenMeteoGeocodingMapper.map(json.decodeFromString(OpenMeteoGeoResponseDto.serializer(), globalText))
    }

    private suspend fun searchSystemGeocoder(query: String, isChinese: Boolean): List<GeoResult> {
        val ctx = appContext ?: return emptyList()
        if (!Geocoder.isPresent()) return emptyList()
        return withTimeoutOrNull(4_000L) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val locale = if (isChinese) Locale.SIMPLIFIED_CHINESE else Locale.getDefault()
                    val geocoder = Geocoder(ctx, locale)
                    suspend fun fetchAddr(q: String): List<Address> =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            suspendCancellableCoroutine { cont ->
                                geocoder.getFromLocationName(q, 10) { list ->
                                    if (cont.isActive) cont.resume(list)
                                }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            geocoder.getFromLocationName(q, 10).orEmpty()
                        }

                    var addresses = fetchAddr(query)
                    if (addresses.isEmpty() && isChinese && !query.startsWith("中国")) {
                        addresses = fetchAddr("中国$query")
                    }
                    addresses.mapNotNull { addr ->
                        if (!addr.hasLatitude() || !addr.hasLongitude()) return@mapNotNull null
                        val name = SystemLocationSource.extractSpotName(addr) ?: query
                        val admin = SystemLocationSource.buildAdminSubtitle(addr, name)
                        GeoResult(
                            lat = addr.latitude,
                            lon = addr.longitude,
                            displayName = name,
                            adminArea = admin,
                            country = addr.countryName?.takeIf { it.isNotBlank() },
                        )
                    }
                }.getOrDefault(emptyList())
            }
        }.orEmpty()
    }

    companion object {
        private val CN_SUFFIXES = listOf("自治县", "自治州", "自治区", "特别行政区", "街道", "新区", "市", "县", "区", "省", "镇", "乡")

        fun stripAdminSuffix(raw: String): String {
            var s = raw.trim()
            for (suffix in CN_SUFFIXES) {
                if (s.endsWith(suffix) && s.length > suffix.length + 1) {
                    s = s.removeSuffix(suffix)
                    break
                }
            }
            return s
        }
    }
}
