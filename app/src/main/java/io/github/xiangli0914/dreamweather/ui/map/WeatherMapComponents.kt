package io.github.xiangli0914.dreamweather.ui.map

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.data.map.WeatherMapLoader
import io.github.xiangli0914.dreamweather.ui.home.GlassCard
import io.github.xiangli0914.dreamweather.ui.home.WindDetail
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 主页「风向地图」预览卡片：
 * 展示高德中文底图 + 带 V 形箭头的动态风向流场粒子，点击可展开全屏交互地图。
 */
@Composable
fun WeatherMapCard(
    lat: Double,
    lon: Double,
    wind: WindDetail?,
    darkBackdrop: Boolean,
    mapLoader: WeatherMapLoader,
    onOpenFullMap: () -> Unit,
) {
    val context = LocalContext.current
    val subColor = if (darkBackdrop) Color.White.copy(alpha = 0.84f) else Color(0xFF273449)

    GlassCard(darkBackdrop = darkBackdrop) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.card_name_weather_map),
                    style = MaterialTheme.typography.labelMedium,
                    color = subColor,
                )
                Surface(
                    shape = CircleShape,
                    color = if (darkBackdrop) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenFullMap),
                ) {
                    Text(
                        text = stringResource(R.string.map_expand),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (darkBackdrop) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenFullMap),
            ) {
                WeatherMapCanvas(
                    loader = mapLoader,
                    centerLat = lat,
                    centerLon = lon,
                    markerLat = lat,
                    markerLon = lon,
                    zoomFloat = 6.0f,
                    darkStyle = darkBackdrop,
                    windDirDeg = wind?.dirDeg,
                    windSpeedMs = wind?.speedMs ?: 2.0,
                    interactive = false,
                    onTransform = { _, _, _ -> },
                    modifier = Modifier.fillMaxSize(),
                )

                if (wind != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0F172A).copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                    ) {
                        val dirText = wind.dirDeg?.let { WeatherResources.windDirection(context, it) }.orEmpty()
                        Text(
                            text = "$dirText · ${wind.speedText} (${stringResource(R.string.detail_beaufort, wind.beaufort)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.map_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
            )
        }
    }
}

private data class WindSeed(val x: Float, val y: Float, val phase: Float, val speedMul: Float)

/**
 * 纯 Compose 高德瓦片拼接 + 带箭头动态风向流场画布。
 * 支持单指顺滑拖动平移与两指无级捏合缩放。
 */
