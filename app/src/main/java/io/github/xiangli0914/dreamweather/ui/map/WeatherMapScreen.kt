package io.github.xiangli0914.dreamweather.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.data.map.WeatherMapLoader
import io.github.xiangli0914.dreamweather.ui.home.WindDetail
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

/**
 * 全屏风向交互地图：
 * - 高德中文底图 + 带 V 形箭头动态风向流场；
 * - 支持单指拖动平移、两指无级缩放、按钮缩放（4–11 级）与一键回定位。
 */
@Composable
fun WeatherMapScreen(
    cityName: String,
    cityLat: Double,
    cityLon: Double,
    wind: WindDetail?,
    darkStyle: Boolean,
    mapLoader: WeatherMapLoader,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density

    var centerLat by remember(cityLat, cityLon) { mutableDoubleStateOf(cityLat) }
    var centerLon by remember(cityLat, cityLon) { mutableDoubleStateOf(cityLon) }
    var zoomFloat by remember { mutableFloatStateOf(7.0f) }

    val panelBg = Color(0xFF111827).copy(alpha = 0.84f)

    Box(modifier = Modifier.fillMaxSize()) {
        WeatherMapCanvas(
            loader = mapLoader,
            centerLat = centerLat,
            centerLon = centerLon,
            markerLat = cityLat,
            markerLon = cityLon,
            zoomFloat = zoomFloat,
            darkStyle = darkStyle,
            windDirDeg = wind?.dirDeg,
            windSpeedMs = wind?.speedMs ?: 2.0,
            interactive = true,
            onTransform = { panDxPx, panDyPx, zoomChange ->
                val prevZoom = zoomFloat
                val nextZoom = if (zoomChange != 1f) {
                    (prevZoom + (ln(zoomChange.toDouble()) / ln(2.0)).toFloat()).coerceIn(4.0f, 11.0f)
                } else {
                    prevZoom
                }
                zoomFloat = nextZoom
                if (panDxPx != 0f || panDyPx != 0f) {
                    val intZoom = floor(nextZoom).toInt().coerceIn(4, 11)
                    val zScale = 2.0.pow((nextZoom - intZoom).toDouble())
                    val drawTileSize = 256.0 * (density / 2.0).coerceIn(1.0, 1.8) * zScale
                    val (tx, ty) = WeatherMapLoader.latLonToTileXY(centerLat, centerLon, intZoom)
                    val (newLat, newLon) = WeatherMapLoader.tileXYToLatLon(
                        tx - panDxPx / drawTileSize,
                        ty - panDyPx / drawTileSize,
                        intZoom,
                    )
                    centerLat = newLat
                    centerLon = newLon
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // 顶部悬浮栏：返回 + 城市名
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = panelBg,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White,
                    )
                }
                Text(
                    text = "$cityName · ${stringResource(R.string.card_name_weather_map)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 右侧悬浮缩放与回定位按钮
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapFloatingButton(label = "+", enabled = zoomFloat < 11f) {
                zoomFloat = (zoomFloat + 1f).coerceAtMost(11f)
            }
            MapFloatingButton(label = "−", enabled = zoomFloat > 4f) {
                zoomFloat = (zoomFloat - 1f).coerceAtLeast(4f)
            }
            Surface(
                shape = CircleShape,
                color = panelBg,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable {
                        centerLat = cityLat
                        centerLon = cityLon
                        zoomFloat = 7.0f
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_my_location),
                        contentDescription = stringResource(R.string.map_recenter),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 底部简洁风场信息条
        if (wind != null) {
            Surface(
                shape = CircleShape,
                color = panelBg,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                val dirText = wind.dirDeg?.let { WeatherResources.windDirection(context, it) }.orEmpty()
                Text(
                    text = "$dirText · ${wind.speedText} (${stringResource(R.string.detail_beaufort, wind.beaufort)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun MapFloatingButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF111827).copy(alpha = if (enabled) 0.84f else 0.45f),
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.4f),
            )
        }
    }
}
