package de.privat.uhr.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Eigenes Fallback-Schema, abgestimmt auf den Icon-Verlauf Blau → Violett → Pink.
val IconBlue = Color(0xFF3D6BFF)
val IconViolet = Color(0xFF8A4DFF)
val IconPink = Color(0xFFFF5C9A)

val FallbackLight = lightColorScheme(
    primary = Color(0xFF4F45D6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2DFFF),
    onPrimaryContainer = Color(0xFF14006B),
    secondary = Color(0xFF6B4FA8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBDDFF),
    onSecondaryContainer = Color(0xFF250059),
    tertiary = Color(0xFFB0306A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E4),
    onTertiaryContainer = Color(0xFF3E0021),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2FC),
    surfaceContainer = Color(0xFFF0ECF6),
    surfaceContainerHigh = Color(0xFFEAE6F0),
    surfaceContainerHighest = Color(0xFFE4E1EA),
    outline = Color(0xFF787680),
    outlineVariant = Color(0xFFC8C5D0),
)

val FallbackDark = darkColorScheme(
    primary = Color(0xFFC3C0FF),
    onPrimary = Color(0xFF24139F),
    primaryContainer = Color(0xFF3B30BD),
    onPrimaryContainer = Color(0xFFE2DFFF),
    secondary = Color(0xFFD4BBFF),
    onSecondary = Color(0xFF3B1F76),
    secondaryContainer = Color(0xFF52388E),
    onSecondaryContainer = Color(0xFFEBDDFF),
    tertiary = Color(0xFFFFB0CB),
    onTertiary = Color(0xFF640038),
    tertiaryContainer = Color(0xFF8E1551),
    onTertiaryContainer = Color(0xFFFFD9E4),
    background = Color(0xFF131318),
    onBackground = Color(0xFFE4E1EA),
    surface = Color(0xFF131318),
    onSurface = Color(0xFFE4E1EA),
    surfaceVariant = Color(0xFF47464F),
    onSurfaceVariant = Color(0xFFC8C5D0),
    surfaceContainerLowest = Color(0xFF0E0E13),
    surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25),
    surfaceContainerHigh = Color(0xFF2A292F),
    surfaceContainerHighest = Color(0xFF35343A),
    outline = Color(0xFF928F9A),
    outlineVariant = Color(0xFF47464F),
)
