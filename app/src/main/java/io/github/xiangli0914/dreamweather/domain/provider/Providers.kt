package io.github.xiangli0914.dreamweather.domain.provider

import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot

data class ProviderCapabilities(
    val hasMinutelyRain: Boolean,
    val hasAirQuality: Boolean,
    val hasAlerts: Boolean,
    val maxForecastDays: Int,
    val requiresApiKey: Boolean,
    /** 缓存有效期：未过期时自动加载直接命中缓存，不发请求。 */
    val cacheTtlSec: Long,
    /** 硬性节流：即使用户手动刷新，距上次成功请求不足该时长也直接使用缓存。 */
    val minRefreshIntervalSec: Long,
)

/** 统一承载各源凭证（阶段 3 使用）。私钥类凭证只保存 Keystore 引用，不以明文流转。 */
sealed interface ProviderCredentials {
    data class ApiKey(val key: String) : ProviderCredentials
    data class HostAndKey(val host: String, val key: String) : ProviderCredentials
    data class Ed25519Jwt(
        val host: String,
        val projectId: String,
        val keyId: String,
        val privateKeyRef: String,
    ) : ProviderCredentials
}

interface WeatherProvider {
    val id: String
    val displayName: String
    val capabilities: ProviderCapabilities
    val attribution: String
    val attributionUrl: String

    suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        credentials: ProviderCredentials? = null,
    ): Result<WeatherSnapshot>
}

interface LocationSearchProvider {
    suspend fun search(query: String, language: String): Result<List<GeoResult>>
}
