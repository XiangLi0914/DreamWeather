package io.github.xiangli0914.dreamweather.data.repository

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.data.local.SqliteLocationDao
import io.github.xiangli0914.dreamweather.data.local.WeatherCacheStore
import io.github.xiangli0914.dreamweather.data.security.CredentialStore
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import io.github.xiangli0914.dreamweather.domain.repository.CachedWeather
import io.github.xiangli0914.dreamweather.domain.repository.LocationRepository
import io.github.xiangli0914.dreamweather.domain.repository.WeatherLoadResult
import io.github.xiangli0914.dreamweather.domain.repository.WeatherRepository
import kotlinx.coroutines.flow.Flow

class WeatherRepositoryImpl(
    private val providers: Map<String, WeatherProvider>,
    private val cache: WeatherCacheStore,
    private val credentialStore: CredentialStore? = null,
    private val clock: () -> Long = TimeFormat::nowEpochSec,
) : WeatherRepository {

    override suspend fun cached(locationId: String, sourceId: String): CachedWeather? =
        cache.get(locationId, sourceId)

    override suspend fun load(
        location: SavedLocation,
        sourceId: String,
        force: Boolean,
    ): WeatherLoadResult {
        val provider = providers[sourceId]
            ?: return WeatherLoadResult(null, fromCache = false, error = AppError.ProviderNotFound(sourceId))

        val now = clock()
        val cached = cache.get(location.id, sourceId)

        // 1. 非强制刷新且缓存未过期 -> 直接命中缓存
        if (!force && cached != null && now < cached.expiresAtEpochSec) {
            return WeatherLoadResult(cached.snapshot, fromCache = true, error = null)
        }

        // 2. 强制刷新但处于源硬性节流期内 -> 尊重服务方缓存条款（如 MET Norway）
        if (force && cached != null && (now - cached.fetchedAtEpochSec) < provider.capabilities.minRefreshIntervalSec) {
            return WeatherLoadResult(cached.snapshot, fromCache = true, error = null)
        }

        // 3. 发起端侧直连请求（BYOK 源自动从 Keystore 加密存储读取本地凭证）
        val creds = if (provider.capabilities.requiresApiKey) {
            credentialStore?.get(sourceId)
                ?: return WeatherLoadResult(cached?.snapshot, fromCache = cached != null, error = AppError.MissingCredentials(sourceId))
        } else null
        val fetched = provider.fetchWeather(location.lat, location.lon, creds)
        return fetched.fold(
            onSuccess = { snapshot ->
                val expiresAt = snapshot.fetchedAtEpochSec + provider.capabilities.cacheTtlSec
                cache.put(location.id, sourceId, snapshot, expiresAt)
                WeatherLoadResult(snapshot, fromCache = false, error = null)
            },
            onFailure = { err ->
                val appErr = AppError.from(err)
                if (cached != null) {
                    // 失败回退旧缓存，并携带错误提示
                    WeatherLoadResult(cached.snapshot, fromCache = true, error = appErr)
                } else {
                    WeatherLoadResult(null, fromCache = false, error = appErr)
                }
            },
        )
    }
}

class LocationRepositoryImpl(
    private val dao: SqliteLocationDao,
    private val cache: WeatherCacheStore,
) : LocationRepository {

    override val locations: Flow<List<SavedLocation>> = dao.locations

    override suspend fun add(geo: GeoResult): SavedLocation {
        val id = SavedLocation.idFor(geo.lat, geo.lon)
        val existing = dao.currentList().firstOrNull { it.id == id }
        if (existing != null) return existing
        val nextOrder = (dao.currentList().maxOfOrNull { it.sortOrder } ?: -1) + 1
        val loc = SavedLocation(
            id = id,
            name = geo.displayName,
            adminArea = geo.adminArea,
            country = geo.country,
            lat = geo.lat,
            lon = geo.lon,
            isCurrentGps = false,
            sortOrder = nextOrder,
        )
        dao.upsert(loc)
        return loc
    }

    override suspend fun upsertGps(
        lat: Double,
        lon: Double,
        name: String,
        adminArea: String?,
        country: String?,
    ): SavedLocation {
        val loc = SavedLocation(
            id = SavedLocation.GPS_ID,
            name = name,
            adminArea = adminArea,
            country = country,
            lat = lat,
            lon = lon,
            isCurrentGps = true,
            sortOrder = -1,
        )
        dao.upsert(loc)
        return loc
    }

    override suspend fun remove(id: String) {
        dao.delete(id)
        cache.deleteForLocation(id)
    }

    override suspend fun move(id: String, delta: Int) {
        val nonGps = dao.currentList().filterNot { it.isCurrentGps }.toMutableList()
        val index = nonGps.indexOfFirst { it.id == id }
        if (index == -1) return
        val target = (index + delta).coerceIn(0, nonGps.lastIndex)
        if (target == index) return
        val item = nonGps.removeAt(index)
        nonGps.add(target, item)
        dao.updateOrders(nonGps)
    }

    override suspend fun togglePinOnDock(id: String) {
        val all = dao.currentList()
        val target = all.firstOrNull { it.id == id } ?: return
        if (target.isCurrentGps) return
        if (target.pinnedOnDock) {
            dao.setPinned(id, false)
            return
        }
        val hasGps = all.any { it.isCurrentGps }
        val maxPinned = if (hasGps) 2 else 3
        val currentPinned = all.filter { !it.isCurrentGps && it.pinnedOnDock }
        if (currentPinned.size >= maxPinned) {
            // 超过上限时自动替换最早钉选的一项，保证交互顺畅
            dao.setPinned(currentPinned.first().id, false)
        }
        dao.setPinned(id, true)
    }
}
