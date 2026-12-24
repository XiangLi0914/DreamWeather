package io.github.xiangli0914.dreamweather.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.xiangli0914.dreamweather.AppContainer
import io.github.xiangli0914.dreamweather.DreamWeatherApp
import io.github.xiangli0914.dreamweather.data.alerts.WeatherAlertScheduler
import androidx.compose.ui.platform.LocalContext
import io.github.xiangli0914.dreamweather.ui.cities.CitiesScreen
import io.github.xiangli0914.dreamweather.ui.cities.CitiesViewModel
import io.github.xiangli0914.dreamweather.ui.home.HomeScreen
import io.github.xiangli0914.dreamweather.ui.home.HomeViewModel
import io.github.xiangli0914.dreamweather.ui.home.isDarkWeatherBackdrop
import io.github.xiangli0914.dreamweather.ui.map.WeatherMapScreen
import io.github.xiangli0914.dreamweather.ui.onboarding.OnboardingScreen
import io.github.xiangli0914.dreamweather.ui.settings.AboutAuthorScreen
import io.github.xiangli0914.dreamweather.ui.settings.CardCustomizeScreen
import io.github.xiangli0914.dreamweather.ui.settings.SettingsScreen
import io.github.xiangli0914.dreamweather.ui.sources.SourcesScreen
import io.github.xiangli0914.dreamweather.ui.theme.DreamWeatherTheme

private enum class Screen { HOME, CITIES, SETTINGS, SOURCES, ABOUT_AUTHOR, CARD_CUSTOMIZE, WEATHER_MAP }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DreamWeatherApp).container
        setContent {
            DreamWeatherRoot(container)
        }
    }
}

