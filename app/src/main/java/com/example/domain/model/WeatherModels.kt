package com.example.domain.model

enum class WeatherCondition(val label: String) {
    CLEAR("Clear Sky"),
    PARTLY_CLOUDY("Partly Cloudy"),
    OVERCAST("Overcast"),
    FOG("Foggy"),
    DRIZZLE("Light Drizzle"),
    RAIN("Rain"),
    FREEZING_RAIN("Freezing Rain"),
    SNOW("Snow"),
    THUNDERSTORM("Thunderstorm");

    companion object {
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57, 66, 67 -> FREEZING_RAIN
            61, 63, 65, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> PARTLY_CLOUDY
        }
    }
}

enum class OutfitStyle(val label: String, val subtitle: String) {
    CASUAL("Casual", "Everyday comfort & relaxed layers"),
    SMART_WORK("Smart Work", "Tailored, office-ready silhouettes"),
    ACTIVE("Active", "Breathable, movement-first gear")
}

enum class ThermalSensitivity(val label: String, val tempOffsetF: Double) {
    RUNS_COLD("Runs Cold", -4.0),
    BALANCED("Balanced", 0.0),
    RUNS_WARM("Runs Warm", 4.0)
}

enum class ClothingCategory(val label: String) {
    BASE_TOP("Base & Top"),
    MID_OUTER("Mid & Outer Layer"),
    BOTTOMS("Bottoms"),
    FOOTWEAR("Footwear"),
    ACCESSORIES("Smart Accessories")
}

enum class RecommendationPriority(val label: String) {
    ESSENTIAL("Essential"),
    RECOMMENDED("Recommended"),
    OPTIONAL("Pack Just in Case")
}

data class HourlySlice(
    val hour24: Int,
    val timeLabel: String,
    val tempF: Double,
    val feelsLikeF: Double,
    val precipProbability: Int,
    val precipInches: Double,
    val windMph: Double,
    val uvIndex: Double,
    val condition: WeatherCondition
)

data class DayWeatherAnalysis(
    val zipCode: String,
    val locationName: String,
    val regionLabel: String,
    val dateLabel: String,
    val isToday: Boolean,
    val currentTempF: Double,
    val currentFeelsLikeF: Double,
    val highTempF: Double,
    val lowTempF: Double,
    val tempSwingF: Double,
    val humidityPercent: Int,
    val windMph: Double,
    val windGustsMph: Double,
    val uvIndexMax: Double,
    val precipProbMax: Int,
    val precipSumInches: Double,
    val condition: WeatherCondition,
    val isDaylight: Boolean,
    val sunriseTime: String,
    val sunsetTime: String,
    val hourlySlices: List<HourlySlice>,
    val analysisBadges: List<String>
)

data class ClothingPiece(
    val category: ClothingCategory,
    val itemName: String,
    val fabricTip: String,
    val weatherReason: String,
    val priority: RecommendationPriority
)

data class DayPartPlan(
    val periodTitle: String,
    val timeWindow: String,
    val lowTempF: Double,
    val highTempF: Double,
    val condition: WeatherCondition,
    val layerGuidance: String
)

data class OutfitRecommendation(
    val headline: String,
    val summary: String,
    val layeringStrategy: String,
    val pieces: List<ClothingPiece>,
    val dayPartPlans: List<DayPartPlan>,
    val packingChecklist: List<String>
)

data class SavedLocation(
    val zipCode: String,
    val displayName: String
)

fun formatTemperature(tempF: Double, useCelsius: Boolean): String {
    val value = if (useCelsius) (tempF - 32.0) * 5.0 / 9.0 else tempF
    val unit = if (useCelsius) "°C" else "°F"
    return "${kotlin.math.round(value).toInt()}$unit"
}

fun formatShortTemperature(tempF: Double, useCelsius: Boolean): String {
    val value = if (useCelsius) (tempF - 32.0) * 5.0 / 9.0 else tempF
    return "${kotlin.math.round(value).toInt()}°"
}
