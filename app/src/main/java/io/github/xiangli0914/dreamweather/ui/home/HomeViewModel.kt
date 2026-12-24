package io.github.xiangli0914.dreamweather.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.xiangli0914.dreamweather.BuildConfig
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.data.geo.SystemLocationSource
import io.github.xiangli0914.dreamweather.data.update.AppUpdateInfo
import io.github.xiangli0914.dreamweather.data.update.UpdateChecker
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import io.github.xiangli0914.dreamweather.domain.repository.LocationRepository
import io.github.xiangli0914.dreamweather.domain.repository.SettingsRepository
import io.github.xiangli0914.dreamweather.domain.repository.WeatherRepository
import io.github.xiangli0914.dreamweather.ui.sources.SourceItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val weatherRepo: WeatherRepository,
    private val locationRepo: LocationRepository,
    private val settingsRepo: SettingsRepository,
    private val providers: Map<String, WeatherProvider>,
    private val updateChecker: UpdateChecker,
    private val locationSource: SystemLocationSource,
) : ViewModel() {

    private data class LoadState(
        val snapshot: WeatherSnapshot? = null,
        val fromCache: Boolean = false,
        val isRefreshing: Boolean = false,
        val error: AppError? = null,
    )

    private val loadState = MutableStateFlow(LoadState())
    private val updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    private var fetchJob: Job? = null

    val uiState: StateFlow<HomeUiState> = combine(
        locationRepo.locations,
        settingsRepo.settings,
        loadState,
        updateInfo,
    ) { locations, settings, load, update ->
        val active = locations.firstOrNull { it.id == settings.selectedLocationId }
            ?: locations.firstOrNull()
        val provider = providers[settings.selectedSourceId] ?: providers.values.firstOrNull()
        val display = if (active != null && load.snapshot != null) {
            WeatherDisplayMapper.map(
                snapshot = load.snapshot,
                units = settings.units,
                capabilities = provider?.capabilities,
                lat = active.lat,
                lon = active.lon,
            )
        } else {
            null
        }
        HomeUiState(
            locations = locations,
            // 定位城市排首位，其余所有已添加城市依次排在右侧，支持在 Dock 栏横向滑动选择全部城市
            dockLocations = locations.sortedWith(compareByDescending<SavedLocation> { it.isCurrentGps }.thenBy { it.sortOrder }),
            activeLocation = active,
            selectedSourceId = provider?.id.orEmpty(),
            sourceName = provider?.displayName.orEmpty(),
            attribution = provider?.attribution.orEmpty(),
            availableSources = providers.values.map { p ->
                SourceItem(p.id, p.displayName, p.attribution, p.attributionUrl, p.capabilities)
            },
            availableUpdate = update,
            cardOrder = settings.cardOrder,
            hiddenCards = settings.hiddenCards,
            isRefreshing = load.isRefreshing,
            fromCache = load.fromCache,
            error = load.error,
            display = display,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        // 启动时静默检查 GitHub Releases 最新版本
        viewModelScope.launch {
            updateInfo.value = updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
        }

        // 监听当前选中城市或数据源的变化，自动展示缓存并按 TTL 刷新
        viewModelScope.launch {
            combine(locationRepo.locations, settingsRepo.settings) { locations, settings ->
                val active = locations.firstOrNull { it.id == settings.selectedLocationId }
                    ?: locations.firstOrNull()
                active to settings.selectedSourceId
            }.distinctUntilChanged().collect { (location, sourceId) ->
                if (location == null) {
                    fetchJob?.cancel()
                    loadState.value = LoadState()
                } else {
                    loadWeather(location, sourceId, force = false)
                }
            }
        }
    }

    fun refresh() {
        val loc = uiState.value.activeLocation ?: return
        val sourceId = settingsRepo.settings.value.selectedSourceId
        if (loc.isCurrentGps && locationSource.hasLocationPermission()) {
            // 下拉刷新定位城市时，顺手重新获取最新精准地点名与坐标
            viewModelScope.launch {
                val updatedLoc = locationSource.getCurrentLocation().getOrNull()?.let { dev ->
                    locationRepo.upsertGps(
                        lat = dev.lat,
                        lon = dev.lon,
                        name = dev.cityName ?: loc.name,
                        adminArea = dev.adminArea,
                        country = dev.country,
                    )
                } ?: loc
                loadWeather(updatedLoc, sourceId, force = true)
            }
        } else {
            loadWeather(loc, sourceId, force = true)
        }
    }

    fun selectLocation(locationId: String) {
        settingsRepo.update { it.copy(selectedLocationId = locationId) }
    }

    fun selectSource(sourceId: String) {
        if (providers.containsKey(sourceId)) {
            settingsRepo.update { it.copy(selectedSourceId = sourceId) }
        }
    }

    fun dismissUpdate() {
        updateInfo.value = null
    }

    private fun loadWeather(location: SavedLocation, sourceId: String, force: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            // 先立即读取本地缓存展示，减少白屏等待
            val cached = weatherRepo.cached(location.id, sourceId)
            loadState.value = LoadState(
                snapshot = cached?.snapshot,
                fromCache = cached != null,
                isRefreshing = true,
                error = null,
            )
            val res = weatherRepo.load(location, sourceId, force = force)
            loadState.value = LoadState(
                snapshot = res.snapshot,
                fromCache = res.fromCache,
                isRefreshing = false,
                error = res.error,
            )
        }
    }

    companion object {
        fun factory(
            weatherRepo: WeatherRepository,
            locationRepo: LocationRepository,
            settingsRepo: SettingsRepository,
            providers: Map<String, WeatherProvider>,
            updateChecker: UpdateChecker,
            locationSource: SystemLocationSource,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(
                    weatherRepo,
                    locationRepo,
                    settingsRepo,
                    providers,
                    updateChecker,
                    locationSource,
                ) as T
        }
    }
}