@Composable
private fun DreamWeatherRoot(container: AppContainer) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var cardReturnScreen by rememberSaveable { mutableStateOf(Screen.HOME) }

    val homeVm: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(
            weatherRepo = container.weatherRepository,
            locationRepo = container.locationRepository,
            settingsRepo = container.settingsRepository,
            providers = container.providers,
            updateChecker = container.updateChecker,
            locationSource = container.systemLocationSource,
        ),
    )
    val citiesVm: CitiesViewModel = viewModel(
        factory = CitiesViewModel.factory(
            searchProvider = container.locationSearchProvider,
            locationRepo = container.locationRepository,
            settingsRepo = container.settingsRepository,
            locationSource = container.systemLocationSource,
        ),
    )

    BackHandler(enabled = screen != Screen.HOME) {
        screen = when (screen) {
            Screen.ABOUT_AUTHOR -> Screen.SETTINGS
            Screen.CARD_CUSTOMIZE -> cardReturnScreen
            else -> Screen.HOME
        }
    }

    DreamWeatherTheme(
        themeMode = settings.themeMode,
        useDynamicColor = settings.useDynamicColor,
        seedColor = settings.seedColor,
    ) {
        if (!settings.onboardingCompleted) {
            val citiesState by citiesVm.uiState.collectAsStateWithLifecycle()
            OnboardingScreen(
                citiesState = citiesState,
                settings = settings,
                hasLocationPermission = citiesVm::hasLocationPermission,
                onQueryChange = citiesVm::onQueryChange,
                onLocate = { fallback, onDone -> citiesVm.locateAndSelect(fallback, onDone) },
                onPermissionDenied = citiesVm::onPermissionDenied,
                onAddCity = { geo -> citiesVm.addAndSelect(geo) {} },
                onUpdateSettings = container.settingsRepository::update,
                onFinish = {
                    container.settingsRepository.update { it.copy(onboardingCompleted = true) }
                },
            )
            return@DreamWeatherTheme
        }

        // 零延迟重叠柔和过渡（不露底色、夜晚切回绝不闪烁），速度可在设置中自由调节
        val navMs = settings.animationSpeed.navDurationMs
        val contentMs = settings.animationSpeed.contentDurationMs
        AnimatedContent(
            targetState = screen,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            transitionSpec = {
                (fadeIn(tween(navMs, easing = FastOutSlowInEasing)) +
                    scaleIn(tween(navMs, easing = FastOutSlowInEasing), initialScale = 0.96f))
                    .togetherWith(
                        fadeOut(tween((navMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) +
                            scaleOut(tween((navMs * 0.85f).toInt(), easing = FastOutSlowInEasing), targetScale = 1.02f),
                    )
            },
            label = "screen_nav",
        ) { targetScreen ->
            when (targetScreen) {
                Screen.HOME -> {
                    val homeState by homeVm.uiState.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = homeState,
                        transitionMs = contentMs,
                        mapLoader = container.weatherMapLoader,
                        onRefresh = homeVm::refresh,
                        onSelectLocation = homeVm::selectLocation,
                        onSelectSource = homeVm::selectSource,
                        onDismissUpdate = homeVm::dismissUpdate,
                        onOpenSources = { screen = Screen.SOURCES },
                        onOpenCardCustomize = {
                            cardReturnScreen = Screen.HOME
                            screen = Screen.CARD_CUSTOMIZE
                        },
                        onOpenWeatherMap = { screen = Screen.WEATHER_MAP },
                        onOpenCities = { screen = Screen.CITIES },
                        onOpenSettings = { screen = Screen.SETTINGS },
                    )
                }
                Screen.CITIES -> {
                    val citiesState by citiesVm.uiState.collectAsStateWithLifecycle()
                    CitiesScreen(
                        state = citiesState,
                        hasLocationPermission = citiesVm::hasLocationPermission,
                        onQueryChange = citiesVm::onQueryChange,
                        onLocate = { fallback -> citiesVm.locateAndSelect(fallback) { screen = Screen.HOME } },
                        onPermissionDenied = citiesVm::onPermissionDenied,
                        onAddCity = { geo -> citiesVm.addAndSelect(geo) { screen = Screen.HOME } },
                        onSelectCity = { id -> citiesVm.select(id) { screen = Screen.HOME } },
                        onRemoveCity = citiesVm::remove,
                        onMoveCity = citiesVm::move,
                        onTogglePinOnDock = citiesVm::togglePinOnDock,
                        onBack = { screen = Screen.HOME },
                    )
                }
                Screen.SETTINGS -> {
                    val context = LocalContext.current
                    val homeState by homeVm.uiState.collectAsStateWithLifecycle()
                    val activeProvider = container.providers[settings.selectedSourceId]
                        ?: container.providers.values.first()
                    SettingsScreen(
                        settings = settings,
                        locations = homeState.locations,
                        currentSourceName = activeProvider.displayName,
                        onGetCacheBytes = container::totalCacheBytes,
                        onClearCache = container::clearAllCache,
                        onTestAlertCheck = {
                            val targetCity = homeState.locations.firstOrNull { it.id == settings.alerts.focusCityId }
                                ?: homeState.activeLocation
                                ?: homeState.locations.firstOrNull()
                            if (targetCity == null) {
                                0
                            } else {
                                val res = container.weatherRepository.load(
                                    location = targetCity,
                                    sourceId = settings.selectedSourceId,
                                    force = false,
                                )
                                val snap = res.snapshot
                                if (snap == null) 0 else WeatherAlertScheduler.evaluateAndNotify(
                                    context = context,
                                    location = targetCity,
                                    snapshot = snap,
                                    settings = settings,
                                    forceBriefing = settings.alerts.morningBriefing,
                                )
                            }
                        },
                        onOpenSources = { screen = Screen.SOURCES },
                        onOpenCardCustomize = {
                            cardReturnScreen = Screen.SETTINGS
                            screen = Screen.CARD_CUSTOMIZE
                        },
                        onOpenAboutAuthor = { screen = Screen.ABOUT_AUTHOR },
                        onUpdate = container.settingsRepository::update,
                        onBack = { screen = Screen.HOME },
                    )
                }
                Screen.SOURCES -> {
                    SourcesScreen(
                        providers = container.providers.values.toList(),
                        credentialStore = container.credentialStore,
                        selectedSourceId = settings.selectedSourceId,
                        onSelectSource = { id ->
                            container.settingsRepository.update { it.copy(selectedSourceId = id) }
                        },
                        onBack = { screen = Screen.HOME },
                    )
                }
                Screen.ABOUT_AUTHOR -> {
                    AboutAuthorScreen(onBack = { screen = Screen.SETTINGS })
                }
                Screen.CARD_CUSTOMIZE -> {
                    CardCustomizeScreen(
                        settings = settings,
                        onUpdate = container.settingsRepository::update,
                        onBack = { screen = cardReturnScreen },
                    )
                }
                Screen.WEATHER_MAP -> {
                    val homeState by homeVm.uiState.collectAsStateWithLifecycle()
                    val loc = homeState.activeLocation
                    if (loc != null) {
                        WeatherMapScreen(
                            cityName = loc.name,
                            cityLat = loc.lat,
                            cityLon = loc.lon,
                            wind = homeState.display?.detail?.wind,
                            darkStyle = isDarkWeatherBackdrop(
                                homeState.display?.condition,
                                homeState.display?.isDay ?: true,
                            ),
                            mapLoader = container.weatherMapLoader,
                            onBack = { screen = Screen.HOME },
                        )
                    } else {
                        screen = Screen.HOME
                    }
                }
            }
        }
    }
}
