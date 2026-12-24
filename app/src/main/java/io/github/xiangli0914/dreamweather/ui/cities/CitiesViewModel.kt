package io.github.xiangli0914.dreamweather.ui.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.data.geo.LocalCitySuggestions
import io.github.xiangli0914.dreamweather.data.geo.SystemLocationSource
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.provider.LocationSearchProvider
import io.github.xiangli0914.dreamweather.domain.repository.LocationRepository
import io.github.xiangli0914.dreamweather.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class CitiesUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val isLocating: Boolean = false,
    val searchResults: List<GeoResult> = emptyList(),
    val savedLocations: List<SavedLocation> = emptyList(),
    val selectedLocationId: String? = null,
    val error: AppError? = null,
)

class CitiesViewModel(
    private val searchProvider: LocationSearchProvider,
    private val locationRepo: LocationRepository,
    private val settingsRepo: SettingsRepository,
    private val locationSource: SystemLocationSource,
) : ViewModel() {

    private data class LocalState(
        val query: String = "",
        val isSearching: Boolean = false,
        val isLocating: Boolean = false,
        val results: List<GeoResult> = emptyList(),
        val error: AppError? = null,
    )

    private val local = MutableStateFlow(LocalState())
    private var searchJob: Job? = null

    init {
        // 提前静默预热地点搜索 HTTP/2 连接池，打字时 170ms 内秒出结果
        viewModelScope.launch {
            (searchProvider as? io.github.xiangli0914.dreamweather.data.geo.OpenMeteoGeocodingProvider)?.warmup()
        }
    }

    val uiState: StateFlow<CitiesUiState> = combine(
        local,
        locationRepo.locations,
        settingsRepo.settings,
    ) { loc, saved, settings ->
        CitiesUiState(
            query = loc.query,
            isSearching = loc.isSearching,
            isLocating = loc.isLocating,
            searchResults = loc.results,
            savedLocations = saved,
            selectedLocationId = settings.selectedLocationId,
            error = loc.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CitiesUiState())

    fun onQueryChange(q: String) {
        val trimmed = q.trim()
        searchJob?.cancel()
        if (trimmed.isEmpty()) {
            local.value = local.value.copy(query = q, isSearching = false, results = emptyList(), error = null)
            return
        }
        // 1. 0ms 本地全量 3,577+ 省/市/区/县即时联想（支持单字/拼音/首字母/省+县组合/英文）
        val instant = LocalCitySuggestions.suggest(trimmed)
        local.value = local.value.copy(query = q, results = instant, error = null)

        // 2. 80ms 短防抖后发起渐进式在线精准地点搜索：国内乡镇 ~0.35s 先上屏，街道/小区随后静默合并
        if (trimmed.length < 2) {
            local.value = local.value.copy(isSearching = false)
            return
        }
        searchJob = viewModelScope.launch {
            local.value = local.value.copy(isSearching = instant.isEmpty())
            delay(80)
            val lang = Locale.getDefault().language
            val geoProvider = searchProvider as? io.github.xiangli0914.dreamweather.data.geo.OpenMeteoGeocodingProvider
            if (geoProvider != null) {
                try {
                    val remote = geoProvider.searchProgressive(trimmed, lang) { partial ->
                        if (local.value.query.trim() == trimmed) {
                            val partialMerged = LocalCitySuggestions.merge(instant, partial)
                            local.value = local.value.copy(
                                isSearching = false,
                                results = partialMerged,
                                error = null,
                            )
                        }
                    }
                    if (local.value.query.trim() == trimmed) {
                        val merged = LocalCitySuggestions.merge(instant, remote)
                        local.value = local.value.copy(isSearching = false, results = merged, error = null)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    if (local.value.query.trim() == trimmed) {
                        local.value = local.value.copy(
                            isSearching = false,
                            error = if (instant.isEmpty()) AppError.from(err) else null,
                        )
                    }
                }
            } else {
                searchProvider.search(trimmed, lang).fold(
                    onSuccess = { remote ->
                        val merged = LocalCitySuggestions.merge(instant, remote)
                        local.value = local.value.copy(isSearching = false, results = merged, error = null)
                    },
                    onFailure = { err ->
                        local.value = local.value.copy(
                            isSearching = false,
                            error = if (instant.isEmpty()) AppError.from(err) else null,
                        )
                    },
                )
            }
        }
    }

    fun hasLocationPermission(): Boolean = locationSource.hasLocationPermission()

    fun onPermissionDenied() {
        local.value = local.value.copy(isLocating = false, error = AppError.PermissionDenied())
    }

    fun locateAndSelect(fallbackName: String, onDone: () -> Unit) {
        viewModelScope.launch {
            local.value = local.value.copy(isLocating = true, error = null)
            locationSource.getCurrentLocation().fold(
                onSuccess = { dev ->
                    val saved = locationRepo.upsertGps(
                        lat = dev.lat,
                        lon = dev.lon,
                        name = dev.cityName ?: fallbackName,
                        adminArea = dev.adminArea,
                        country = dev.country,
                    )
                    settingsRepo.update { it.copy(selectedLocationId = saved.id) }
                    local.value = local.value.copy(isLocating = false)
                    onDone()
                },
                onFailure = { err ->
                    local.value = local.value.copy(isLocating = false, error = AppError.from(err))
                },
            )
        }
    }

    fun addAndSelect(geo: GeoResult, onDone: () -> Unit) {
        viewModelScope.launch {
            val saved = locationRepo.add(geo)
            settingsRepo.update { it.copy(selectedLocationId = saved.id) }
            local.value = LocalState()
            onDone()
        }
    }

    fun select(id: String, onDone: () -> Unit) {
        settingsRepo.update { it.copy(selectedLocationId = id) }
        onDone()
    }

    fun remove(id: String) {
        viewModelScope.launch {
            locationRepo.remove(id)
            if (settingsRepo.settings.value.selectedLocationId == id) {
                settingsRepo.update { it.copy(selectedLocationId = null) }
            }
        }
    }

    fun move(id: String, delta: Int) {
        viewModelScope.launch {
            locationRepo.move(id, delta)
        }
    }

    fun togglePinOnDock(id: String) {
        viewModelScope.launch {
            locationRepo.togglePinOnDock(id)
        }
    }

    companion object {
        fun factory(
            searchProvider: LocationSearchProvider,
            locationRepo: LocationRepository,
            settingsRepo: SettingsRepository,
            locationSource: SystemLocationSource,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                CitiesViewModel(searchProvider, locationRepo, settingsRepo, locationSource) as T
        }
    }
}
