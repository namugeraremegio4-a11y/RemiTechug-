package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DeckFlowColorScheme = darkColorScheme(
    primary = Deck1Cyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = Deck1Cyan,
    secondary = Deck2Coral,
    onSecondary = ObsidianVoid,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = Deck2Coral,
    tertiary = Deck3Violet,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianDeck,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianPanel,
    onSurfaceVariant = InkSecondary,
    outline = HardwareBezel,
    outlineVariant = HardwareSubtle,
    error = MeterClipRed,
    onError = InkPrimary
)

private val DeckFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun DeckFlowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DeckFlowColorScheme,
        typography = Typography,
        shapes = DeckFlowShapes,
        content = content
    )
}
