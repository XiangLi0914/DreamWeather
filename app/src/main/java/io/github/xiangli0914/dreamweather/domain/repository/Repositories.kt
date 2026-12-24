package io.github.xiangli0914.dreamweather.domain.repository

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class CachedWeather(
    val snapshot: WeatherSnapshot,
    val fetchedAtEpochSec: Long,
    val expiresAtEpochSec: Long,
)

/**
 * 加载结果：
 * - snapshot != null && error == null：新数据或有效缓存
 * - snapshot != null && error != null：请求失败，回退到旧缓存
 * - snapshot == null：无可用数据
 */
data class WeatherLoadResult(
    val snapshot: WeatherSnapshot?,
    val fromCache: Boolean,
    val error: AppError?,
)

interface WeatherRepository {
    suspend fun cached(locationId: String, sourceId: String): CachedWeather?
    suspend fun load(location: SavedLocation, sourceId: String, force: Boolean): WeatherLoadResult
}

interface LocationRepository {
    val locations: Flow<List<SavedLocation>>
    suspend fun add(geo: GeoResult): SavedLocation
    suspend fun upsertGps(lat: Double, lon: Double, name: String, adminArea: String?, country: String?): SavedLocation
    suspend fun remove(id: String)
    suspend fun move(id: String, delta: Int)
    suspend fun togglePinOnDock(id: String)
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun update(transform: (AppSettings) -> AppSettings)
}
