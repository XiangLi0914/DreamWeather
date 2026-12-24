package io.github.xiangli0914.dreamweather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.xiangli0914.dreamweather.DreamWeatherApp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.time.TimeFormat
import io.github.xiangli0914.dreamweather.core.units.UnitFormatter
import io.github.xiangli0914.dreamweather.ui.MainActivity
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 原生 RemoteViews 4×2 桌面小组件（零 Jetpack Glance 依赖，体积小且老系统稳定）。 */
class DreamWeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAll(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refreshWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, DreamWeatherWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateAll(context, mgr, ids)
            }
        }

        private suspend fun updateAll(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as? DreamWeatherApp ?: return
            val container = app.container
            val settings = container.settingsRepository.settings.value
            val locations = container.locationRepository.locations.first()
            val loc = locations.firstOrNull { it.id == settings.selectedLocationId } ?: locations.firstOrNull()
            val cached = loc?.let { container.weatherRepository.cached(it.id, settings.selectedSourceId) }

            val views = RemoteViews(context.packageName, R.layout.widget_weather_4x2)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            if (loc != null && cached != null) {
                val snap = cached.snapshot
                val cur = snap.current
                val tempUnit = settings.units.temp
                views.setTextViewText(R.id.widget_city, loc.name)
                views.setTextViewText(R.id.widget_temp, UnitFormatter.temperature(cur.temperatureC, tempUnit))
                views.setTextViewText(R.id.widget_condition, context.getString(WeatherResources.labelRes(cur.condition)))
                views.setImageViewResource(R.id.widget_icon, WeatherResources.iconRes(cur.condition, cur.isDay))
                val today = snap.daily.firstOrNull()
                val hl = if (today != null) {
                    context.getString(
                        R.string.home_high_low,
                        UnitFormatter.temperature(today.tempMaxC, tempUnit),
                        UnitFormatter.temperature(today.tempMinC, tempUnit),
                    )
                } else ""
                views.setTextViewText(R.id.widget_high_low, hl)
                views.setTextViewText(
                    R.id.widget_updated,
                    TimeFormat.hourMinute(snap.fetchedAtEpochSec, snap.utcOffsetSec),
                )
            } else {
                views.setTextViewText(R.id.widget_city, context.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_temp, "--°")
                views.setTextViewText(R.id.widget_condition, context.getString(R.string.action_add_city))
                views.setTextViewText(R.id.widget_high_low, "")
                views.setTextViewText(R.id.widget_updated, "")
            }

            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}
