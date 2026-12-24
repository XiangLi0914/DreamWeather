package io.github.xiangli0914.dreamweather.data.provider.metno

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MetNoResponseDto(
    val properties: MetNoPropertiesDto? = null,
)

@Serializable
data class MetNoPropertiesDto(
    val timeseries: List<MetNoTimeseriesDto> = emptyList(),
)

@Serializable
data class MetNoTimeseriesDto(
    val time: String,
    val data: MetNoDataDto? = null,
)

@Serializable
data class MetNoDataDto(
    val instant: MetNoInstantDto? = null,
    @SerialName("next_1_hours") val next1Hours: MetNoPeriodDto? = null,
    @SerialName("next_6_hours") val next6Hours: MetNoPeriodDto? = null,
    @SerialName("next_12_hours") val next12Hours: MetNoPeriodDto? = null,
)

@Serializable
data class MetNoInstantDto(
    val details: MetNoInstantDetailsDto? = null,
)

@Serializable
data class MetNoInstantDetailsDto(
    @SerialName("air_temperature") val airTemperature: Double? = null,
    @SerialName("air_pressure_at_sea_level") val airPressureAtSeaLevel: Double? = null,
    @SerialName("cloud_area_fraction") val cloudAreaFraction: Double? = null,
    @SerialName("relative_humidity") val relativeHumidity: Double? = null,
    @SerialName("wind_from_direction") val windFromDirection: Double? = null,
    @SerialName("wind_speed") val windSpeed: Double? = null,
)

@Serializable
data class MetNoPeriodDto(
    val summary: MetNoSummaryDto? = null,
    val details: MetNoPeriodDetailsDto? = null,
)

@Serializable
data class MetNoSummaryDto(
    @SerialName("symbol_code") val symbolCode: String? = null,
)

@Serializable
data class MetNoPeriodDetailsDto(
    @SerialName("precipitation_amount") val precipitationAmount: Double? = null,
)
