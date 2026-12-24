package io.github.xiangli0914.dreamweather.domain.model

import io.github.xiangli0914.dreamweather.core.units.UnitPrefs
import java.util.Locale

/** 已保存的城市 / 位置。 */
data class SavedLocation(
    val id: String,
    val name: String,
    val adminArea: String?,
    val country: String?,
    val lat: Double,
    val lon: Double,
    val isCurrentGps: Boolean = false,
    val sortOrder: Int = 0,
    /** 是否钉选到主页底部 Dock 栏。 */
    val pinnedOnDock: Boolean = false,
) {
    companion object {
        const val GPS_ID = "gps"

        /** 以坐标（保留 3 位小数，约 100 m）生成稳定 ID，便于作为缓存键。 */
        fun idFor(lat: Double, lon: Double): String = String.format(Locale.US, "%.3f,%.3f", lat, lon)

        /**
         * 计算主页底部 Dock 展示的最多 3 个城市：
         * - 存在定位城市（GPS）时，GPS 固定放在首位（最左），其余最多 2 个自选城市排在右侧；
         * - 不存在定位城市时，最多展示 3 个自选城市。
         * 优先展示用户手动钉选（[pinnedOnDock]）的城市，不足时按列表顺序补齐。
         */
        fun resolveDockCities(all: List<SavedLocation>): List<SavedLocation> {
            val gps = all.firstOrNull { it.isCurrentGps }
            val customs = all.filterNot { it.isCurrentGps }
            val pinned = customs.filter { it.pinnedOnDock }
            val unpinned = customs.filterNot { it.pinnedOnDock }
            val maxCustom = if (gps != null) 2 else 3
            val picked = (pinned + unpinned).take(maxCustom)
            return if (gps != null) listOf(gps) + picked else picked
        }
    }
}

/** 地理搜索的统一输出。 */
data class GeoResult(
    val lat: Double,
    val lon: Double,
    val displayName: String,
    val adminArea: String?,
    val country: String?,
)

enum class ThemeMode { TIME_AUTO, SYSTEM, LIGHT, DARK }

/** 过渡动画速度（默认柔和偏慢，避免生硬闪烁）。 */
enum class AnimationSpeed(val navDurationMs: Int, val contentDurationMs: Int) {
    SOFT(navDurationMs = 420, contentDurationMs = 380),
    STANDARD(navDurationMs = 280, contentDurationMs = 250),
    FAST(navDurationMs = 160, contentDurationMs = 140),
}

/** 主页可自定义开关与排序的卡片模块。 */
enum class HomeCardId {
    HOURLY,
    DAILY,
    WEATHER_MAP,
    CLOTHING,
    UV,
    AQI,
    WIND,
    MOON,
    DETAILS,
}

/** 用户主动开启的本地天气提醒配置（默认全部关闭，不常驻后台）。 */
data class AlertPrefs(
    /** 暴雨、高温、寒潮、雷暴、大风等恶劣天气预警。 */
    val severeWeather: Boolean = false,
    /** 未来一小时降雨/降雪提醒。 */
    val rainNextHour: Boolean = false,
    /** 每日早间天气简报（默认 07:30，支持自定义时间）。 */
    val morningBriefing: Boolean = false,
    val morningHour: Int = 7,
    val morningMinute: Int = 30,
    /** 指定城市的较大昼夜温差（≥10℃）与空气质量污染提醒。 */
    val citySwingAndAqi: Boolean = false,
    /** 关注的指定城市 ID；为空时跟随当前选中城市。 */
    val focusCityId: String? = null,
) {
    val anyEnabled: Boolean
        get() = severeWeather || rainNextHour || morningBriefing || citySwingAndAqi
}

data class AppSettings(
    val units: UnitPrefs = UnitPrefs(),
    val themeMode: ThemeMode = ThemeMode.TIME_AUTO,
    val animationSpeed: AnimationSpeed = AnimationSpeed.SOFT,
    /** Android 12+ 跟随壁纸取色（Material You）。 */
    val useDynamicColor: Boolean = true,
    /** 自定义主题色（ARGB），未启用动态取色时生效。 */
    val seedColor: Int = DEFAULT_SEED_COLOR,
    val selectedLocationId: String? = null,
    val selectedSourceId: String = DEFAULT_SOURCE_ID,
    val onboardingCompleted: Boolean = false,
    /** 主页卡片展示顺序。 */
    val cardOrder: List<HomeCardId> = HomeCardId.entries,
    /** 用户在卡片自定义中隐藏的卡片。 */
    val hiddenCards: Set<HomeCardId> = emptySet(),
    /** 用户主动开启的本地天气提醒（默认全关）。 */
    val alerts: AlertPrefs = AlertPrefs(),
) {
    companion object {
        const val DEFAULT_SEED_COLOR: Int = 0xFF3D6FA8.toInt()
        const val DEFAULT_SOURCE_ID = "open-meteo"
    }
}
