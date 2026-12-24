package io.github.xiangli0914.dreamweather.data.geo

import android.util.LruCache
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import kotlin.math.abs

@Serializable
private data class ArcgisSuggestResponseDto(
    val suggestions: List<ArcgisSuggestionDto> = emptyList(),
)

@Serializable
private data class ArcgisSuggestionDto(
    val text: String = "",
    val magicKey: String = "",
    val isCollection: Boolean = false,
)

@Serializable
private data class ArcgisCandidatesResponseDto(
    val candidates: List<ArcgisCandidateDto> = emptyList(),
)

@Serializable
private data class ArcgisCandidateDto(
    val address: String = "",
    val location: ArcgisPointDto? = null,
    val score: Double = 0.0,
    val attributes: ArcgisAttributesDto = ArcgisAttributesDto(),
)

@Serializable
private data class ArcgisPointDto(
    val x: Double = 0.0,
    val y: Double = 0.0,
)

@Serializable
private data class ArcgisAttributesDto(
    @SerialName("PlaceName") val placeName: String = "",
    @SerialName("ShortLabel") val shortLabel: String = "",
    @SerialName("LongLabel") val longLabel: String = "",
    @SerialName("Place_addr") val placeAddr: String = "",
    @SerialName("Match_addr") val matchAddr: String = "",
    @SerialName("Neighborhood") val neighborhood: String = "",
    @SerialName("District") val district: String = "",
    @SerialName("City") val city: String = "",
    @SerialName("Subregion") val subregion: String = "",
    @SerialName("Region") val region: String = "",
    @SerialName("CntryName") val countryName: String = "",
)

@Serializable
private data class ArcgisReverseResponseDto(
    val address: ArcgisAttributesDto? = null,
    val location: ArcgisPointDto? = null,
)

data class ResolvedSpot(
    val name: String,
    val adminArea: String?,
    val country: String?,
)

/**
 * 免注册、零配置的精准地点级（POI / 小区 / 学校 / 商场 / 街道 / 乡镇）搜索与逆地理编码客户端：
 * 基于公开的 ArcGIS World GeocodeServer（内置 ChinaLocator 中国定位库，国内直连秒响应，原生 WGS-84 坐标）。
 */
