package io.github.xiangli0914.dreamweather.data.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.xiangli0914.dreamweather.DreamWeatherApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 接收用户主动开启的 AlarmManager 轻量天气提醒广播，拉取一次数据并按规则发本地通知。
 */
class WeatherAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? DreamWeatherApp ?: return
        val container = app.container
        val settings = container.settingsRepository.settings.value

        // 开机重启或应用更新后自动恢复已开启的定时推送，防止计划丢失
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            WeatherAlertScheduler.syncSchedule(context, settings.alerts)
            return
        }

        if (action != WeatherAlertScheduler.ACTION_CHECK_ALERTS &&
            action != WeatherAlertScheduler.ACTION_MORNING_BRIEF
        ) return

        if (!settings.alerts.anyEnabled) return

        // 先自动续约下一次定时闹钟（单次 AlarmClock / AllowWhileIdle 触发后必须续约）
        WeatherAlertScheduler.syncSchedule(context, settings.alerts)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val locations = container.locationRepository.locations.first()
                val targetCity = locations.firstOrNull { it.id == settings.alerts.focusCityId }
                    ?: locations.firstOrNull { it.id == settings.selectedLocationId }
                    ?: locations.firstOrNull()
                    ?: return@launch

                val res = container.weatherRepository.load(
                    location = targetCity,
                    sourceId = settings.selectedSourceId,
                    force = false,
                )
                val snap = res.snapshot ?: return@launch
                WeatherAlertScheduler.evaluateAndNotify(
                    context = context,
                    location = targetCity,
                    snapshot = snap,
                    settings = settings,
                    forceBriefing = action == WeatherAlertScheduler.ACTION_MORNING_BRIEF,
                )
            } finally {
                pending.finish()
            }
        }
    }
}
