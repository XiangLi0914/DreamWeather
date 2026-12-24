package io.github.xiangli0914.dreamweather.data.geo

import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
internal data class CnWeatherSearchItemDto(
    val ref: String = "",
)

/**
 * 国内直连免 Key 乡镇/区县/景点极速地点搜索客户端（中国天气网公开搜索接口，实测 ~0.35s）。
 * 支持自动去除「市/县/区/镇/乡/街道」后缀二次检索（如搜「宁乡市」自动查「宁乡」、搜「玉潭街道」自动查「玉潭」），
 * 并通过前 9 位区域码在 [CnPlaceIndex] 中零延迟映射父区县经纬度与完整「省 · 市 · 区县」层级。
 */
class CnWeatherPlaceClient(
    private val client: OkHttpClient,
    private val json: Json,
) {
    suspend fun searchPlaces(query: String, limit: Int = 14): List<GeoResult> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        val terms = buildSearchTerms(trimmed)
        val combined = mutableListOf<GeoResult>()
        val seen = HashSet<String>()

        for (term in terms) {
            val hits = queryOnce(term, limit)
            for (h in hits) {
                val key = "${h.displayName}|${h.adminArea}"
                if (seen.add(key)) {
                    combined += h
                }
            }
            if (combined.size >= 6) break
        }
        return combined.take(limit)
    }

    internal fun buildSearchTerms(trimmed: String): List<String> = buildList {
        add(trimmed)
        val stripped = OpenMeteoGeocodingProvider.stripAdminSuffix(trimmed)
        if (stripped.length >= 2 && stripped != trimmed) add(stripped)

        // 支持「长沙 宁乡」「湖南 花明楼镇」这种空格分段写法，取最后一段具体镇/区名
        val lastToken = trimmed.split(' ', '　', ',', '，').lastOrNull()?.trim().orEmpty()
        if (lastToken.length >= 2 && lastToken != trimmed) {
            add(lastToken)
            val lastStripped = OpenMeteoGeocodingProvider.stripAdminSuffix(lastToken)
            if (lastStripped.length >= 2 && lastStripped != lastToken) add(lastStripped)
        }
    }.distinct()

    private suspend fun queryOnce(term: String, limit: Int): List<GeoResult> {
        val url = "https://toy1.weather.com.cn/search".toHttpUrl().newBuilder()
            .addQueryParameter("cityname", term)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "https://www.weather.com.cn/")
            .build()
        val raw = runCatching { client.executeText(req) }.getOrNull().orEmpty().trim()
        return parseResponse(raw, limit)
    }

    internal fun parseResponse(raw: String, limit: Int = 14): List<GeoResult> {
        if (raw.length < 4) return emptyList()
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        val arrayJson = raw.substring(start, end + 1)
        val items = runCatching {
            json.decodeFromString(ListSerializer(CnWeatherSearchItemDto.serializer()), arrayJson)
        }.getOrDefault(emptyList())

        val results = mutableListOf<GeoResult>()
        val seenKeys = HashSet<String>()
        for (item in items) {
            val parts = item.ref.split('~')
            if (parts.size < 10) continue
            val code = parts[0].trim()
            val name = parts[2].trim()
            val parent = parts[4].trim()
            val provinceRaw = parts[9].trim()
            if (code.length < 9 || name.isBlank()) continue

            val id9 = code.take(9)
            val countyEntry = CnPlaceIndex.findById(id9) ?: continue

            val adminParts = mutableListOf<String>()
            val prov = countyEntry.adm1.ifBlank { provinceRaw.removeSuffix("景点") }
            if (prov.isNotBlank() && prov != name) adminParts += prov
            if (countyEntry.adm2.isNotBlank() && countyEntry.adm2 != prov && countyEntry.adm2 != name) {
                adminParts += countyEntry.adm2
            }
            val countyName = countyEntry.name.ifBlank { parent }
            if (countyName.isNotBlank() && countyName != name &&
                countyName != OpenMeteoGeocodingProvider.stripAdminSuffix(countyEntry.adm2)
            ) {
                adminParts += countyName
            }
            val adminArea = adminParts.joinToString(" · ").ifBlank { countyEntry.geo.adminArea }
            val key = "$name|$adminArea"
            if (!seenKeys.add(key)) continue

            results += GeoResult(
                lat = countyEntry.lat,
                lon = countyEntry.lon,
                displayName = name,
                adminArea = adminArea,
                country = "中国",
            )
            if (results.size >= limit) break
        }
        return results
    }
}
