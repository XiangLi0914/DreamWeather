package io.github.xiangli0914.dreamweather.data.alerts

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.units.UnitFormatter
import io.github.xiangli0914.dreamweather.domain.model.AlertPrefs
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.ui.MainActivity
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * 纯原生轻量天气提醒调度与通知发送器：
 * - 零额外第三方依赖，不常驻后台服务；
 * - 仅在用户于设置中主动开启提醒开关时注册非精确 AlarmManager 调度，全关则立即取消。
 */
object WeatherAlertScheduler {
    const val ACTION_CHECK_ALERTS = "io.github.xiangli0914.dreamweather.ACTION_CHECK_ALERTS"
    const val ACTION_MORNING_BRIEF = "io.github.xiangli0914.dreamweather.ACTION_MORNING_BRIEF"

    private const val CHANNEL_ALERTS = "dw_weather_alerts"
    private const val CHANNEL_BRIEFING = "dw_morning_briefing"
    private const val REQ_CHECK = 4101
    private const val REQ_MORNING = 4102

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * 按用户开关状态同步调度（开启才注册，全部关闭立刻取消）：
     * - 每日早间简报采用 setAlarmClock（系统闹钟级优先级，休眠与划掉后台后依然能准时唤醒，触发后自动续约次日）；
     * - 周期预警检查采用 setAndAllowWhileIdle（穿透 Doze 休眠，触发后自动续约下次）。
     */
    fun syncSchedule(context: Context, prefs: AlertPrefs) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val checkPi = pendingIntent(context, ACTION_CHECK_ALERTS, REQ_CHECK)
        if (prefs.severeWeather || prefs.rainNextHour || prefs.citySwingAndAqi) {
            val interval = if (prefs.rainNextHour) {
                AlarmManager.INTERVAL_HOUR
            } else {
                AlarmManager.INTERVAL_HALF_DAY / 4 // 3 小时低频检查
            }
            val triggerAt = System.currentTimeMillis() + interval
            am.cancel(checkPi)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, checkPi)
        } else {
            am.cancel(checkPi)
        }

        val morningPi = pendingIntent(context, ACTION_MORNING_BRIEF, REQ_MORNING)
        if (prefs.morningBriefing) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, prefs.morningHour.coerceIn(0, 23))
                set(Calendar.MINUTE, prefs.morningMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            am.cancel(morningPi)
            val showIntent = Intent(context, MainActivity::class.java)
            val showPi = PendingIntent.getActivity(
                context,
                REQ_MORNING + 100,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            // 使用 AlarmClock 级唤醒，国产系统划掉后台或进入深度休眠后仍可准时推送
            runCatching {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(cal.timeInMillis, showPi), morningPi)
            }.onFailure {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, morningPi)
            }
        } else {
            am.cancel(morningPi)
        }
    }

    /** 评估当前天气快照并发送命中的本地通知，返回本次发送条数。 */
    fun evaluateAndNotify(
        context: Context,
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        settings: AppSettings,
        forceBriefing: Boolean = false,
    ): Int {
        if (!hasNotificationPermission(context)) return 0
        ensureChannels(context)

        val prefs = settings.alerts
        val cur = snapshot.current
        val today = snapshot.daily.firstOrNull()
        val units = settings.units
        var sent = 0

        // 1. 暴雨、高温、寒潮等预警
        if (prefs.severeWeather) {
            val alertMsg = buildSevereMessage(context, snapshot)
            if (alertMsg != null) {
                notify(
                    context = context,
                    channelId = CHANNEL_ALERTS,
                    id = 5001,
                    title = context.getString(R.string.notif_severe_title, location.name),
                    body = alertMsg,
                )
                sent++
            }
        }

        // 2. 未来一小时降雨提醒
        if (prefs.rainNextHour) {
            val nextHour = snapshot.hourly.firstOrNull()
            val rainProb = nextHour?.precipitationProbPct ?: 0
            val rainMm = maxOf(nextHour?.precipitationMm ?: 0.0, cur.precipitationMm ?: 0.0)
            val rainyCond = nextHour?.condition in RAIN_CONDITIONS || cur.condition in RAIN_CONDITIONS
            if (rainyCond || rainProb >= 55 || rainMm >= 0.4) {
                val detail = if (rainProb > 0) {
                    context.getString(R.string.notif_rain_1h_body_prob, rainProb)
                } else {
                    context.getString(R.string.notif_rain_1h_body_plain)
                }
                notify(
                    context = context,
                    channelId = CHANNEL_ALERTS,
                    id = 5002,
                    title = context.getString(R.string.notif_rain_1h_title, location.name),
                    body = detail,
                )
                sent++
            }
        }

        // 3. 每日早间天气简报
        if (forceBriefing && prefs.morningBriefing) {
            val tempNow = UnitFormatter.temperature(cur.temperatureC, units.temp)
            val hi = today?.let { UnitFormatter.temperature(it.tempMaxC, units.temp) } ?: tempNow
            val lo = today?.let { UnitFormatter.temperature(it.tempMinC, units.temp) } ?: tempNow
            notify(
                context = context,
                channelId = CHANNEL_BRIEFING,
                id = 5003,
                title = context.getString(R.string.notif_morning_title, location.name),
                body = context.getString(R.string.notif_morning_body, tempNow, hi, lo),
            )
            sent++
        }

        // 4. 指定城市的温差与空气质量提醒
        if (prefs.citySwingAndAqi) {
            val parts = mutableListOf<String>()
            if (today != null) {
                val swing = (today.tempMaxC - today.tempMinC).roundToInt()
                if (swing >= 10) {
                    parts += context.getString(R.string.notif_swing_part, swing)
                }
            }
            val aqiVal = snapshot.airQuality?.aqi
            if (aqiVal != null && aqiVal >= 101) {
                parts += context.getString(R.string.notif_aqi_part, aqiVal)
            }
            if (parts.isNotEmpty()) {
                notify(
                    context = context,
                    channelId = CHANNEL_ALERTS,
                    id = 5004,
                    title = context.getString(R.string.notif_city_care_title, location.name),
                    body = parts.joinToString("；"),
                )
                sent++
            }
        }

        return sent
    }

    private fun buildSevereMessage(context: Context, snapshot: WeatherSnapshot): String? {
        snapshot.alerts.firstOrNull { it.title.isNotBlank() }?.let { return it.title }
        val cur = snapshot.current
        val today = snapshot.daily.firstOrNull()
        val next6h = snapshot.hourly.take(6)
        val maxT = maxOf(cur.temperatureC, today?.tempMaxC ?: cur.temperatureC)
        val minT = minOf(cur.temperatureC, today?.tempMinC ?: cur.temperatureC)
        val heavyRain = cur.condition in SEVERE_RAIN_CONDITIONS || next6h.any {
            it.condition in SEVERE_RAIN_CONDITIONS || (it.precipitationMm ?: 0.0) >= 8.0
        }
        return when {
            heavyRain -> context.getString(R.string.notif_severe_heavy_rain)
            maxT >= 35.0 -> context.getString(R.string.hazard_extreme_heat_desc)
            minT <= -10.0 -> context.getString(R.string.hazard_extreme_cold_desc)
            else -> null
        }
    }

    private fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.notif_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BRIEFING,
                context.getString(R.string.notif_channel_briefing),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    private fun notify(context: Context, channelId: String, id: Int, title: String, body: String) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_wx_partly_cloudy_day)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        if (!hasNotificationPermission(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notif)
        } catch (_: SecurityException) {
            // 用户在运行时撤回了通知权限
        }
    }

    private fun pendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, WeatherAlertReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val RAIN_CONDITIONS = setOf(
        WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE, WeatherCondition.RAIN_LIGHT,
        WeatherCondition.RAIN, WeatherCondition.RAIN_HEAVY, WeatherCondition.FREEZING_RAIN,
        WeatherCondition.RAIN_SHOWERS, WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL,
    )

    private val SEVERE_RAIN_CONDITIONS = setOf(
        WeatherCondition.RAIN_HEAVY, WeatherCondition.FREEZING_RAIN,
        WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL,
    )
}
