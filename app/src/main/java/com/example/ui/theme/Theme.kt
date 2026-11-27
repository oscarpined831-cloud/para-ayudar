package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MediGuiaLightColorScheme = lightColorScheme(
    primary = BotanicalTeal,
    onPrimary = Color.White,
    primaryContainer = EucalyptusMint,
    onPrimaryContainer = DeepForestInk,
    secondary = WarmTerracotta,
    onSecondary = Color.White,
    secondaryContainer = ApricotContainer,
    onSecondaryContainer = DeepAmberInk,
    tertiary = SlateIndigo,
    onTertiary = Color.White,
    tertiaryContainer = SlateIndigoContainer,
    onTertiaryContainer = DeepIndigoInk,
    background = AlabasterCanvas,
    onBackground = CharcoalInk,
    surface = AlabasterCanvas,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedSageText,
    surfaceContainerLowest = PorcelainCard,
    surfaceContainerLow = PorcelainCard,
    surfaceContainer = SoftSageSurface,
    surfaceContainerHigh = Color(0xFFE0EAE6),
    outline = SageOutline,
    outlineVariant = Color(0xFFDDE7E3),
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = Color(0xFF410002)
)

private val MediGuiaDarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = DeepForestInk,
    primaryContainer = DarkMintContainer,
    onPrimaryContainer = EucalyptusMint,
    secondary = WarmPeachDark,
    onSecondary = DeepAmberInk,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = ApricotContainer,
    tertiary = SoftIndigoDark,
    onTertiary = DeepIndigoInk,
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = SlateIndigoContainer,
    background = DarkCanvas,
    onBackground = OffWhiteInk,
    surface = DarkCanvas,
    onSurface = OffWhiteInk,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = SoftGraySage,
    surfaceContainerLowest = Color(0xFF0A110F),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = Color(0xFF263834),
    outline = DarkOutline,
    outlineVariant = Color(0xFF253632),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = AlertCrimsonContainer
)

val MediGuiaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MediGuiaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MediGuiaDarkColorScheme else MediGuiaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MediGuiaTypography,
        shapes = MediGuiaShapes,
        content = content
    )
}
