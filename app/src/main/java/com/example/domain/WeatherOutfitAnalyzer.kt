package com.example.domain

import com.example.domain.model.ClothingCategory
import com.example.domain.model.ClothingPiece
import com.example.domain.model.DayPartPlan
import com.example.domain.model.DayWeatherAnalysis
import com.example.domain.model.HourlySlice
import com.example.domain.model.OutfitRecommendation
import com.example.domain.model.OutfitStyle
import com.example.domain.model.RecommendationPriority
import com.example.domain.model.ThermalSensitivity
import com.example.domain.model.WeatherCondition
import com.example.domain.model.formatTemperature
import kotlin.math.roundToInt

object WeatherOutfitAnalyzer {

    fun analyze(
        weather: DayWeatherAnalysis,
        style: OutfitStyle,
        sensitivity: ThermalSensitivity,
        useCelsius: Boolean
    ): OutfitRecommendation {
        val offset = sensitivity.tempOffsetF
        val daytimeSlices = weather.hourlySlices.filter { it.hour24 in 7..21 }
            .ifEmpty { weather.hourlySlices }

        val representativeTempF = if (weather.isToday) {
            (weather.currentFeelsLikeF * 0.45 +
                (daytimeSlices.map { it.feelsLikeF }.average().takeIf { !it.isNaN() }
                    ?: weather.highTempF) * 0.55)
        } else {
            ((weather.highTempF * 0.65) + (weather.lowTempF * 0.35))
        }

        val effectiveTempF = representativeTempF + offset
        val effectiveHighF = weather.highTempF + offset
        val effectiveLowF = weather.lowTempF + offset

        val hasRainRisk = weather.precipProbMax >= 35 ||
            weather.precipSumInches >= 0.04 ||
            weather.condition in setOf(
                WeatherCondition.RAIN,
                WeatherCondition.DRIZZLE,
                WeatherCondition.THUNDERSTORM
            )

        val hasHeavyRainOrStorm = weather.precipProbMax >= 65 ||
            weather.precipSumInches >= 0.20 ||
            weather.condition == WeatherCondition.THUNDERSTORM

        val hasSnowOrIce = weather.condition in setOf(
            WeatherCondition.SNOW,
            WeatherCondition.FREEZING_RAIN
        ) || (hasRainRisk && weather.lowTempF <= 33.0)

        val isWindy = weather.windMph >= 15.0 || weather.windGustsMph >= 25.0
        val isHumidHeat = weather.humidityPercent >= 70 && effectiveHighF >= 74.0
        val isHighSwing = weather.tempSwingF >= 15.0
        val hasHighUv = weather.uvIndexMax >= 6.0
        val hasModerateUv = weather.uvIndexMax >= 3.0

        val rainWindowText = describeRainWindow(daytimeSlices)

        val pieces = mutableListOf<ClothingPiece>()

        // 1. Base / Top
        pieces += buildBaseTop(
            effectiveTempF = effectiveTempF,
            isHumidHeat = isHumidHeat,
            isHighSwing = isHighSwing,
            style = style,
            useCelsius = useCelsius,
            actualHighF = weather.highTempF,
            actualLowF = weather.lowTempF
        )

        // 2. Mid / Outer Layer
        pieces += buildMidOuterLayer(
            effectiveTempF = effectiveTempF,
            effectiveLowF = effectiveLowF,
            hasRainRisk = hasRainRisk,
            hasHeavyRainOrStorm = hasHeavyRainOrStorm,
            hasSnowOrIce = hasSnowOrIce,
            isWindy = isWindy,
            isHighSwing = isHighSwing,
            windGustsMph = weather.windGustsMph,
            rainWindowText = rainWindowText,
            style = style,
            useCelsius = useCelsius,
            actualLowF = weather.lowTempF,
            tempSwingF = weather.tempSwingF
        )

        // 3. Bottoms
        pieces += buildBottoms(
            effectiveTempF = effectiveTempF,
            effectiveHighF = effectiveHighF,
            hasRainRisk = hasRainRisk,
            hasSnowOrIce = hasSnowOrIce,
            isHumidHeat = isHumidHeat,
            style = style,
            useCelsius = useCelsius
        )

        // 4. Footwear
        pieces += buildFootwear(
            effectiveTempF = effectiveTempF,
            hasRainRisk = hasRainRisk,
            hasHeavyRainOrStorm = hasHeavyRainOrStorm,
            hasSnowOrIce = hasSnowOrIce,
            style = style
        )

        // 5. Smart Accessories
        pieces += buildAccessories(
            effectiveLowF = effectiveLowF,
            hasRainRisk = hasRainRisk,
            hasSnowOrIce = hasSnowOrIce,
            isWindy = isWindy,
            hasModerateUv = hasModerateUv,
            hasHighUv = hasHighUv,
            uvIndexMax = weather.uvIndexMax,
            precipProbMax = weather.precipProbMax,
            rainWindowText = rainWindowText,
            style = style
        )

        val dayPartPlans = buildDayPartPlans(
            slices = weather.hourlySlices,
            offset = offset,
            style = style,
            useCelsius = useCelsius
        )

        val checklist = buildPackingChecklist(
            weather = weather,
            hasRainRisk = hasRainRisk,
            hasSnowOrIce = hasSnowOrIce,
            isHighSwing = isHighSwing,
            hasModerateUv = hasModerateUv,
            hasHighUv = hasHighUv,
            rainWindowText = rainWindowText,
            useCelsius = useCelsius
        )

        val headline = buildHeadline(
            effectiveTempF = effectiveTempF,
            hasRainRisk = hasRainRisk,
            hasSnowOrIce = hasSnowOrIce,
            isWindy = isWindy,
            isHighSwing = isHighSwing,
            style = style
        )

        val layeringStrategy = when {
            hasSnowOrIce -> "3-Layer Thermal Shield"
            hasHeavyRainOrStorm -> "Waterproof Shell System"
            isHighSwing -> "Modular Peelable Layers"
            effectiveTempF < 50.0 -> "Insulated Core + Outer"
            effectiveTempF in 50.0..68.0 -> "Light Breathable 2-Layer"
            else -> "Single Airy Layer"
        }

        val summary = buildSummary(
            weather = weather,
            effectiveTempF = effectiveTempF,
            hasRainRisk = hasRainRisk,
            hasSnowOrIce = hasSnowOrIce,
            isHighSwing = isHighSwing,
            isWindy = isWindy,
            isHumidHeat = isHumidHeat,
            rainWindowText = rainWindowText,
            useCelsius = useCelsius
        )

        return OutfitRecommendation(
            headline = headline,
            summary = summary,
            layeringStrategy = layeringStrategy,
            pieces = pieces,
            dayPartPlans = dayPartPlans,
            packingChecklist = checklist
        )
    }