@Composable
fun WeatherMapCanvas(
    loader: WeatherMapLoader,
    centerLat: Double,
    centerLon: Double,
    markerLat: Double,
    markerLon: Double,
    zoomFloat: Float,
    darkStyle: Boolean,
    windDirDeg: Int?,
    windSpeedMs: Double,
    interactive: Boolean,
    onTransform: (panDxPx: Float, panDyPx: Float, zoomFactor: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoom = floor(zoomFloat).toInt().coerceIn(4, 11)
    val zoomScale = 2.0.pow((zoomFloat - zoom).toDouble()).toFloat().coerceIn(0.5f, 2.5f)
    val tileSizePx = 256f

    // 高德中文底图采用 GCJ-02 坐标系，对国内中心点与城市锚点做精准纠偏
    val (dispCenterLat, dispCenterLon) = remember(centerLat, centerLon) {
        WeatherMapLoader.wgs84ToGcj02(centerLat, centerLon)
    }
    val (dispMarkerLat, dispMarkerLon) = remember(markerLat, markerLon) {
        WeatherMapLoader.wgs84ToGcj02(markerLat, markerLon)
    }
    val (centerTx, centerTy) = remember(dispCenterLat, dispCenterLon, zoom) {
        WeatherMapLoader.latLonToTileXY(dispCenterLat, dispCenterLon, zoom)
    }
    val baseTileX = WeatherMapLoader.tileIndex(centerTx)
    val baseTileY = WeatherMapLoader.tileIndex(centerTy)
    val tileRadius = if (interactive) 2 else 1

    // 深色模式下定制海陆分色矩阵：海洋呈柔和浅蓝（#6B86AE）、陆地呈沉稳深蓝（#192D52），地名文字清晰易读
    val darkTileFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.95f, -0.15f, 0.55f, 0f, 160f,
                    -1.00f, -0.15f, 0.80f, 0f, 135f,
                    -1.00f, -0.15f, 1.15f, 0f, 88f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    val baseTiles = remember { mutableStateMapOf<String, Bitmap>() }

    // 异步并行加载底图瓦片
    LaunchedEffect(baseTileX, baseTileY, zoom, darkStyle, tileRadius) {
        coroutineScope {
            val jobs = buildList {
                for (dx in -tileRadius..tileRadius) {
                    for (dy in -tileRadius..tileRadius) {
                        val tx = baseTileX + dx
                        val ty = baseTileY + dy
                        val key = "${if (darkStyle) "d" else "l"}_${zoom}_${tx}_$ty"
                        if (!baseTiles.containsKey(key)) {
                            add(
                                async {
                                    loader.loadBaseTile(zoom, tx, ty, darkStyle)?.let { bmp ->
                                        baseTiles[key] = bmp
                                    }
                                },
                            )
                        }
                    }
                }
            }
            jobs.awaitAll()
        }
    }

    val windSeeds = remember {
        List(52) { i ->
            val h1 = ((i * 73 + 19) % 100) / 100f
            val h2 = ((i * 41 + 53) % 100) / 100f
            val ph = ((i * 29 + 7) % 100) / 100f
            val sp = 0.75f + ((i * 17) % 50) / 100f
            WindSeed(h1, h2, ph, sp)
        }
    }

    val windCycleMs = remember(windSpeedMs) {
        (4200.0 / (1.0 + windSpeedMs.coerceIn(0.5, 18.0) * 0.14)).roundToInt().coerceIn(1400, 4200)
    }
    val infinite = rememberInfiniteTransition(label = "map_wind_anim")
    val windProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = windCycleMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wind_flow",
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "loc_pulse",
    )

    val bgColor = if (darkStyle) Color(0xFF0E1726) else Color(0xFFE2E8F0)
    val gridColor = if (darkStyle) Color.White.copy(alpha = 0.06f) else Color(0xFF334155).copy(alpha = 0.08f)

    val gestureModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoomChange, _ ->
                if (pan != Offset.Zero || zoomChange != 1f) {
                    onTransform(pan.x, pan.y, zoomChange)
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .background(bgColor)
            .then(gestureModifier),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        // 1. 离线/加载兜底经纬参考网格
        val step = 48.dp.toPx()
        var gx = cx % step
        while (gx < size.width) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
            gx += step
        }
        var gy = cy % step
        while (gy < size.height) {
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
            gy += step
        }

        // 2. 绘制高德中文底图瓦片（随两指缩放系数丝滑无级缩放）
        val drawTileSize = tileSizePx * (density / 2f).coerceIn(1f, 1.8f) * zoomScale
        for (dx in -tileRadius..tileRadius) {
            for (dy in -tileRadius..tileRadius) {
                val tx = baseTileX + dx
                val ty = baseTileY + dy
                val key = "${if (darkStyle) "d" else "l"}_${zoom}_${tx}_$ty"
                val bmp = baseTiles[key] ?: continue
                val left = cx + ((tx - centerTx) * drawTileSize).toFloat()
                val top = cy + ((ty - centerTy) * drawTileSize).toFloat()
                drawImage(
                    image = bmp.asImageBitmap(),
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(drawTileSize.roundToInt() + 1, drawTileSize.roundToInt() + 1),
                    colorFilter = if (darkStyle) darkTileFilter else null,
                )
            }
        }

        // 3. 动态风向流场粒子（气象风向为来风方向，粒子沿 +180° 吹向方向流动，前端带 V 形小箭头）
        val flowDeg = ((windDirDeg ?: 225) + 180) % 360
        val rad = flowDeg * PI / 180.0
        val vx = sin(rad).toFloat()
        val vy = -cos(rad).toFloat()
        val streakLen = (30.dp.toPx() + (windSpeedMs.coerceIn(0.0, 18.0) * 1.5).toFloat().dp.toPx())
        val travelDist = 104.dp.toPx()
        val particleColor = if (darkStyle) Color(0xFFE2F1FF) else Color(0xFF0F766E)

        windSeeds.forEach { seed ->
            val t = (windProgress * seed.speedMul + seed.phase) % 1f
            val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * if (darkStyle) 0.78f else 0.72f
            val baseX = seed.x * size.width
            val baseY = seed.y * size.height
            val curve = sin((seed.x + seed.y + t) * 2f * PI.toFloat()) * 4.dp.toPx()
            val perpX = -vy * curve
            val perpY = vx * curve

            val headX = ((baseX + vx * travelDist * (t - 0.5f) + perpX) % size.width + size.width) % size.width
            val headY = ((baseY + vy * travelDist * (t - 0.5f) + perpY) % size.height + size.height) % size.height
            val tailX = headX - vx * streakLen
            val tailY = headY - vy * streakLen

            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, particleColor.copy(alpha = alpha)),
                    start = Offset(tailX, tailY),
                    end = Offset(headX, headY),
                ),
                start = Offset(tailX, tailY),
                end = Offset(headX, headY),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val arrowSize = 5.dp.toPx()
            val backX = headX - vx * arrowSize
            val backY = headY - vy * arrowSize
            val wingX = -vy * (arrowSize * 0.58f)
            val wingY = vx * (arrowSize * 0.58f)
            val arrowColor = particleColor.copy(alpha = (alpha * 1.15f).coerceAtMost(0.95f))
            drawLine(
                color = arrowColor,
                start = Offset(headX, headY),
                end = Offset(backX + wingX, backY + wingY),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(headX, headY),
                end = Offset(backX - wingX, backY - wingY),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // 4. 当前城市定位锚点与呼吸波纹
        val (markerTx, markerTy) = WeatherMapLoader.latLonToTileXY(dispMarkerLat, dispMarkerLon, zoom)
        val mx = cx + ((markerTx - centerTx) * drawTileSize).toFloat()
        val my = cy + ((markerTy - centerTy) * drawTileSize).toFloat()
        if (mx in -20f..(size.width + 20f) && my in -20f..(size.height + 20f)) {
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = (1f - pulse) * 0.45f),
                radius = 6.dp.toPx() + pulse * 14.dp.toPx(),
                center = Offset(mx, my),
            )
            drawCircle(
                color = Color.White,
                radius = 5.5.dp.toPx(),
                center = Offset(mx, my),
            )
            drawCircle(
                color = Color(0xFF0284C7),
                radius = 3.5.dp.toPx(),
                center = Offset(mx, my),
            )
        }
    }
}
