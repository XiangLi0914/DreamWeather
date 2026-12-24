package io.github.xiangli0914.dreamweather.data.provider.metno

import io.github.xiangli0914.dreamweather.core.result.appResult
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.data.network.executeText
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/**
 * MET Norway (Yr.no) Locationforecast 2.0 免 Key 天气源。
 * 合规要点：
 * - 全局 OkHttp 拦截器已注入 `DreamWeather/<version> (<联系邮箱; GitHub 仓库>)` User-Agent；
 * - 经纬度截断至 4 位小数；
 * - 同一位置严格本地缓存至少 3 小时（遵守 2026-11 修订条款中北欧以外地区的节流要求）；
 * - 界面保留 CC BY 4.0 数据署名。
 */
class MetNoProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherProvider {

    override val id: String = ID
    override val displayName: String = "MET Norway"
    override val attribution: String = "挪威气象局 MET Norway（开放气象数据，CC BY 4.0）"
    override val attributionUrl: String = "https://www.met.no/"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        hasMinutelyRain = false,
        hasAirQuality = false,
        hasAlerts = false,
        maxForecastDays = 9,
        requiresApiKey = false,
        cacheTtlSec = THREE_HOURS_SEC,
        minRefreshIntervalSec = THREE_HOURS_SEC,
    )

    override suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials?,
    ): Result<WeatherSnapshot> = appResult {
        val url = "https://api.met.no/weatherapi/locationforecast/2.0/compact".toHttpUrl().newBuilder()
            .addQueryParameter("lat", String.format(Locale.US, "%.4f", lat))
            .addQueryParameter("lon", String.format(Locale.US, "%.4f", lon))
            .build()
        val text = client.executeText(Request.Builder().url(url).build())
        val dto = json.decodeFromString(MetNoResponseDto.serializer(), text)
        MetNoMapper.map(dto = dto, lat = lat, lon = lon, fetchedAtEpochSec = clock(), sourceId = id)
    }

    companion object {
        const val ID = "met-no"
        const val THREE_HOURS_SEC = 3 * 3600L
    }
}
