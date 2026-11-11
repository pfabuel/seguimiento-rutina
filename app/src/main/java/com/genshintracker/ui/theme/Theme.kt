package com.genshintracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFE2B04A)
val GoldSoft = Color(0xFFF6E3B4)
val Purple4 = Color(0xFFA57FD6)
val Blue3 = Color(0xFF5B8FD6)
val Green2 = Color(0xFF6FAF7C)
val Grey1 = Color(0xFF9AA0A6)

fun rarityColor(rarity: Int): Color = when (rarity) {
    5 -> Gold
    4 -> Purple4
    3 -> Blue3
    2 -> Green2
    else -> Grey1
}

fun elementColor(element: String): Color = when (element) {
    "Pyro" -> Color(0xFFEF7938)
    "Hydro" -> Color(0xFF4CC2F1)
    "Anemo" -> Color(0xFF74C2A8)
    "Electro" -> Color(0xFFAF8EC1)
    "Dendro" -> Color(0xFFA5C83B)
    "Cryo" -> Color(0xFF9FD6E3)
    "Geo" -> Color(0xFFF0B232)
    else -> Color(0xFF9AA0A6)
}

private val Dark = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF2A1F05),
    primaryContainer = Color(0xFF4A3A12),
    onPrimaryContainer = GoldSoft,
    secondary = Purple4,
    onSecondary = Color(0xFF1E1230),
    secondaryContainer = Color(0xFF3B2D55),
    onSecondaryContainer = Color(0xFFE9DDFF),
    tertiary = Color(0xFF7FC8D6),
    background = Color(0xFF12141C),
    onBackground = Color(0xFFE6E3DA),
    surface = Color(0xFF12141C),
    onSurface = Color(0xFFE6E3DA),
    surfaceVariant = Color(0xFF262A38),
    onSurfaceVariant = Color(0xFFC4C1B8),
    surfaceContainerLowest = Color(0xFF0D0F15),
    surfaceContainerLow = Color(0xFF181B25),
    surfaceContainer = Color(0xFF1C2030),
    surfaceContainerHigh = Color(0xFF242839),
    surfaceContainerHighest = Color(0xFF2D3244),
    outline = Color(0xFF5C6070),
    outlineVariant = Color(0xFF353A4A),
)

private val Light = lightColorScheme(
    primary = Color(0xFF8A6512),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6B0),
    onPrimaryContainer = Color(0xFF2A1F05),
    secondary = Color(0xFF6C4FA0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEADDFF),
    onSecondaryContainer = Color(0xFF24104A),
    tertiary = Color(0xFF2C7A88),
    background = Color(0xFFFBF8F1),
    onBackground = Color(0xFF1E1C17),
    surface = Color(0xFFFBF8F1),
    onSurface = Color(0xFF1E1C17),
    surfaceVariant = Color(0xFFEDE6D6),
    onSurfaceVariant = Color(0xFF4C4639),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1E6),
    surfaceContainer = Color(0xFFF1EBDD),
    surfaceContainerHigh = Color(0xFFEBE4D5),
    surfaceContainerHighest = Color(0xFFE5DECE),
    outline = Color(0xFF7E7667),
    outlineVariant = Color(0xFFD0C6B3),
)

@Composable
fun GenshinTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography(), content = content)
}
