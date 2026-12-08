package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class DriveWorkExtendedColors(
    val profit: Color,
    val profitContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val telemetry: Color,
    val telemetryContainer: Color,
    val cardBorder: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color
)

val LocalDriveWorkColors = staticCompositionLocalOf {
    DriveWorkExtendedColors(
        profit = EmeraldSignal,
        profitContainer = EmeraldContainerDark,
        expense = CoralExpense,
        expenseContainer = CoralContainerDark,
        telemetry = SkyTelemetry,
        telemetryContainer = SkyContainerDark,
        cardBorder = CockpitBorder,
        heroScrimStart = CockpitNavy,
        heroScrimEnd = CockpitVoid
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = AmberPulse,
    onPrimary = OnAmberDark,
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = AmberPulseBright,
    secondary = EmeraldSignal,
    onSecondary = OnEmeraldDark,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldSignal,
    tertiary = SkyTelemetry,
    onTertiary = CockpitVoid,
    tertiaryContainer = SkyContainerDark,
    onTertiaryContainer = SkyTelemetry,
    background = CockpitVoid,
    onBackground = TextPrimaryDark,
    surface = CockpitNavy,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitSurface,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = CockpitVoid,
    surfaceContainerLow = CockpitNavy,
    surfaceContainer = CockpitSurface,
    surfaceContainerHigh = CockpitSurfaceHigh,
    surfaceContainerHighest = CockpitBorder,
    outline = CockpitBorder,
    outlineVariant = CockpitSurfaceHigh,
    error = CoralExpense,
    onError = Color.White,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralExpense
)

private val LightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = Color.White,
    primaryContainer = AmberContainerLight,
    onPrimaryContainer = OnAmberContainerLight,
    secondary = EmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = OnEmeraldContainerLight,
    tertiary = SkyDeep,
    onTertiary = Color.White,
    tertiaryContainer = SkyContainerLight,
    onTertiaryContainer = SkyDeep,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightBg,
    surfaceContainer = DaylightSurface,
    surfaceContainerHigh = DaylightSurfaceVariant,
    surfaceContainerHighest = DaylightBorder,
    outline = DaylightBorder,
    outlineVariant = DaylightSurfaceVariant,
    error = CoralDeep,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralDeep
)

private val DarkExtendedColors = DriveWorkExtendedColors(
    profit = EmeraldSignal,
    profitContainer = EmeraldContainerDark,
    expense = CoralExpense,
    expenseContainer = CoralContainerDark,
    telemetry = SkyTelemetry,
    telemetryContainer = SkyContainerDark,
    cardBorder = CockpitBorder,
    heroScrimStart = CockpitNavy.copy(alpha = 0.65f),
    heroScrimEnd = CockpitVoid
)

private val LightExtendedColors = DriveWorkExtendedColors(
    profit = EmeraldDeep,
    profitContainer = EmeraldContainerLight,
    expense = CoralDeep,
    expenseContainer = CoralContainerLight,
    telemetry = SkyDeep,
    telemetryContainer = SkyContainerLight,
    cardBorder = DaylightBorder,
    heroScrimStart = CockpitNavy.copy(alpha = 0.55f),
    heroScrimEnd = CockpitNavy.copy(alpha = 0.92f)
)

val DriveWorkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DriveWorkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalDriveWorkColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = DriveWorkShapes,
            content = content
        )
    }
}
