package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = PureWhite,
    primaryContainer = SkyBlueLight,
    onPrimaryContainer = DeepBlueContainer,
    secondary = SkyBlue,
    onSecondary = DarkText,
    secondaryContainer = ColorTokens.SkySoft,
    onSecondaryContainer = DarkText,
    tertiary = SoftPinkDark,
    onTertiary = PureWhite,
    tertiaryContainer = SoftPink,
    onTertiaryContainer = DarkText,
    background = LightBackground,
    onBackground = DarkText,
    surface = PureWhite,
    onSurface = DarkText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedText,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerRedSoft,
    onErrorContainer = DangerRed,
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyBlue,
    onPrimary = DarkBackground,
    primaryContainer = DeepBlueContainer,
    onPrimaryContainer = SkyBlueLight,
    secondary = DeepBlue,
    onSecondary = PureWhite,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkOnBackground,
    tertiary = SoftPink,
    onTertiary = DarkBackground,
    tertiaryContainer = SoftPinkDark,
    onTertiaryContainer = PureWhite,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMutedText,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = ColorTokens.DarkErrorBg,
    onErrorContainer = SoftPink,
)

private object ColorTokens {
    val SkySoft = androidx.compose.ui.graphics.Color(0xFFE5F2FE)
    val DarkErrorBg = androidx.compose.ui.graphics.Color(0xFF4B1B20)
}

val Super27Shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun Super27Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isBangla: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildSuper27Typography(isBangla = isBangla),
        shapes = Super27Shapes,
        content = content,
    )
}
