package com.pratha.vehiwallet.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand: deep teal with an amber accent for fuel. Tonal surfaces follow Material 3 container roles.
val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E69),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBE7),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF4A6360),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8E5),
    onSecondaryContainer = Color(0xFF051F1C),
    tertiary = Color(0xFF8A5000),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE2C2),
    onTertiaryContainer = Color(0xFF2C1600),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF171D1C),
    surface = Color(0xFFF6F8F7),
    onSurface = Color(0xFF171D1C),
    surfaceVariant = Color(0xFFDAE5E2),
    onSurfaceVariant = Color(0xFF4A5654),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F3),
    surfaceContainer = Color(0xFFEAEFEE),
    surfaceContainerHigh = Color(0xFFE4E9E8),
    surfaceContainerHighest = Color(0xFFDEE4E2),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFD5DEDB),
    inverseSurface = Color(0xFF2B3231),
    inverseOnSurface = Color(0xFFECF2F0),
    inversePrimary = Color(0xFF6FD8CF)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF6FD8CF),
    onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF00504C),
    onPrimaryContainer = Color(0xFF8EF4EB),
    secondary = Color(0xFFB1CCC7),
    onSecondary = Color(0xFF1C3532),
    secondaryContainer = Color(0xFF2E4441),
    onSecondaryContainer = Color(0xFFCCE8E3),
    tertiary = Color(0xFFFFB95F),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF6A3B00),
    onTertiaryContainer = Color(0xFFFFDDB8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1514),
    onBackground = Color(0xFFDEE4E2),
    surface = Color(0xFF0F1514),
    onSurface = Color(0xFFDEE4E2),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow = Color(0xFF171D1C),
    surfaceContainer = Color(0xFF1B2120),
    surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303635),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF333B3A),
    inverseSurface = Color(0xFFDEE4E2),
    inverseOnSurface = Color(0xFF2B3231),
    inversePrimary = Color(0xFF0B6E69)
)

/** Status colours Material 3 does not define. */
@Immutable
data class StatusColors(
    val success: Color, val onSuccessContainer: Color, val successContainer: Color,
    val warning: Color, val onWarningContainer: Color, val warningContainer: Color,
    /** Card fill that reads as raised on [androidx.compose.material3.ColorScheme.surface]. */
    val card: Color
)

val LightStatusColors = StatusColors(
    success = Color(0xFF1E7A3A), onSuccessContainer = Color(0xFF00210B), successContainer = Color(0xFFD5F2DC),
    warning = Color(0xFF8A5000), onWarningContainer = Color(0xFF2C1600), warningContainer = Color(0xFFFFEBD1),
    card = Color(0xFFFFFFFF)
)

val DarkStatusColors = StatusColors(
    success = Color(0xFF7FD99A), onSuccessContainer = Color(0xFFD5F2DC), successContainer = Color(0xFF0E3A1D),
    warning = Color(0xFFFFB95F), onWarningContainer = Color(0xFFFFDDB8), warningContainer = Color(0xFF3D2700),
    card = Color(0xFF1A2120)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
