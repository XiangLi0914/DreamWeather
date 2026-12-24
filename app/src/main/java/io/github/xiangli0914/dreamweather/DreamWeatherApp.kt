package io.github.xiangli0914.dreamweather

import android.app.Application
import io.github.xiangli0914.dreamweather.data.alerts.WeatherAlertScheduler
import io.github.xiangli0914.dreamweather.data.geo.CnPlaceIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DreamWeatherApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 启动时后台轻载 73 KB 全国 3,577 省市区县坐标索引，保证打开搜索框即 0ms 瞬出
        appScope.launch {
            CnPlaceIndex.ensureLoaded(this@DreamWeatherApp)
            val alerts = container.settingsRepository.settings.value.alerts
            if (alerts.anyEnabled) {
                WeatherAlertScheduler.syncSchedule(this@DreamWeatherApp, alerts)
            }
        }
    }
}