class ArcgisPlaceClient(
    private val client: OkHttpClient,
    private val json: Json,
) {
    private val queryCache = object : LruCache<String, List<GeoResult>>(64) {}

    /**
     * 静默预热 HTTP/2 TLS 连接池：进入搜索页时调用一次，
     * 后续所有搜索请求复用同一条连接，真实响应可从 ~5s 降至 ~170ms。
     */
    suspend fun warmup() = withContext(Dispatchers.IO) {
        withTimeoutOrNull(6_000L) {
            runCatching {
                val req = Request.Builder()
                    .url("$BASE_URL/suggest?f=json&text=a&maxSuggestions=1")
                    .build()
                client.newCall(req).execute().use { /* 仅建连保活 */ }
            }
        }
    }

    /**
     * 极速地点级搜索：
     * 1. 先命中内存缓存（0ms）；
     * 2. 默认单次 `findAddressCandidates` 直接返回坐标与完整地址（复用连接仅 ~170ms）；
     * 3. 仅当直接匹配不足（如输入半截前缀）时，再复用连接补查 `suggest` 前 3 条。
     */
    suspend fun searchPlaces(query: String, preferChina: Boolean): List<GeoResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val cacheKey = "${if (preferChina) "cn" else "gl"}:$q"
        queryCache.get(cacheKey)?.let { return@withContext it }

        val merged = mutableListOf<GeoResult>()
        fun addSpot(item: GeoResult) {
            // 500 米精细去重：同一条街上的不同商场/小区都能独立保留
            val dup = merged.any {
                val veryClose = abs(it.lat - item.lat) < 0.004 && abs(it.lon - item.lon) < 0.004 &&
                    it.displayName == item.displayName
                val exactCoord = abs(it.lat - item.lat) < 0.0008 && abs(it.lon - item.lon) < 0.0008
                veryClose || exactCoord
            }
            if (!dup) merged += item
        }

        // 第 1 步：单次直接匹配（最快，1 个 RTT）
        val direct = findCandidates(singleLine = q, magicKey = null, preferChina = preferChina, max = 10)
        direct.forEach(::addSpot)

        // 第 2 步：若直接匹配不足 2 条（例如只打了半截前缀「花明」），再补一次 suggest 联想（复用连接极快）
        if (merged.size < 2) {
            coroutineScope {
                val suggestions = fetchSuggestions(q, preferChina)
                    .filterNot { it.isCollection }
                    .take(4)
                val resolved = suggestions.map { s ->
                    async {
                        findCandidates(
                            singleLine = s.text,
                            magicKey = s.magicKey,
                            preferChina = false,
                            max = 1,
                            fallbackFullText = s.text,
                        ).firstOrNull()
                    }
                }.awaitAll().filterNotNull()
                resolved.forEach(::addSpot)
            }
        }

        // 第 3 步：若限定中国未搜到（比如用中文搜「东京塔」「时代广场」），放开全球搜一次
        if (merged.isEmpty() && preferChina) {
            findCandidates(singleLine = q, magicKey = null, preferChina = false, max = 8).forEach(::addSpot)
        }

        val finalList = merged.take(15)
        if (finalList.isNotEmpty()) {
            queryCache.put(cacheKey, finalList)
        }
        finalList
    }

    /** GPS 坐标逆地理编码：精确解析到具体地标 / 小区 / 街道 / 乡镇（简体中文）。 */
    suspend fun reverseGeocode(lat: Double, lon: Double): ResolvedSpot? = withContext(Dispatchers.IO) {
        runCatching {
            val locParam = String.format(Locale.US, "%.6f,%.6f", lon, lat)
            val url = "$BASE_URL/reverseGeocode".toHttpUrl().newBuilder()
                .addQueryParameter("f", "json")
                .addQueryParameter("location", locParam)
                .addQueryParameter("langCode", "CHI")
                .addQueryParameter("featureTypes", "POI,PointAddress,StreetAddress,StreetName,Locality")
                .build()
            val body = client.executeText(Request.Builder().url(url).build())
            val dto = json.decodeFromString(ArcgisReverseResponseDto.serializer(), body)
            val attr = dto.address ?: return@runCatching null

            val primary = listOf(
                attr.placeName,
                attr.shortLabel,
                attr.neighborhood,
                attr.district,
                attr.city,
            ).map { it.trim() }.firstOrNull { it.isNotBlank() && !it.all(Char::isDigit) }
                ?: extractTailSpot(attr.matchAddr, attr.region, attr.city, attr.district)
                ?: return@runCatching null

            val admin = buildCleanSubtitle(
                primary = primary,
                neighborhood = attr.neighborhood,
                district = attr.district,
                city = attr.city.ifBlank { attr.subregion },
                region = attr.region,
                placeAddr = attr.matchAddr,
            )
            ResolvedSpot(
                name = primary,
                adminArea = admin,
                country = attr.countryName.trim().ifBlank { null },
            )
        }.getOrNull()
    }

    private suspend fun fetchSuggestions(query: String, preferChina: Boolean): List<ArcgisSuggestionDto> =
        runCatching {
            val builder = "$BASE_URL/suggest".toHttpUrl().newBuilder()
                .addQueryParameter("f", "json")
                .addQueryParameter("text", query)
                .addQueryParameter("maxSuggestions", "6")
            if (preferChina) {
                builder.addQueryParameter("countryCode", "CHN")
            }
            val text = client.executeText(Request.Builder().url(builder.build()).build())
            json.decodeFromString(ArcgisSuggestResponseDto.serializer(), text).suggestions
        }.getOrDefault(emptyList())

    private suspend fun findCandidates(
        singleLine: String,
        magicKey: String?,
        preferChina: Boolean,
        max: Int,
        fallbackFullText: String? = null,
    ): List<GeoResult> = runCatching {
        val builder = "$BASE_URL/findAddressCandidates".toHttpUrl().newBuilder()
            .addQueryParameter("f", "json")
            .addQueryParameter("SingleLine", singleLine)
            .addQueryParameter("maxLocations", max.toString())
            .addQueryParameter("langCode", "CHI")
            .addQueryParameter(
                "outFields",
                "PlaceName,ShortLabel,LongLabel,Place_addr,Match_addr,Neighborhood,District,City,Subregion,Region,CntryName",
            )
        if (!magicKey.isNullOrBlank()) {
            builder.addQueryParameter("magicKey", magicKey)
        } else if (preferChina) {
            builder.addQueryParameter("sourceCountry", "CHN")
        }
        val body = client.executeText(Request.Builder().url(builder.build()).build())
        val dto = json.decodeFromString(ArcgisCandidatesResponseDto.serializer(), body)
        dto.candidates.mapNotNull { cand ->
            val loc = cand.location ?: return@mapNotNull null
            if (loc.y.isNaN() || loc.x.isNaN()) return@mapNotNull null
            val attr = cand.attributes
            val fullText = fallbackFullText ?: attr.matchAddr.ifBlank { cand.address }

            // 提取最具体的地点名（如「花明楼镇」「五一广场」「玉潭街道」）
            val rawSpot = attr.placeName.trim().takeIf { it.isNotBlank() }
                ?: attr.shortLabel.trim().takeIf { it.isNotBlank() }
                ?: extractTailSpot(fullText, attr.region, attr.city, attr.district)
                ?: cand.address.trim()
            val cleanName = cleanChineseHierarchicalName(rawSpot, attr.region, attr.city, attr.district)
            if (cleanName.isBlank()) return@mapNotNull null

            val subtitle = buildCleanSubtitle(
                primary = cleanName,
                neighborhood = attr.neighborhood,
                district = attr.district,
                city = attr.city.ifBlank { attr.subregion },
                region = attr.region,
                placeAddr = listOf(attr.placeAddr, attr.longLabel, fullText)
                    .firstOrNull { it.isNotBlank() }.orEmpty(),
            )
            GeoResult(
                lat = loc.y,
                lon = loc.x,
                displayName = cleanName,
                adminArea = subtitle,
                country = attr.countryName.trim().ifBlank { if (preferChina) "中国" else null },
            )
        }
    }.getOrDefault(emptyList())

    companion object {
        private const val BASE_URL = "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer"

        /**
         * 将形如「湖南省长沙市宁乡市花明楼镇」的连写全称拆解出最末端的具体地点「花明楼镇」，
         * 避免列表主标题冗长重复，上级归属统一放在副标题展示。
         */
        internal fun cleanChineseHierarchicalName(
            raw: String,
            region: String,
            city: String,
            district: String,
        ): String {
            var s = raw.trim()
            listOf("中国", region.trim(), city.trim(), district.trim())
                .filter { it.isNotBlank() }
                .forEach { prefix ->
                    if (s.length > prefix.length && s.startsWith(prefix)) {
                        s = s.removePrefix(prefix).trim()
                    }
                }
            // 若仍是「XX省XX市XX县XX镇」连写（suggest 文本未返回拆分字段时），用正则提取最末端具体地点
            val match = Regex("^(?:.+?省|.+?自治区)?(?:.+?市|.+?自治州)?(?:.+?[市区县旗])?(.{2,18})$").find(s)
            val tail = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            return if (tail.length >= 2) tail else s
        }

        private fun extractTailSpot(full: String, region: String, city: String, district: String): String? {
            val cleaned = cleanChineseHierarchicalName(full, region, city, district)
            return cleaned.takeIf { it.isNotBlank() }
        }

        /**
         * 构建清晰的中国省·市·区/县参考副标题（按「省 · 市 · 区/县 · 街道」从大到小排列）：
         * 即使接口未单独填 Region/City 字段，也会从完整地址文本中提取省/市/区补齐，避免只剩孤立地点名。
         */
        internal fun buildCleanSubtitle(
            primary: String,
            neighborhood: String,
            district: String,
            city: String,
            region: String,
            placeAddr: String,
        ): String? {
            var remaining = placeAddr.trim().removePrefix("中国").trim()
            val resolvedRegion = region.trim().ifBlank {
                Regex("([^省市区县旗州盟\\s,，·]{2,6}(?:省|自治区|特别行政区)|(?:北京|上海|天津|重庆)市)")
                    .find(remaining)?.groupValues?.getOrNull(1).orEmpty()
            }
            if (resolvedRegion.isNotBlank()) {
                remaining = remaining.replaceFirst(resolvedRegion, "").trim(' ', ',', '，', '·')
            }
            val resolvedCity = city.trim().ifBlank {
                Regex("([^省市区县旗州盟\\s,，·]{2,6}(?:市|自治州|地区|盟))")
                    .find(remaining)?.groupValues?.getOrNull(1)
                    ?.takeIf { it != resolvedRegion && it != primary }
                    .orEmpty()
            }
            if (resolvedCity.isNotBlank()) {
                remaining = remaining.replaceFirst(resolvedCity, "").trim(' ', ',', '，', '·')
            }
            val resolvedDistrict = district.trim().ifBlank {
                Regex("([^省市区县旗州盟\\s,，·]{1,6}(?:区|县|市|旗))")
                    .find(remaining)?.groupValues?.getOrNull(1)
                    ?.takeIf { it != resolvedRegion && it != resolvedCity && it != primary }
                    .orEmpty()
            }

            val parts = linkedSetOf<String>()
            fun addIfDistinct(p: String) {
                val t = p.trim()
                if (t.isNotBlank() && t != primary && !primary.contains(t)) {
                    parts += t
                }
            }
            // 按中国习惯「省 · 市 · 区/县 · 街道」从大到小排列，一眼看出属于哪个省市
            addIfDistinct(resolvedRegion)
            addIfDistinct(resolvedCity)
            addIfDistinct(resolvedDistrict)
            addIfDistinct(neighborhood)

            if (parts.isEmpty() && placeAddr.isNotBlank()) {
                val prefix = placeAddr.trim()
                    .removeSuffix(primary)
                    .removePrefix("中国")
                    .trim(' ', ',', '，', '·')
                if (prefix.isNotBlank() && prefix != primary) {
                    parts += prefix
                }
            }
            return parts.joinToString(" · ").ifBlank { null }
        }
    }
}
