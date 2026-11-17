package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZipWearLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = PureWhite,
    primaryContainer = CyanIce,
    onPrimaryContainer = PureBlack,
    secondary = CyanPrimary,
    onSecondary = PureWhite,
    secondaryContainer = LightGreyVariant,
    onSecondaryContainer = CharcoalBlack,
    tertiary = CharcoalBlack,
    onTertiary = PureWhite,
    tertiaryContainer = CyanMist,
    onTertiaryContainer = PureBlack,
    background = CoolWhiteBackground,
    onBackground = PureBlack,
    surface = PureWhite,
    onSurface = PureBlack,
    surfaceVariant = LightGreyVariant,
    onSurfaceVariant = SlateGrey,
    outline = MediumGrey,
    outlineVariant = LightGreyBorder,
    error = CharcoalBlack,
    onError = PureWhite,
    errorContainer = LightGreyVariant,
    onErrorContainer = PureBlack
)

private val ZipWearDarkColorScheme = darkColorScheme(
    primary = CyanBright,
    onPrimary = PureBlack,
    primaryContainer = CyanDarkSurface,
    onPrimaryContainer = CyanIce,
    secondary = CyanPrimary,
    onSecondary = PureBlack,
    secondaryContainer = DarkGreyVariant,
    onSecondaryContainer = PureWhite,
    tertiary = SilverGrey,
    onTertiary = PureBlack,
    tertiaryContainer = DarkGreyVariant,
    onTertiaryContainer = CyanBright,
    background = PureBlack,
    onBackground = PureWhite,
    surface = DarkGreySurface,
    onSurface = PureWhite,
    surfaceVariant = DarkGreyVariant,
    onSurfaceVariant = SilverGrey,
    outline = SlateGrey,
    outlineVariant = DarkGreyVariant,
    error = CyanBright,
    onError = PureBlack,
    errorContainer = DarkGreyVariant,
    onErrorContainer = PureWhite
)

val ZipWearShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ZipWearTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZipWearDarkColorScheme else ZipWearLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZipWearTypography,
        shapes = ZipWearShapes,
        content = content
    )
}
