package io.github.xiangli0914.dreamweather.ui.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.domain.model.AppSettings
import io.github.xiangli0914.dreamweather.domain.model.HomeCardId
import kotlin.math.roundToInt

/**
 * 简洁卡片自定义页（零重建、120fps 顺滑拖动排序）：
 * 固定以 [HomeCardId.entries] 渲染节点，仅通过每个卡片的实时排名计算 Y 坐标与 spring 弹性让位，
 * 拖动过程中绝不销毁/重建 pointerInput，手感与 iPhone 原生语言列表排序一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardCustomizeScreen(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    var localOrder by remember(settings.cardOrder) { mutableStateOf(settings.cardOrder) }
    val latestOrder by rememberUpdatedState(localOrder)
    val latestOnUpdate by rememberUpdatedState(onUpdate)
    val hidden = settings.hiddenCards

    var draggingId by remember { mutableStateOf<HomeCardId?>(null) }
    var draggingY by remember { mutableFloatStateOf(0f) }

    val rowHeightDp = 64.dp
    val rowGapDp = 10.dp
    val density = LocalDensity.current
    val rowStepPx = with(density) { (rowHeightDp + rowGapDp).toPx() }
    val totalHeightDp = (rowHeightDp + rowGapDp) * HomeCardId.entries.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cards_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            localOrder = HomeCardId.entries
                            onUpdate { it.copy(cardOrder = HomeCardId.entries, hiddenCards = emptySet()) }
                        },
                    ) {
                        Text(stringResource(R.string.cards_reset))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState(), enabled = draggingId == null)
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.cards_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeightDp),
            ) {
                // 节点顺序永久固定，永不因列表交换而重建手势
                HomeCardId.entries.forEach { cardId ->
                    key(cardId) {
                        val rank = localOrder.indexOf(cardId).coerceAtLeast(0)
                        val isDragging = draggingId == cardId
                        val enabled = cardId !in hidden

                        val animatedY by animateFloatAsState(
                            targetValue = rank * rowStepPx,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = 0.82f,
                            ),
                            label = "card_y_$cardId",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.025f else 1.0f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "card_scale_$cardId",
                        )

                        val maxY = (HomeCardId.entries.lastIndex) * rowStepPx
                        val currentY = if (isDragging) draggingY.coerceIn(0f, maxY) else animatedY

                        val cardTitle = stringResource(cardNameRes(cardId))
                        val switchStateDesc = stringResource(
                            if (enabled) R.string.a11y_state_on else R.string.a11y_state_off,
                        )
                        val canMoveUp = rank > 0
                        val canMoveDown = rank < localOrder.lastIndex

                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDragging) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            ),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = if (isDragging) 8.dp else 0.dp,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeightDp)
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    translationY = currentY
                                    scaleX = scale
                                    scaleY = scale
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 14.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = cardTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.weight(1f),
                                )

                                // 无障碍上移/下移辅助按钮（不依赖拖动手势也能精确排序）
                                IconButton(
                                    onClick = {
                                        if (canMoveUp) {
                                            val next = latestOrder.toMutableList()
                                            next.add(rank - 1, next.removeAt(rank))
                                            localOrder = next
                                            latestOnUpdate { it.copy(cardOrder = next) }
                                        }
                                    },
                                    enabled = canMoveUp,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = stringResource(R.string.a11y_move_card_up, cardTitle),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (canMoveDown) {
                                            val next = latestOrder.toMutableList()
                                            next.add(rank + 1, next.removeAt(rank))
                                            localOrder = next
                                            latestOnUpdate { it.copy(cardOrder = next) }
                                        }
                                    },
                                    enabled = canMoveDown,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = stringResource(R.string.a11y_move_card_down, cardTitle),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { show ->
                                        val nextHidden = if (show) hidden - cardId else hidden + cardId
                                        latestOnUpdate { it.copy(hiddenCards = nextHidden) }
                                    },
                                    modifier = Modifier.semantics {
                                        contentDescription = cardTitle
                                        stateDescription = switchStateDesc
                                    },
                                )

                                Spacer(Modifier.width(2.dp))

                                // iPhone 风格右侧 ≡ 拖动把手
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .pointerInput(cardId) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    val curRank = latestOrder.indexOf(cardId).coerceAtLeast(0)
                                                    draggingId = cardId
                                                    draggingY = curRank * rowStepPx
                                                },
                                                onDragEnd = {
                                                    draggingId = null
                                                    latestOnUpdate { it.copy(cardOrder = latestOrder) }
                                                },
                                                onDragCancel = {
                                                    draggingId = null
                                                    latestOnUpdate { it.copy(cardOrder = latestOrder) }
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    draggingY = (draggingY + dragAmount).coerceIn(0f, maxY)
                                                    val targetRank = (draggingY / rowStepPx)
                                                        .roundToInt()
                                                        .coerceIn(0, latestOrder.lastIndex)
                                                    val curRank = latestOrder.indexOf(cardId)
                                                    if (curRank != -1 && targetRank != curRank) {
                                                        val next = latestOrder.toMutableList()
                                                        next.add(targetRank, next.removeAt(curRank))
                                                        localOrder = next
                                                    }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_drag_handle),
                                        contentDescription = stringResource(R.string.a11y_drag_card, cardTitle),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun cardNameRes(id: HomeCardId): Int = when (id) {
    HomeCardId.HOURLY -> R.string.card_name_hourly
    HomeCardId.DAILY -> R.string.card_name_daily
    HomeCardId.WEATHER_MAP -> R.string.card_name_weather_map
    HomeCardId.CLOTHING -> R.string.card_name_clothing
    HomeCardId.UV -> R.string.card_name_uv
    HomeCardId.AQI -> R.string.card_name_aqi
    HomeCardId.WIND -> R.string.card_name_wind
    HomeCardId.MOON -> R.string.card_name_moon
    HomeCardId.DETAILS -> R.string.card_name_details
}
