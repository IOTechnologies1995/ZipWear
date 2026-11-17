package com.example

import com.example.domain.WeatherOutfitAnalyzer
import com.example.domain.model.ClothingCategory
import com.example.domain.model.DayWeatherAnalysis
import com.example.domain.model.HourlySlice
import com.example.domain.model.OutfitStyle
import com.example.domain.model.ThermalSensitivity
import com.example.domain.model.WeatherCondition
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherOutfitAnalyzerTest {

    @Test
    fun `freezing snowy weather recommends insulated coat, winter boots, and gloves`() {
        val weather = sampleDay(
            currentTempF = 24.0,
            feelsLikeF = 16.0,
            highTempF = 29.0,
            lowTempF = 18.0,
            precipProbMax = 80,
            precipSumInches = 0.45,
            windMph = 16.0,
            windGustsMph = 27.0,
            uvIndexMax = 2.0,
            humidity = 78,
            condition = WeatherCondition.SNOW
        )

        val result = WeatherOutfitAnalyzer.analyze(
            weather = weather,
            style = OutfitStyle.CASUAL,
            sensitivity = ThermalSensitivity.BALANCED,
            useCelsius = false
        )

        val outer = result.pieces.first { it.category == ClothingCategory.MID_OUTER }
        val footwear = result.pieces.first { it.category == ClothingCategory.FOOTWEAR }
        val accessories = result.pieces.filter { it.category == ClothingCategory.ACCESSORIES }

        assertTrue(outer.itemName.contains("Parka", ignoreCase = true))
        assertTrue(footwear.itemName.contains("Winter Boots", ignoreCase = true))
        assertTrue(accessories.any { it.itemName.contains("Gloves", ignoreCase = true) })
        assertTrue(result.layeringStrategy.contains("Thermal", ignoreCase = true))
    }

    @Test
    fun `rainy mild swing day recommends waterproof shell, umbrella, and layered guidance`() {
        val weather = sampleDay(
            currentTempF = 58.0,
            feelsLikeF = 56.0,
            highTempF = 66.0,
            lowTempF = 47.0,
            precipProbMax = 75,
            precipSumInches = 0.35,
            windMph = 14.0,
            windGustsMph = 24.0,
            uvIndexMax = 4.0,
            humidity = 80,
            condition = WeatherCondition.RAIN
        )

        val result = WeatherOutfitAnalyzer.analyze(
            weather = weather,
            style = OutfitStyle.SMART_WORK,
            sensitivity = ThermalSensitivity.BALANCED,
            useCelsius = false
        )

        val outer = result.pieces.first { it.category == ClothingCategory.MID_OUTER }
        val accessories = result.pieces.filter { it.category == ClothingCategory.ACCESSORIES }

        assertTrue(outer.itemName.contains("Trench", ignoreCase = true))
        assertTrue(accessories.any { it.itemName.contains("Umbrella", ignoreCase = true) })
        assertTrue(result.dayPartPlans.size == 3)
    }

    @Test
    fun `hot humid high UV day recommends airy fabrics and sun protection`() {
        val weather = sampleDay(
            currentTempF = 88.0,
            feelsLikeF = 94.0,
            highTempF = 92.0,
            lowTempF = 76.0,
            precipProbMax = 10,
            precipSumInches = 0.0,
            windMph = 6.0,
            windGustsMph = 10.0,
            uvIndexMax = 9.0,
            humidity = 78,
            condition = WeatherCondition.CLEAR
        )

        val result = WeatherOutfitAnalyzer.analyze(
            weather = weather,
            style = OutfitStyle.CASUAL,
            sensitivity = ThermalSensitivity.BALANCED,
            useCelsius = false
        )

        val base = result.pieces.first { it.category == ClothingCategory.BASE_TOP }
        val accessories = result.pieces.filter { it.category == ClothingCategory.ACCESSORIES }

        assertTrue(base.itemName.contains("Linen", ignoreCase = true))
        assertTrue(accessories.any { it.itemName.contains("SPF", ignoreCase = true) })
    }

    private fun sampleDay(
        currentTempF: Double,
        feelsLikeF: Double,
        highTempF: Double,
        lowTempF: Double,
        precipProbMax: Int,
        precipSumInches: Double,
        windMph: Double,
        windGustsMph: Double,
        uvIndexMax: Double,
        humidity: Int,
        condition: WeatherCondition
    ): DayWeatherAnalysis {
        val slices = listOf(8, 13, 18).map { hour ->
            HourlySlice(
                hour24 = hour,
                timeLabel = if (hour < 12) "$hour AM" else "${hour - 12} PM",
                tempF = when (hour) {
                    8 -> lowTempF
                    13 -> highTempF
                    else -> (lowTempF + highTempF) / 2.0
                },
                feelsLikeF = feelsLikeF,
                precipProbability = precipProbMax,
                precipInches = precipSumInches / 3.0,
                windMph = windMph,
                uvIndex = uvIndexMax,
                condition = condition
            )
        }

        return DayWeatherAnalysis(
            zipCode = "10001",
            locationName = "New York",
            regionLabel = "NY",
            dateLabel = "Today",
            isToday = true,
            currentTempF = currentTempF,
            currentFeelsLikeF = feelsLikeF,
            highTempF = highTempF,
            lowTempF = lowTempF,
            tempSwingF = highTempF - lowTempF,
            humidityPercent = humidity,
            windMph = windMph,
            windGustsMph = windGustsMph,
            uvIndexMax = uvIndexMax,
            precipProbMax = precipProbMax,
            precipSumInches = precipSumInches,
            condition = condition,
            isDaylight = true,
            sunriseTime = "06:45",
            sunsetTime = "16:40",
            hourlySlices = slices,
            analysisBadges = emptyList()
        )
    }
}
