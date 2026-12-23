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

private val FolioLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = ImageEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ImageEmeraldTintLight,
    onTertiaryContainer = Color(0xFF0A3B2B),
    background = PaperCanvas,
    onBackground = InkPrimary,
    surface = PaperCanvas,
    onSurface = InkPrimary,
    surfaceVariant = ParchmentContainer,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PaperElevated,
    surfaceContainerLow = Color(0xFFF6F3ED),
    surfaceContainer = ParchmentContainer,
    surfaceContainerHigh = ParchmentHigh,
    surfaceContainerHighest = Color(0xFFE0D9CC),
    outline = WarmOutline,
    outlineVariant = WarmOutlineSubtle,
    error = PdfRed,
    onError = Color.White,
    errorContainer = PdfRedTintLight,
    onErrorContainer = OnTerracottaContainer,
)

private val FolioDarkColorScheme = darkColorScheme(
    primary = CobaltBright,
    onPrimary = Color(0xFF0B1C5C),
    primaryContainer = CobaltDarkContainer,
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = TerracottaSoft,
    onSecondary = Color(0xFF5D130A),
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = Color(0xFFFFDAD4),
    tertiary = Color(0xFF6DD4AE),
    onTertiary = Color(0xFF003828),
    tertiaryContainer = ImageEmeraldTintDark,
    onTertiaryContainer = Color(0xFFA7F0D3),
    background = SlateCanvas,
    onBackground = ChalkText,
    surface = SlateCanvas,
    onSurface = ChalkText,
    surfaceVariant = SlateContainer,
    onSurfaceVariant = ChalkSecondary,
    surfaceContainerLowest = Color(0xFF0C0E12),
    surfaceContainerLow = SlateElevated,
    surfaceContainer = SlateContainer,
    surfaceContainerHigh = SlateHigh,
    surfaceContainerHighest = Color(0xFF343C4B),
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = TerracottaSoft,
    onError = Color(0xFF5D130A),
    errorContainer = TerracottaDarkContainer,
    onErrorContainer = Color(0xFFFFDAD4),
)

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FolioDarkColorScheme else FolioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FolioTypography,
        shapes = FolioShapes,
        content = content,
    )
}
