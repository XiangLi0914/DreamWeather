package io.github.xiangli0914.dreamweather.ui.cities

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.data.geo.LocalCitySuggestions
import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CitiesScreen(
    state: CitiesUiState,
    hasLocationPermission: () -> Boolean,
    onQueryChange: (String) -> Unit,
    onLocate: (fallbackName: String) -> Unit,
    onPermissionDenied: () -> Unit,
    onAddCity: (GeoResult) -> Unit,
    onSelectCity: (String) -> Unit,
    onRemoveCity: (String) -> Unit,
    onMoveCity: (String, Int) -> Unit,
    onTogglePinOnDock: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fallbackGpsName = stringResource(R.string.cities_current_location)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onLocate(fallbackGpsName) else onPermissionDenied()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cities_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 搜索框
            item(key = "search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    placeholder = { Text(stringResource(R.string.cities_search_hint)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                    },
                    trailingIcon = {
                        when {
                            state.isSearching -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            state.query.isNotEmpty() -> IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_clear),
                                )
                            }
                        }
                    },
                )
            }

            // 当前位置按钮
            item(key = "gps_action_btn") {
                FilledTonalButton(
                    onClick = {
                        if (hasLocationPermission()) {
                            onLocate(fallbackGpsName)
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                ),
                            )
                        }
                    },
                    enabled = !state.isLocating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isLocating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cities_locating))
                    } else {
                        Icon(painterResource(R.drawable.ic_my_location), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cities_use_location))
                    }
                }
            }

            // 错误提示
            state.error?.let { err ->
                item(key = "error") {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = WeatherResources.errorMessage(context, err),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        )
                    }
                }
            }

            // 搜索结果（1 个字符即可触发 0ms 本地智能联想，2 字符起合并在线全球结果）
            val savedIds = state.savedLocations.map { it.id }.toSet()
            if (state.query.trim().isNotEmpty()) {
                item(key = "results_header") {
                    Text(
                        text = stringResource(R.string.cities_results),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!state.isSearching && state.searchResults.isEmpty() && state.error == null) {
                    item(key = "no_results") {
                        Text(
                            text = stringResource(R.string.cities_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    itemsIndexed(state.searchResults, key = { idx, r -> "geo_${idx}_${r.lat}_${r.lon}" }) { _, r ->
                        val subtitle = listOfNotNull(
                            r.country?.takeIf { it.isNotBlank() },
                            r.adminArea?.takeIf { it.isNotBlank() && it != r.country },
                        ).joinToString(" · ")
                        val alreadySaved = SavedLocation.idFor(r.lat, r.lon) in savedIds
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAddCity(r) },
                        ) {
                            ListItem(
                                headlineContent = { Text(r.displayName) },
                                supportingContent = if (subtitle.isNotEmpty()) {
                                    { Text(subtitle) }
                                } else null,
                                trailingContent = {
                                    Icon(
                                        painter = painterResource(
                                            if (alreadySaved) R.drawable.ic_check else R.drawable.ic_add,
                                        ),
                                        contentDescription = null,
                                        tint = if (alreadySaved) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            } else {
                // 搜索框为空时展示热门城市一键快选
                item(key = "popular_cities") {
                    Text(
                        text = stringResource(R.string.onboarding_city_popular),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LocalCitySuggestions.popularCities.forEach { geo ->
                            val already = SavedLocation.idFor(geo.lat, geo.lon) in savedIds
                            AssistChip(
                                onClick = { onAddCity(geo) },
                                label = { Text(geo.displayName) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(if (already) R.drawable.ic_check else R.drawable.ic_add),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 已保存城市
            if (state.savedLocations.isNotEmpty()) {
                item(key = "saved_header") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.cities_saved),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.cities_dock_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val nonGpsIds = state.savedLocations.filterNot { it.isCurrentGps }.map { it.id }
                val dockIds = SavedLocation.resolveDockCities(state.savedLocations).map { it.id }.toSet()
                itemsIndexed(state.savedLocations, key = { _, loc -> "saved_${loc.id}" }) { _, loc ->
                    SavedLocationCard(
                        loc = loc,
                        isSelected = loc.id == state.selectedLocationId,
                        isOnDock = loc.id in dockIds,
                        canMoveUp = !loc.isCurrentGps && nonGpsIds.indexOf(loc.id) > 0,
                        canMoveDown = !loc.isCurrentGps && nonGpsIds.indexOf(loc.id) in 0 until nonGpsIds.lastIndex,
                        onSelect = { onSelectCity(loc.id) },
                        onTogglePin = { onTogglePinOnDock(loc.id) },
                        onMoveUp = { onMoveCity(loc.id, -1) },
                        onMoveDown = { onMoveCity(loc.id, +1) },
                        onRemove = { onRemoveCity(loc.id) },
                    )
                }
            }

            item(key = "powered") {
                Text(
                    text = stringResource(R.string.cities_search_powered),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SavedLocationCard(
    loc: SavedLocation,
    isSelected: Boolean,
    isOnDock: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val subtitle = buildList {
        if (loc.isCurrentGps) add(stringResource(R.string.cities_current_location))
        if (isOnDock) add(stringResource(R.string.cities_on_dock_tag))
        loc.country?.takeIf { it.isNotBlank() }?.let(::add)
        loc.adminArea?.takeIf { it.isNotBlank() && it != loc.country }?.let(::add)
    }.joinToString(" · ")

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = loc.name, style = MaterialTheme.typography.titleMedium)
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!loc.isCurrentGps) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        painter = painterResource(if (loc.pinnedOnDock) R.drawable.ic_star else R.drawable.ic_star_border),
                        contentDescription = stringResource(
                            if (loc.pinnedOnDock) R.string.cities_unpin_from_dock else R.string.cities_pin_on_dock,
                        ),
                        tint = if (loc.pinnedOnDock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_up),
                        contentDescription = stringResource(R.string.action_move_up),
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_down),
                        contentDescription = stringResource(R.string.action_move_down),
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete),
                )
            }
        }
    }
}
