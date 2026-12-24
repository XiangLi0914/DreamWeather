package io.github.xiangli0914.dreamweather.data.geo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.result.appResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class DeviceLocation(
    val lat: Double,
    val lon: Double,
    val cityName: String?,
    val adminArea: String?,
    val country: String?,
)

/**
 * 纯原生 LocationManager 定位（零 GMS 依赖），兼容无谷歌服务的类原生与国产 ROM。
 * - 优先获取高精度新鲜位置，精确解析到具体街道/镇/地标（副标题显示区县与城市）；
 * - 若用户在数据源页配置了高德 Web 服务密钥，优先调用高德逆地理编码获取最精准的街道与地点名。
 */
class SystemLocationSource(
    private val context: Context,
    private val arcgisClient: ArcgisPlaceClient? = null,
) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Result<DeviceLocation> = appResult {
        if (!hasLocationPermission()) throw AppError.PermissionDenied()

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw AppError.LocationUnavailable()

        val providers = buildList {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
            ) {
                add(0, LocationManager.FUSED_PROVIDER)
            }
        }
        if (providers.isEmpty()) throw AppError.LocationDisabled()

        // 1. 优先复用 2 分钟内且精度 <= 100m 的新鲜高精度定位；否则多源并行竞速获取精准定位
        val nowMs = System.currentTimeMillis()
        val freshLast = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { nowMs - it.time <= 2 * 60 * 1000L && it.accuracy <= 100f }
            .minByOrNull { it.accuracy }

        val loc = freshLast ?: withTimeoutOrNull(6_000L) {
            requestBestFixRace(lm, providers)
        } ?: providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?: throw AppError.LocationUnavailable()

        CnPlaceIndex.ensureLoaded(context)

        // 2. 优先使用系统原生 Geocoder（国内手机通常内置高德/腾讯逆地理编码，0.3s 秒出精确街道/小区/乡镇），
        //    不再死等国内可能被阻断的 ArcGIS（仅在系统 Geocoder 失败时限时 1.8s 尝试 ArcGIS）
        val candidates = withTimeoutOrNull(2_500L) { reverseGeocodeList(loc.latitude, loc.longitude) }.orEmpty()
        val best = candidates.firstOrNull { !it.premises.isNullOrBlank() || isMeaningfulPlace(it.featureName) }
            ?: candidates.firstOrNull()
        val sysName = best?.let(::extractSpotName)
        if (!sysName.isNullOrBlank()) {
            val sysAdmin = best.let { buildAdminSubtitle(it, sysName) }
            val enriched = CnPlaceIndex.enrichAdminArea(
                io.github.xiangli0914.dreamweather.domain.model.GeoResult(
                    lat = loc.latitude,
                    lon = loc.longitude,
                    displayName = sysName,
                    adminArea = sysAdmin,
                    country = best.countryName?.takeIf { it.isNotBlank() },
                ),
            )
            return@appResult DeviceLocation(
                lat = loc.latitude,
                lon = loc.longitude,
                cityName = enriched.displayName,
                adminArea = enriched.adminArea,
                country = enriched.country,
            )
        }

        // 3. 系统 Geocoder 无结果时，限时 1.8s 尝试 ArcGIS 逆地理编码（绝不卡死 10 秒）
        if (arcgisClient != null) {
            val spot = withTimeoutOrNull(1_800L) {
                arcgisClient.reverseGeocode(loc.latitude, loc.longitude)
            }
            if (spot != null) {
                return@appResult DeviceLocation(
                    lat = loc.latitude,
                    lon = loc.longitude,
                    cityName = spot.name,
                    adminArea = spot.adminArea,
                    country = spot.country,
                )
            }
        }

        // 4. 离线 0.2ms 兜底：按经纬度反查全国 3,577 区县索引，确保国内定位绝不退化成孤立的「当前位置」
        val nearestCn = CnPlaceIndex.findNearest(loc.latitude, loc.longitude)
        if (nearestCn != null) {
            return@appResult DeviceLocation(
                lat = loc.latitude,
                lon = loc.longitude,
                cityName = nearestCn.name,
                adminArea = nearestCn.geo.adminArea,
                country = "中国",
            )
        }

        DeviceLocation(
            lat = loc.latitude,
            lon = loc.longitude,
            cityName = null,
            adminArea = null,
            country = null,
        )
    }

    /** 并行向所有可用定位源发起单次定位，谁先返回有效定位立即采用并取消其余。 */
    @SuppressLint("MissingPermission")
    private suspend fun requestBestFixRace(lm: LocationManager, providers: List<String>): Location? =
        coroutineScope {
            if (providers.size == 1) return@coroutineScope requestSingleFix(lm, providers.first())
            val jobs = providers.map { p -> async { requestSingleFix(lm, p) } }
            val remaining = jobs.toMutableList()
            var result: Location? = null
            while (remaining.isNotEmpty() && result == null) {
                val (winner, loc) = select {
                    remaining.forEach { d ->
                        d.onAwait { value -> d to value }
                    }
                }
                remaining.remove(winner)
                if (loc != null) result = loc
            }
            remaining.forEach { it.cancel() }
            result
        }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                lm.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }
                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(p: String?, s: Int, extras: android.os.Bundle?) = Unit
                    override fun onProviderEnabled(p: String) = Unit
                    override fun onProviderDisabled(p: String) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(null)
                    }
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }

    private suspend fun reverseGeocodeList(lat: Double, lon: Double): List<Address> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        runCatching {
            val geocoder = Geocoder(context, Locale.SIMPLIFIED_CHINESE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(4_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 5) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 5).orEmpty()
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        internal fun isMeaningfulPlace(raw: String?): Boolean {
            val s = raw?.trim() ?: return false
            if (s.isBlank() || s.length > 24) return false
            if (s.all { it.isDigit() || it == '-' || it == '号' || it == ' ' }) return false
            return true
        }

        /**
         * 从 Android Address 提取最精准的「地点级」名称（优先级：建筑/小区 premises > 具体地标 featureName
         * > 剥离省市区后的具体街道/地点 > 街道/路 thoroughfare > 区/县 subLocality > 市 locality）。
         */
        internal fun extractSpotName(addr: Address): String? {
            val premises = addr.premises?.trim()?.takeIf(::isMeaningfulPlace)
            val feature = addr.featureName?.trim()?.takeIf(::isMeaningfulPlace)
            val street = addr.thoroughfare?.trim()?.takeIf { it.isNotBlank() }
            val district = addr.subLocality?.trim()?.takeIf { it.isNotBlank() }
            val city = addr.locality?.trim()?.takeIf { it.isNotBlank() }
            val province = addr.adminArea?.trim()?.takeIf { it.isNotBlank() }

            if (premises != null) return premises
            if (feature != null && feature != city && feature != province && feature != addr.countryName) {
                return feature
            }

            // 尝试从完整地址行剥离「中国/省/市/区县」前缀，提取精确到镇/街道/具体地点的尾段
            val fullLine = addr.getAddressLine(0)?.trim().orEmpty()
            if (fullLine.isNotBlank()) {
                var tail = fullLine
                listOfNotNull(addr.countryName, province, city, district).forEach { prefix ->
                    if (prefix.isNotBlank() && tail.startsWith(prefix)) {
                        tail = tail.removePrefix(prefix).trimStart(' ', ',', '，', '·')
                    }
                }
                if (tail.length in 2..20 && tail != district && tail != city) {
                    return tail
                }
            }

            return street ?: district ?: city ?: province
        }

        internal fun buildAdminSubtitle(addr: Address, primary: String?): String? {
            val province = addr.adminArea?.trim()?.takeIf { it.isNotBlank() }
            val city = addr.locality?.trim()?.takeIf { it.isNotBlank() }
            val district = addr.subLocality?.trim()?.takeIf { it.isNotBlank() }
            val parts = linkedSetOf<String>().apply {
                if (province != null && province != primary && primary?.contains(province) != true) add(province)
                if (city != null && city != primary && primary?.contains(city) != true) add(city)
                if (district != null && district != primary && primary?.contains(district) != true) add(district)
            }
            if (parts.isEmpty()) {
                val fullLine = addr.getAddressLine(0)?.trim().orEmpty()
                if (fullLine.isNotBlank()) {
                    val cleaned = fullLine
                        .let { if (!primary.isNullOrBlank()) it.replace(primary, "") else it }
                        .let { s -> addr.countryName?.takeIf { it.isNotBlank() }?.let { s.replace(it, "") } ?: s }
                        .trim(' ', ',', '，', '·', '-')
                    if (cleaned.isNotBlank() && cleaned != primary) {
                        parts += cleaned
                    }
                }
            }
            return parts.joinToString(" · ").ifBlank { null }
        }
    }
}