    private fun buildBaseTop(
        effectiveTempF: Double,
        isHumidHeat: Boolean,
        isHighSwing: Boolean,
        style: OutfitStyle,
        useCelsius: Boolean,
        actualHighF: Double,
        actualLowF: Double
    ): ClothingPiece {
        val highStr = formatTemperature(actualHighF, useCelsius)
        val lowStr = formatTemperature(actualLowF, useCelsius)

        return when {
            effectiveTempF < 36.0 -> ClothingPiece(
                category = ClothingCategory.BASE_TOP,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Thermal Waffle Henley or Merino Long-Sleeve"
                    OutfitStyle.SMART_WORK -> "Fine Merino Knit Sweater over Cotton Dress Shirt"
                    OutfitStyle.ACTIVE -> "Moisture-Wicking Thermal Base Layer Top"
                },
                fabricTip = "200g merino wool or brushed synthetic traps warmth without bulk.",
                weatherReason = "Freezing low near $lowStr",
                priority = RecommendationPriority.ESSENTIAL
            )
            effectiveTempF < 54.0 -> ClothingPiece(
                category = ClothingCategory.BASE_TOP,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Midweight Long-Sleeve Tee or Oxford Shirt"
                    OutfitStyle.SMART_WORK -> "Crisp Poplin Button-Down or Light Cashmere Knit"
                    OutfitStyle.ACTIVE -> "Long-Sleeve Breathable Tech Half-Zip"
                },
                fabricTip = "Combed cotton or lightweight merino keeps you comfortable indoors and out.",
                weatherReason = "Cool daytime average (high $highStr)",
                priority = RecommendationPriority.ESSENTIAL
            )
            effectiveTempF < 70.0 -> ClothingPiece(
                category = ClothingCategory.BASE_TOP,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Soft Cotton Crewneck Tee or Chambray Shirt"
                    OutfitStyle.SMART_WORK -> "Breathable Cotton Blouse or Tailored Polo"
                    OutfitStyle.ACTIVE -> "Lightweight Performance Jersey Tee"
                },
                fabricTip = if (isHighSwing) {
                    "Choose a short-sleeve or rolled-cuff base so you can peel off outer layers at $highStr."
                } else {
                    "Medium-weight cotton jersey breathes easily in mild conditions."
                },
                weatherReason = if (isHighSwing) "Swings from $lowStr to $highStr" else "Mild $highStr peak",
                priority = RecommendationPriority.ESSENTIAL
            )
            else -> ClothingPiece(
                category = ClothingCategory.BASE_TOP,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> if (isHumidHeat) "Airy Linen Camp Shirt or Sleeveless Top" else "Lightweight Pima Cotton Tee"
                    OutfitStyle.SMART_WORK -> "Short-Sleeve Linen-Blend Shirt or Sleeveless Shell"
                    OutfitStyle.ACTIVE -> "Ultralight Mesh-Ventilated Running Singlet or Tee"
                },
                fabricTip = if (isHumidHeat) {
                    "Linen, Tencel, or technical poly-mesh prevents clinging in sticky humidity."
                } else {
                    "Light colors reflect sun heat and keep airflow steady."
                },
                weatherReason = if (isHumidHeat) "Warm $highStr + humid air" else "Warm $highStr afternoon",
                priority = RecommendationPriority.ESSENTIAL
            )
        }
    }

    private fun buildMidOuterLayer(
        effectiveTempF: Double,
        effectiveLowF: Double,
        hasRainRisk: Boolean,
        hasHeavyRainOrStorm: Boolean,
        hasSnowOrIce: Boolean,
        isWindy: Boolean,
        isHighSwing: Boolean,
        windGustsMph: Double,
        rainWindowText: String?,
        style: OutfitStyle,
        useCelsius: Boolean,
        actualLowF: Double,
        tempSwingF: Double
    ): ClothingPiece {
        val lowStr = formatTemperature(actualLowF, useCelsius)
        val swingDelta = if (useCelsius) "${(tempSwingF * 5.0 / 9.0).roundToInt()}°C" else "${tempSwingF.roundToInt()}°F"

        return when {
            hasSnowOrIce || effectiveTempF < 36.0 -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Insulated Down Parka + Fleece Mid-Layer"
                    OutfitStyle.SMART_WORK -> "Wool Overcoat over Quilted Packable Vest"
                    OutfitStyle.ACTIVE -> "Windproof Insulated Softshell Jacket"
                },
                fabricTip = "Pair an insulating fleece or wool mid-layer under a wind-sealed outer coat.",
                weatherReason = if (hasSnowOrIce) "Snow/ice & near-freezing air" else "Sub-36°F chill ($lowStr low)",
                priority = RecommendationPriority.ESSENTIAL
            )
            hasHeavyRainOrStorm -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Seam-Sealed Hooded Rain Jacket"
                    OutfitStyle.SMART_WORK -> "Water-Repellent Belted Trench Coat"
                    OutfitStyle.ACTIVE -> "Breathable Waterproof Shell (2.5-Layer)"
                },
                fabricTip = "Look for taped seams and underarm vents so you stay dry without overheating.",
                weatherReason = rainWindowText ?: "High chance of steady rain",
                priority = RecommendationPriority.ESSENTIAL
            )
            effectiveTempF < 55.0 -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> if (hasRainRisk) "Water-Resistant Waxed or Nylon Utility Jacket" else "Quilted Bomber or Wool Flannel Overshirt"
                    OutfitStyle.SMART_WORK -> "Structured Blazer or Light Trench Coat"
                    OutfitStyle.ACTIVE -> "Packable Windbreaker over Fleece Pullover"
                },
                fabricTip = if (isWindy) {
                    "Tightly woven nylon or wool blocks ${windGustsMph.roundToInt()} mph gusts."
                } else {
                    "Front-zip or button outer lets you vent quickly indoors."
                },
                weatherReason = if (isWindy) "Brisk air + ${windGustsMph.roundToInt()} mph gusts" else "Cool $lowStr morning/evening",
                priority = RecommendationPriority.ESSENTIAL
            )
            hasRainRisk || isWindy -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> if (hasRainRisk) "Packable Anorak or Light Rain Shell" else "Light Windbreaker or Denim Jacket"
                    OutfitStyle.SMART_WORK -> "Unlined Trench or Water-Resistant Mac Coat"
                    OutfitStyle.ACTIVE -> "Ultralight Packable Wind & Rain Shell"
                },
                fabricTip = "DWR-coated shell folds small into a tote or backpack when skies clear.",
                weatherReason = if (hasRainRisk) (rainWindowText ?: "Passing showers expected") else "Gusts up to ${windGustsMph.roundToInt()} mph",
                priority = RecommendationPriority.RECOMMENDED
            )
            effectiveLowF < 60.0 || isHighSwing -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Lightweight Zip Hoodie or Cotton Cardigan"
                    OutfitStyle.SMART_WORK -> "Unstructured Linen-Wool Blazer or Fine Cardigan"
                    OutfitStyle.ACTIVE -> "Packable Track Jacket"
                },
                fabricTip = "Easy tie-around-waist or carry layer for cooler morning & sunset hours.",
                weatherReason = if (isHighSwing) "$swingDelta temp swing (low $lowStr)" else "Cooler $lowStr start/end",
                priority = RecommendationPriority.RECOMMENDED
            )
            else -> ClothingPiece(
                category = ClothingCategory.MID_OUTER,
                itemName = "No Heavy Outer Layer Needed",
                fabricTip = "Pack an ultralight linen overshirt only if you expect strong indoor A/C.",
                weatherReason = "Warm low of $lowStr all day",
                priority = RecommendationPriority.OPTIONAL
            )
        }
    }

    private fun buildBottoms(
        effectiveTempF: Double,
        effectiveHighF: Double,
        hasRainRisk: Boolean,
        hasSnowOrIce: Boolean,
        isHumidHeat: Boolean,
        style: OutfitStyle,
        useCelsius: Boolean
    ): ClothingPiece {
        val highStr = formatTemperature(effectiveHighF, useCelsius)
        return when {
            hasSnowOrIce || effectiveTempF < 38.0 -> ClothingPiece(
                category = ClothingCategory.BOTTOMS,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Heavyweight Jeans or Fleece-Lined Pants"
                    OutfitStyle.SMART_WORK -> "Wool Flannel Trousers (with Thermal Tights)"
                    OutfitStyle.ACTIVE -> "Brushed Thermal Running Tights or Wind Pants"
                },
                fabricTip = "Double-layering with thin merino leggings makes freezing commutes effortless.",
                weatherReason = "Protects legs in sub-40°F air",
                priority = RecommendationPriority.ESSENTIAL
            )
            effectiveTempF < 68.0 || hasRainRisk -> ClothingPiece(
                category = ClothingCategory.BOTTOMS,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> if (hasRainRisk) "Quick-Dry Stretch Chinos or Dark Denim" else "Straight-Fit Jeans or Twill Chinos"
                    OutfitStyle.SMART_WORK -> "Tailored Wool-Blend or Stretch Trousers"
                    OutfitStyle.ACTIVE -> "Water-Repellent Tapered Joggers"
                },
                fabricTip = if (hasRainRisk) {
                    "Nylon-blend or darker cuffs hide splashes and dry twice as fast as raw denim."
                } else {
                    "Midweight twill or denim balances breeze protection and breathability."
                },
                weatherReason = if (hasRainRisk) "Splash protection for wet streets" else "Comfortable for $highStr peak",
                priority = RecommendationPriority.ESSENTIAL
            )
            else -> ClothingPiece(
                category = ClothingCategory.BOTTOMS,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> if (isHumidHeat) "Breathable Linen Shorts or Relaxed Cropped Pants" else "Chino Shorts or Lightweight Linen Trousers"
                    OutfitStyle.SMART_WORK -> "Lightweight Tropical Wool or Linen-Blend Trousers"
                    OutfitStyle.ACTIVE -> "Split-Hem Running Shorts or Cooling Leggings"
                },
                fabricTip = "Loose weaves let heat escape; skip heavy 14oz denim today.",
                weatherReason = "Breathable fit for warm weather",
                priority = RecommendationPriority.ESSENTIAL
            )
        }
    }

    private fun buildFootwear(
        effectiveTempF: Double,
        hasRainRisk: Boolean,
        hasHeavyRainOrStorm: Boolean,
        hasSnowOrIce: Boolean,
        style: OutfitStyle
    ): ClothingPiece {
        return when {
            hasSnowOrIce -> ClothingPiece(
                category = ClothingCategory.FOOTWEAR,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Insulated Lug-Sole Winter Boots"
                    OutfitStyle.SMART_WORK -> "Weatherproof Leather Boots with Rubber Lug Soles"
                    OutfitStyle.ACTIVE -> "Waterproof Gore-Tex Trail Shoes + Wool Socks"
                },
                fabricTip = "Deep rubber tread and merino socks keep toes dry and steady on slush.",
                weatherReason = "Traction for snow & icy patches",
                priority = RecommendationPriority.ESSENTIAL
            )
            hasHeavyRainOrStorm -> ClothingPiece(
                category = ClothingCategory.FOOTWEAR,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Waterproof Chelsea Boots or Sealed Sneakers"
                    OutfitStyle.SMART_WORK -> "Storm-Welted Leather Boots or Treated Loafers"
                    OutfitStyle.ACTIVE -> "Waterproof Trail Runners"
                },
                fabricTip = "Avoid suede, canvas, or open-mesh uppers that soak through on puddles.",
                weatherReason = "Keeps feet dry in heavy rain",
                priority = RecommendationPriority.ESSENTIAL
            )
            hasRainRisk -> ClothingPiece(
                category = ClothingCategory.FOOTWEAR,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Leather Sneakers or Water-Resistant Boots"
                    OutfitStyle.SMART_WORK -> "Polished Leather Derbies or Ankle Boots"
                    OutfitStyle.ACTIVE -> "DWR-Treated Running Shoes"
                },
                fabricTip = "Closed leather or treated synthetic shrugs off damp sidewalks.",
                weatherReason = "Wet pavement precaution",
                priority = RecommendationPriority.ESSENTIAL
            )
            effectiveTempF >= 76.0 -> ClothingPiece(
                category = ClothingCategory.FOOTWEAR,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Breathable Canvas Sneakers or Cushioned Sandals"
                    OutfitStyle.SMART_WORK -> "Unlined Suede Loafers or Breathable Flats"
                    OutfitStyle.ACTIVE -> "Engineered-Mesh Running Sneakers"
                },
                fabricTip = "Pair with no-show moisture-wicking socks to stay blister-free.",
                weatherReason = "Max airflow in warm temps",
                priority = RecommendationPriority.ESSENTIAL
            )
            else -> ClothingPiece(
                category = ClothingCategory.FOOTWEAR,
                itemName = when (style) {
                    OutfitStyle.CASUAL -> "Everyday Leather or Knit Sneakers"
                    OutfitStyle.SMART_WORK -> "Loafers, Oxfords, or Sleek Ankle Boots"
                    OutfitStyle.ACTIVE -> "Cushioned All-Surface Trainers"
                },
                fabricTip = "Midweight cotton or merino crew socks complete the comfort balance.",
                weatherReason = "Dry pavement & mild temps",
                priority = RecommendationPriority.ESSENTIAL
            )
        }
    }

    private fun buildAccessories(
        effectiveLowF: Double,
        hasRainRisk: Boolean,
        hasSnowOrIce: Boolean,
        isWindy: Boolean,
        hasModerateUv: Boolean,
        hasHighUv: Boolean,
        uvIndexMax: Double,
        precipProbMax: Int,
        rainWindowText: String?,
        style: OutfitStyle
    ): List<ClothingPiece> {
        val list = mutableListOf<ClothingPiece>()

        if (hasRainRisk && !hasSnowOrIce) {
            list += ClothingPiece(
                category = ClothingCategory.ACCESSORIES,
                itemName = if (isWindy) "Vented Wind-Resistant Compact Umbrella" else "Compact Folding Umbrella",
                fabricTip = "A wind-vented canopy prevents inversion during sudden gusts.",
                weatherReason = rainWindowText ?: "$precipProbMax% peak rain chance",
                priority = if (precipProbMax >= 55) RecommendationPriority.ESSENTIAL else RecommendationPriority.RECOMMENDED
            )
        }

        if (hasSnowOrIce || effectiveLowF < 36.0) {
            list += ClothingPiece(
                category = ClothingCategory.ACCESSORIES,
                itemName = when (style) {
                    OutfitStyle.SMART_WORK -> "Cashmere Scarf & Leather Tech-Tip Gloves"
                    OutfitStyle.ACTIVE -> "Thermal Earband / Beanie & Lightweight Running Gloves"
                    OutfitStyle.CASUAL -> "Knit Beanie, Scarf & Touchscreen Gloves"
                },
                fabricTip = "Covering ears and wrists boosts perceived warmth by up to 5°F.",
                weatherReason = "Freezing temperatures",
                priority = RecommendationPriority.ESSENTIAL
            )
        }

        if (hasHighUv) {
            list += ClothingPiece(
                category = ClothingCategory.ACCESSORIES,
                itemName = when (style) {
                    OutfitStyle.SMART_WORK -> "UV400 Sunglasses + Broad-Spectrum SPF 30+"
                    OutfitStyle.ACTIVE -> "Breathable Visor/Cap, Sport Sunglasses & SPF 50"
                    OutfitStyle.CASUAL -> "Baseball Cap or Sun Hat, Sunglasses & SPF 30+"
                },
                fabricTip = "Reapply sunscreen before peak midday sun (11 AM – 3 PM).",
                weatherReason = "High UV index (${uvIndexMax.roundToInt()})",
                priority = RecommendationPriority.ESSENTIAL
            )
        } else if (hasModerateUv) {
            list += ClothingPiece(
                category = ClothingCategory.ACCESSORIES,
                itemName = "Polarized UV400 Sunglasses",
                fabricTip = "Reduces eye strain during bright midday commutes.",
                weatherReason = "Moderate UV (${uvIndexMax.roundToInt()})",
                priority = RecommendationPriority.RECOMMENDED
            )
        }

        if (list.isEmpty()) {
            list += ClothingPiece(
                category = ClothingCategory.ACCESSORIES,
                itemName = "Everyday Crossbody Bag or Tote",
                fabricTip = "Handy for stashing your outer layer if temperatures climb midday.",
                weatherReason = "Low weather hazard day",
                priority = RecommendationPriority.OPTIONAL
            )
        }

        return list
    }

    private fun buildDayPartPlans(
        slices: List<HourlySlice>,
        offset: Double,
        style: OutfitStyle,
        useCelsius: Boolean
    ): List<DayPartPlan> {
        val periods = listOf(
            Triple("Morning", "6 AM – 11 AM", 6..11),
            Triple("Afternoon", "12 PM – 4 PM", 12..16),
            Triple("Evening", "5 PM – 10 PM", 17..22)
        )

        return periods.mapNotNull { (title, window, range) ->
            val bucket = slices.filter { it.hour24 in range }
            if (bucket.isEmpty()) return@mapNotNull null

            val low = bucket.minOf { it.tempF }
            val high = bucket.maxOf { it.tempF }
            val avgEffective = bucket.map { it.feelsLikeF + offset }.average()
            val maxRain = bucket.maxOf { it.precipProbability }
            val dominantCondition = bucket
                .groupingBy { it.condition }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key ?: WeatherCondition.PARTLY_CLOUDY

            val rainNote = if (maxRain >= 40) " Keep rain protection handy ($maxRain% chance)." else ""
            val guidance = when {
                avgEffective < 38.0 -> "Bundle up with full coat, base layer, and warm accessories.$rainNote"
                avgEffective < 55.0 -> "Keep your outer jacket or knit sweater zipped up.$rainNote"
                avgEffective < 70.0 -> when (style) {
                    OutfitStyle.SMART_WORK -> "Comfortable in base shirt; add light blazer if breezy.$rainNote"
                    else -> "Ideal for a light overshirt or single long-sleeve layer.$rainNote"
                }
                else -> "Best in breathable single layer; stay hydrated in ${formatTemperature(high, useCelsius)} peak.$rainNote"
            }

            DayPartPlan(
                periodTitle = title,
                timeWindow = window,
                lowTempF = low,
                highTempF = high,
                condition = dominantCondition,
                layerGuidance = guidance
            )
        }
    }

    private fun buildPackingChecklist(
        weather: DayWeatherAnalysis,
        hasRainRisk: Boolean,
        hasSnowOrIce: Boolean,
        isHighSwing: Boolean,
        hasModerateUv: Boolean,
        hasHighUv: Boolean,
        rainWindowText: String?,
        useCelsius: Boolean
    ): List<String> {
        val items = mutableListOf<String>()
        if (hasRainRisk && !hasSnowOrIce) {
            items += "Umbrella or hooded shell (${rainWindowText ?: "${weather.precipProbMax}% rain chance"})"
        }
        if (hasSnowOrIce) {
            items += "Warm gloves & extra pair of dry wool socks"
        }
        if (isHighSwing) {
            val lowStr = formatTemperature(weather.lowTempF, useCelsius)
            val highStr = formatTemperature(weather.highTempF, useCelsius)
            items += "Peelable mid-layer for the $lowStr to $highStr swing"
        }
        if (hasHighUv) {
            items += "Sunglasses, hat & SPF 30+ (UV ${weather.uvIndexMax.roundToInt()})"
        } else if (hasModerateUv) {
            items += "Sunglasses for midday glare"
        }
        if (weather.windGustsMph >= 24.0) {
            items += "Wind-blocking outer zip (gusts up to ${weather.windGustsMph.roundToInt()} mph)"
        }
        if (weather.highTempF >= 78.0) {
            items += "Refillable water bottle for warm afternoon"
        }
        if (items.isEmpty()) {
            items += "Light tote or backpack for hands-free errands"
        }
        return items
    }

    private fun buildHeadline(
        effectiveTempF: Double,
        hasRainRisk: Boolean,
        hasSnowOrIce: Boolean,
        isWindy: Boolean,
        isHighSwing: Boolean,
        style: OutfitStyle
    ): String {
        val prefix = when {
            hasSnowOrIce -> "Insulated Winter Armor"
            hasRainRisk && effectiveTempF < 55.0 -> "Cool & Rain-Shielded"
            hasRainRisk -> "Breezy Rain-Ready"
            isWindy && effectiveTempF < 60.0 -> "Windproof Comfort Layers"
            isHighSwing -> "Adaptive All-Day Layers"
            effectiveTempF < 40.0 -> "Crisp Cold-Weather Warmth"
            effectiveTempF < 58.0 -> "Cozy Transitional Fit"
            effectiveTempF < 74.0 -> "Effortless Mild-Day Look"
            else -> "Light & Sun-Ready"
        }
        return when (style) {
            OutfitStyle.CASUAL -> prefix
            OutfitStyle.SMART_WORK -> "$prefix (Polished)"
            OutfitStyle.ACTIVE -> "$prefix (Active)"
        }
    }

    private fun buildSummary(
        weather: DayWeatherAnalysis,
        effectiveTempF: Double,
        hasRainRisk: Boolean,
        hasSnowOrIce: Boolean,
        isHighSwing: Boolean,
        isWindy: Boolean,
        isHumidHeat: Boolean,
        rainWindowText: String?,
        useCelsius: Boolean
    ): String {
        val highStr = formatTemperature(weather.highTempF, useCelsius)
        val lowStr = formatTemperature(weather.lowTempF, useCelsius)
        val parts = mutableListOf<String>()

        parts += "Expect a low of $lowStr and a high of $highStr (${weather.condition.label.lowercase()})."

        if (isHighSwing) {
            parts += "Because temperatures shift significantly across the day, modular layers you can shed or add are essential."
        }
        if (hasSnowOrIce) {
            parts += "Prioritize insulated outerwear and high-traction waterproof footwear."
        } else if (hasRainRisk) {
            parts += (rainWindowText ?: "Wet weather is likely") + ", so pick water-resistant fabrics and closed shoes."
        }
        if (isWindy) {
            parts += "Breezy gusts up to ${weather.windGustsMph.roundToInt()} mph will make exposed areas feel cooler."
        }
        if (isHumidHeat) {
            parts += "High humidity (${weather.humidityPercent}%) favors loose, moisture-wicking weaves."
        } else if (effectiveTempF >= 75.0) {
            parts += "Stick to light, breathable silhouettes to stay cool."
        }

        return parts.joinToString(" ")
    }

    private fun describeRainWindow(slices: List<HourlySlice>): String? {
        val rainyHours = slices.filter {
            it.precipProbability >= 40 || it.precipInches >= 0.01 ||
                it.condition in setOf(WeatherCondition.RAIN, WeatherCondition.DRIZZLE, WeatherCondition.THUNDERSTORM)
        }
        if (rainyHours.isEmpty()) return null
        val first = rainyHours.first().timeLabel
        val last = rainyHours.last().timeLabel
        return if (first == last) {
            "Shower chance peaks around $first"
        } else {
            "Rain window $first – $last"
        }
    }
}
