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

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = MintDeep,
    secondary = AmberAccent,
    onSecondary = Color.White,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = AmberOnContainer,
    tertiary = TealInfo,
    onTertiary = Color.White,
    tertiaryContainer = TealSoft,
    onTertiaryContainer = TealOnContainer,
    background = IvoryBackground,
    onBackground = SlateInk,
    surface = PureSurface,
    onSurface = SlateInk,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = HairlineOutline,
    outlineVariant = HairlineSubtle,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonOnContainer,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBF9),
    surfaceContainer = Color(0xFFF2F5F1),
    surfaceContainerHigh = Color(0xFFECEFE9),
    surfaceContainerHighest = Color(0xFFE4E9E2),
)

private val DarkColors = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF022C1E),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = Color(0xFFB7F4DC),
    secondary = DarkAmber,
    onSecondary = Color(0xFF2B1803),
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = PineDarkBackground,
    onBackground = DarkInk,
    surface = PineDarkSurface,
    onSurface = DarkInk,
    surfaceVariant = PineDarkSurfaceElevated,
    onSurfaceVariant = DarkMuted,
    outline = PineDarkOutline,
    outlineVariant = Color(0xFF24332D),
    error = DarkCrimson,
    onError = Color(0xFF3E0A0A),
    errorContainer = DarkCrimsonContainer,
    onErrorContainer = Color(0xFFFECACA),
    surfaceContainerLowest = Color(0xFF0B110E),
    surfaceContainerLow = PineDarkSurface,
    surfaceContainer = Color(0xFF1A2621),
    surfaceContainerHigh = PineDarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF25352E),
)

val ClassDeskShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClassDeskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ClassDeskShapes,
        content = content
    )
}
