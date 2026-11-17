package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DayWeatherAnalysis
import com.example.domain.model.HourlySlice
import com.example.domain.model.WeatherCondition
import com.example.domain.model.formatShortTemperature
import com.example.domain.model.formatTemperature
import com.example.ui.theme.CloudyGradientEnd
import com.example.ui.theme.CloudyGradientStart
import com.example.ui.theme.CyanBright
import com.example.ui.theme.RainGradientEnd
import com.example.ui.theme.RainGradientStart
import com.example.ui.theme.SnowGradientEnd
import com.example.ui.theme.SnowGradientStart
import com.example.ui.theme.StormGradientEnd
import com.example.ui.theme.StormGradientStart
import com.example.ui.theme.SunnyGradientEnd
import com.example.ui.theme.SunnyGradientStart
import kotlin.math.roundToInt

fun conditionIcon(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.WbTwilight
    WeatherCondition.OVERCAST -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.Cloud
    WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.FREEZING_RAIN -> Icons.Rounded.AcUnit
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.THUNDERSTORM -> Icons.Rounded.Thunderstorm
}

private fun heroGradientColors(condition: WeatherCondition): List<Color> = when (condition) {
    WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> listOf(SunnyGradientStart, SunnyGradientEnd)
    WeatherCondition.OVERCAST, WeatherCondition.FOG -> listOf(CloudyGradientStart, CloudyGradientEnd)
    WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> listOf(RainGradientStart, RainGradientEnd)
    WeatherCondition.SNOW, WeatherCondition.FREEZING_RAIN -> listOf(SnowGradientStart, SnowGradientEnd)
    WeatherCondition.THUNDERSTORM -> listOf(StormGradientStart, StormGradientEnd)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherHeroCard(
    weather: DayWeatherAnalysis,
    useCelsius: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradient = heroGradientColors(weather.condition)
    val swingValue = if (useCelsius) {
        "${(weather.tempSwingF * 5.0 / 9.0).roundToInt()}°C"
    } else {
        "${weather.tempSwingF.roundToInt()}°F"
    }

    val dynamicBadges = buildList {
        if (weather.tempSwingF >= 15.0) add("$swingValue Day Swing")
        if (weather.precipProbMax >= 35) add("${weather.precipProbMax}% Rain Chance")
        if (weather.windGustsMph >= 22.0) add("Gusts ${weather.windGustsMph.roundToInt()} mph")
        if (weather.uvIndexMax >= 6.0) add("High UV ${weather.uvIndexMax.roundToInt()}")
        if (weather.humidityPercent >= 72 && weather.highTempF >= 72.0) {
            add("Humid ${weather.humidityPercent}%")
        }
        if (isEmpty()) add("Steady Conditions")
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_hero_card"),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradient))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    append(weather.locationName)
                                    if (weather.regionLabel.isNotBlank()) {
                                        append(", ${weather.regionLabel}")
                                    }
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "ZIP ${weather.zipCode} • ${weather.dateLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .testTag("refresh_weather_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh forecast",
                            tint = Color.White
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatTemperature(weather.currentTempF, useCelsius),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Feels like ${formatTemperature(weather.currentFeelsLikeF, useCelsius)} • ${weather.condition.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Icon(
                                imageVector = conditionIcon(weather.condition),
                                contentDescription = weather.condition.label,
                                tint = if (weather.condition == WeatherCondition.CLEAR) CyanBright else Color.White,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .size(34.dp)
                            )
                        }
                        Text(
                            text = "H ${formatShortTemperature(weather.highTempF, useCelsius)} / L ${formatShortTemperature(weather.lowTempF, useCelsius)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dynamicBadges.forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Color.Black.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HeroMetricItem(
                            icon = Icons.Rounded.WaterDrop,
                            label = "Rain Peak",
                            value = "${weather.precipProbMax}%"
                        )
                        HeroMetricItem(
                            icon = Icons.Rounded.Air,
                            label = "Wind",
                            value = "${weather.windMph.roundToInt()} mph"
                        )
                        HeroMetricItem(
                            icon = Icons.Rounded.WbSunny,
                            label = "Max UV",
                            value = "${weather.uvIndexMax.roundToInt()}"
                        )
                        HeroMetricItem(
                            icon = Icons.Rounded.Grain,
                            label = "Humidity",
                            value = "${weather.humidityPercent}%"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    icon: ImageVector,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
fun HourlyForecastCurveCard(
    slices: List<HourlySlice>,
    useCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val daytime = slices.filter { it.hour24 in 6..22 }.ifEmpty { slices }
    if (daytime.size < 2) return

    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTop = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
    val fillBottom = MaterialTheme.colorScheme.secondary.copy(alpha = 0.02f)
    val rainBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val dotOutlineColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hourly_curve_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Day-Long Temperature & Rain Curve",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "6 AM – 10 PM",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val temps = daytime.map { it.tempF }
            val minT = (temps.minOrNull() ?: 50.0) - 3.0
            val maxT = (temps.maxOrNull() ?: 75.0) + 3.0
            val range = (maxT - minT).coerceAtLeast(6.0)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val width = size.width
                val height = size.height
                val topPad = 14.dp.toPx()
                val bottomPad = 14.dp.toPx()
                val usableHeight = (height - topPad - bottomPad).coerceAtLeast(10f)
                val stepX = width / (daytime.size - 1).coerceAtLeast(1)

                // Subtle horizontal reference lines
                listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                    val y = topPad + usableHeight * fraction
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Rain probability bars along bottom
                val barWidth = (stepX * 0.45f).coerceIn(4.dp.toPx(), 14.dp.toPx())
                daytime.forEachIndexed { idx, slice ->
                    if (slice.precipProbability > 5) {
                        val x = idx * stepX
                        val barH = (slice.precipProbability / 100f) * (usableHeight * 0.48f)
                        drawRoundRect(
                            color = rainBarColor,
                            topLeft = Offset(x - barWidth / 2f, height - bottomPad - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }

                val points = daytime.mapIndexed { idx, slice ->
                    val norm = ((slice.tempF - minT) / range).toFloat().coerceIn(0f, 1f)
                    val x = idx * stepX
                    val y = topPad + usableHeight * (1f - norm)
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, height - bottomPad)
                    lineTo(points.first().x, height - bottomPad)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(fillTop, fillBottom),
                        startY = topPad,
                        endY = height - bottomPad
                    )
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                val minIdx = daytime.indices.minByOrNull { daytime[it].tempF } ?: 0
                val maxIdx = daytime.indices.maxByOrNull { daytime[it].tempF } ?: 0
                listOf(minIdx, maxIdx).distinct().forEach { idx ->
                    val pt = points[idx]
                    drawCircle(
                        color = dotOutlineColor,
                        radius = 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 4.dp.toPx(),
                        center = pt
                    )
                }
            }

            // Key time markers underneath curve
            val keyIndices = listOf(0, daytime.size / 4, daytime.size / 2, (daytime.size * 3) / 4, daytime.lastIndex)
                .distinct()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                keyIndices.forEach { idx ->
                    val slice = daytime[idx]
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatShortTemperature(slice.tempF, useCelsius),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = slice.timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (slice.precipProbability >= 20) {
                            Text(
                                text = "${slice.precipProbability}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}
