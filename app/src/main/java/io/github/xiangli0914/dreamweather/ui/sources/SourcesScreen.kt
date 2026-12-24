package io.github.xiangli0914.dreamweather.ui.sources

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.xiangli0914.dreamweather.R
import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.core.units.TempUnit
import io.github.xiangli0914.dreamweather.core.units.UnitFormatter
import io.github.xiangli0914.dreamweather.data.provider.openweather.OpenWeatherProvider
import io.github.xiangli0914.dreamweather.data.provider.qweather.QWeatherProvider
import io.github.xiangli0914.dreamweather.data.security.CredentialStore
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import io.github.xiangli0914.dreamweather.ui.icons.WeatherResources
import kotlinx.coroutines.launch

data class SourceItem(
    val id: String,
    val displayName: String,
    val attribution: String,
    val attributionUrl: String,
    val capabilities: ProviderCapabilities,
    val hasCredentials: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(
    providers: List<WeatherProvider>,
    credentialStore: CredentialStore,
    selectedSourceId: String,
    onSelectSource: (String) -> Unit,
    onBack: () -> Unit,
) {
    val freeProviders = providers.filterNot { it.capabilities.requiresApiKey }
    val byokProviders = providers.filter { it.capabilities.requiresApiKey }
    // 凭证保存/清除后递增以刷新列表状态
    var credVersion by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sources_title)) },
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
            item(key = "header_free") {
                Text(
                    text = stringResource(R.string.sources_section_free),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            items(freeProviders, key = { it.id }) { p ->
                SourceCard(
                    provider = p,
                    credentialStore = credentialStore,
                    credVersion = credVersion,
                    selected = p.id == selectedSourceId,
                    onSelect = { onSelectSource(p.id) },
                    onCredentialsChanged = { credVersion++ },
                )
            }

            item(key = "header_byok") {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.sources_section_byok),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            items(byokProviders, key = { it.id }) { p ->
                SourceCard(
                    provider = p,
                    credentialStore = credentialStore,
                    credVersion = credVersion,
                    selected = p.id == selectedSourceId,
                    onSelect = { onSelectSource(p.id) },
                    onCredentialsChanged = { credVersion++ },
                )
            }

            item(key = "footer") {
                Text(
                    text = stringResource(R.string.sources_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SourceCard(
    provider: WeatherProvider,
    credentialStore: CredentialStore,
    credVersion: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onCredentialsChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requiresKey = provider.capabilities.requiresApiKey
    val needsHost = provider.id == QWeatherProvider.ID
    val existingCreds = remember(provider.id, credVersion) {
        if (requiresKey) credentialStore.get(provider.id) else null
    }
    val hasKey = !requiresKey || existingCreds != null

    var expanded by remember { mutableStateOf(false) }
    var hostInput by remember(existingCreds) {
        mutableStateOf((existingCreds as? ProviderCredentials.HostAndKey)?.host.orEmpty())
    }
    var keyInput by remember(existingCreds) {
        mutableStateOf(
            when (existingCreds) {
                is ProviderCredentials.ApiKey -> existingCreds.key
                is ProviderCredentials.HostAndKey -> existingCreds.key
                else -> ""
            },
        )
    }
    var isTesting by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testFailed by remember { mutableStateOf(false) }

    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (hasKey) onSelect() else expanded = !expanded
            },
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = provider.displayName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = provider.attribution,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (requiresKey) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(
                            stringResource(
                                if (hasKey) R.string.sources_key_configured else R.string.sources_configure,
                            ),
                        )
                    }
                }
                RadioButton(
                    selected = selected,
                    onClick = { if (hasKey) onSelect() else expanded = true },
                    enabled = hasKey,
                )
            }

            Spacer(Modifier.height(8.dp))
            CapabilityBadges(provider.capabilities)

            AnimatedVisibility(
                visible = requiresKey && expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    if (provider.id == QWeatherProvider.ID) {
                        Text(
                            text = stringResource(R.string.sources_qweather_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text(stringResource(R.string.sources_host_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                    } else if (provider.id == OpenWeatherProvider.ID) {
                        Text(
                            text = stringResource(R.string.sources_owm_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text(stringResource(R.string.sources_key_hint)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (needsHost) {
                                    credentialStore.saveHostAndKey(provider.id, hostInput, keyInput)
                                } else {
                                    credentialStore.saveApiKey(provider.id, keyInput)
                                }
                                testResultText = null
                                onCredentialsChanged()
                            },
                            enabled = keyInput.isNotBlank() && (!needsHost || hostInput.isNotBlank()),
                        ) {
                            Text(stringResource(R.string.sources_save))
                        }

                        FilledTonalButton(
                            onClick = {
                                val creds = if (needsHost) {
                                    ProviderCredentials.HostAndKey(
                                        hostInput.trim().removePrefix("https://").removePrefix("http://").trimEnd('/'),
                                        keyInput.trim(),
                                    )
                                } else {
                                    ProviderCredentials.ApiKey(keyInput.trim())
                                }
                                scope.launch {
                                    isTesting = true
                                    testResultText = null
                                    // 用北京坐标做一次性连通性测试
                                    val res = provider.fetchWeather(39.9042, 116.4074, creds)
                                    isTesting = false
                                    res.fold(
                                        onSuccess = { snap ->
                                            testFailed = false
                                            testResultText = context.getString(
                                                R.string.sources_test_ok,
                                                UnitFormatter.temperature(snap.current.temperatureC, TempUnit.CELSIUS),
                                            )
                                        },
                                        onFailure = { err ->
                                            testFailed = true
                                            testResultText = WeatherResources.errorMessage(context, AppError.from(err))
                                        },
                                    )
                                }
                            },
                            enabled = !isTesting && keyInput.isNotBlank() && (!needsHost || hostInput.isNotBlank()),
                        ) {
                            Text(stringResource(if (isTesting) R.string.sources_testing else R.string.sources_test))
                        }

                        if (hasKey) {
                            OutlinedButton(
                                onClick = {
                                    credentialStore.clear(provider.id)
                                    hostInput = ""
                                    keyInput = ""
                                    testResultText = null
                                    onCredentialsChanged()
                                },
                            ) {
                                Text(stringResource(R.string.sources_clear_key))
                            }
                        }
                    }

                    testResultText?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapabilityBadges(cap: ProviderCapabilities) {
    val labels = buildList {
        add(
            if (cap.requiresApiKey) stringResource(R.string.sources_cap_byok)
            else stringResource(R.string.sources_cap_free),
        )
        add(stringResource(R.string.sources_cap_days, cap.maxForecastDays))
        if (cap.hasAirQuality) add(stringResource(R.string.sources_cap_aqi))
        if (cap.hasMinutelyRain) add(stringResource(R.string.sources_cap_minutely))
        if (cap.hasAlerts) add(stringResource(R.string.sources_cap_alerts))
        val cacheHours = (cap.minRefreshIntervalSec / 3600L).toInt()
        if (cacheHours >= 1) add(stringResource(R.string.sources_cap_cache_hours, cacheHours))
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEach { text ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
