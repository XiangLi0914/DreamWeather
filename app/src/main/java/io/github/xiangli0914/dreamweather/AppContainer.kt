package io.github.xiangli0914.dreamweather

import android.content.Context
import io.github.xiangli0914.dreamweather.data.geo.ArcgisPlaceClient
import io.github.xiangli0914.dreamweather.data.geo.OpenMeteoGeocodingProvider
import io.github.xiangli0914.dreamweather.data.geo.SystemLocationSource
import io.github.xiangli0914.dreamweather.data.local.DwDatabaseHelper
import io.github.xiangli0914.dreamweather.data.local.SqliteLocationDao
import io.github.xiangli0914.dreamweather.data.local.SqliteWeatherCacheStore
import io.github.xiangli0914.dreamweather.data.map.WeatherMapLoader
import io.github.xiangli0914.dreamweather.data.network.HttpClientFactory
import io.github.xiangli0914.dreamweather.data.prefs.PrefsSettingsRepository
import io.github.xiangli0914.dreamweather.data.provider.caiyun.CaiyunProvider
import io.github.xiangli0914.dreamweather.data.provider.cma.CmaProvider
import io.github.xiangli0914.dreamweather.data.provider.metno.MetNoProvider
import io.github.xiangli0914.dreamweather.data.provider.openmeteo.OpenMeteoProvider
import io.github.xiangli0914.dreamweather.data.provider.openweather.OpenWeatherProvider
import io.github.xiangli0914.dreamweather.data.provider.qweather.QWeatherProvider
import io.github.xiangli0914.dreamweather.data.provider.weatherapi.WeatherApiProvider
import io.github.xiangli0914.dreamweather.data.repository.LocationRepositoryImpl
import io.github.xiangli0914.dreamweather.data.repository.WeatherRepositoryImpl
import io.github.xiangli0914.dreamweather.data.security.CredentialStore
import io.github.xiangli0914.dreamweather.data.security.KeystoreCredentialStore
import io.github.xiangli0914.dreamweather.data.update.UpdateChecker
import io.github.xiangli0914.dreamweather.domain.provider.LocationSearchProvider
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import io.github.xiangli0914.dreamweather.domain.repository.LocationRepository
import io.github.xiangli0914.dreamweather.domain.repository.SettingsRepository
import io.github.xiangli0914.dreamweather.domain.repository.WeatherRepository
import okhttp3.OkHttpClient

/** 手写依赖注入容器（零反射、无注解处理器开销）。 */
class AppContainer(private val appContext: Context) {
    val json = HttpClientFactory.json
    val httpClient: OkHttpClient by lazy { HttpClientFactory.create(cacheDir = appContext.cacheDir) }

    private val dbHelper by lazy { DwDatabaseHelper(appContext) }
    val cacheStore by lazy { SqliteWeatherCacheStore(dbHelper, json) }
    private val locationDao by lazy { SqliteLocationDao(dbHelper) }

    val credentialStore: CredentialStore by lazy {
        KeystoreCredentialStore(appContext)
    }

    val providers: Map<String, WeatherProvider> by lazy {
        val openMeteo = OpenMeteoProvider(httpClient, json)
        val ecmwf = OpenMeteoProvider(
            client = httpClient,
            json = json,
            id = OpenMeteoProvider.ID_ECMWF,
            displayName = "ECMWF (欧洲气象中心)",
            attribution = "ECMWF IFS · Open-Meteo (CC BY 4.0)",
            attributionUrl = "https://www.ecmwf.int/",
            modelParam = "ecmwf_ifs025",
        )
        val dwdIcon = OpenMeteoProvider(
            client = httpClient,
            json = json,
            id = OpenMeteoProvider.ID_DWD_ICON,
            displayName = "DWD ICON (德国气象局)",
            attribution = "Deutscher Wetterdienst · Open-Meteo (CC BY 4.0)",
            attributionUrl = "https://www.dwd.de/",
            modelParam = "icon_seamless",
        )
        val noaaGfs = OpenMeteoProvider(
            client = httpClient,
            json = json,
            id = OpenMeteoProvider.ID_NOAA_GFS,
            displayName = "NOAA GFS (美国气象局)",
            attribution = "NOAA GFS · Open-Meteo (CC BY 4.0)",
            attributionUrl = "https://www.noaa.gov/",
            modelParam = "gfs_seamless",
        )
        val list = listOf(
            CmaProvider(httpClient, json, openMeteo),
            openMeteo,
            ecmwf,
            dwdIcon,
            noaaGfs,
            MetNoProvider(httpClient, json),
            QWeatherProvider(httpClient, json),
            OpenWeatherProvider(httpClient, json),
            WeatherApiProvider(httpClient, json),
            CaiyunProvider(httpClient, json),
        )
        list.associateBy { it.id }
    }

    val arcgisPlaceClient: ArcgisPlaceClient by lazy {
        ArcgisPlaceClient(httpClient, json)
    }

    val locationSearchProvider: LocationSearchProvider by lazy {
        OpenMeteoGeocodingProvider(httpClient, json, appContext, arcgisPlaceClient)
    }

    val systemLocationSource: SystemLocationSource by lazy {
        SystemLocationSource(appContext, arcgisPlaceClient)
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepositoryImpl(providers, cacheStore, credentialStore)
    }

    val locationRepository: LocationRepository by lazy {
        LocationRepositoryImpl(locationDao, cacheStore)
    }

    val settingsRepository: SettingsRepository by lazy {
        PrefsSettingsRepository(appContext)
    }

    val updateChecker: UpdateChecker by lazy {
        UpdateChecker(httpClient, json)
    }

    val weatherMapLoader: WeatherMapLoader by lazy {
        WeatherMapLoader(httpClient)
    }

    /** 统计本地总缓存字节数（天气快照 + HTTP 磁盘缓存，总上限 8 MB）。 */
    suspend fun totalCacheBytes(): Long {
        val dbBytes = cacheStore.sizeBytes()
        val httpBytes = runCatching { httpClient.cache?.size() ?: 0L }.getOrDefault(0L)
        return dbBytes + httpBytes
    }

    /** 一键清空全部本地缓存。 */
    suspend fun clearAllCache() {
        cacheStore.clearAll()
        weatherMapLoader.clearMemoryCache()
        runCatching { httpClient.cache?.evictAll() }
    }
}
