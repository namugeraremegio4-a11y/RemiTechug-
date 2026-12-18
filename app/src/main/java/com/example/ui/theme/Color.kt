package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Hardware Console Palette
val ObsidianVoid = Color(0xFF0A0B0F)
val ObsidianDeck = Color(0xFF13151C)
val ObsidianPanel = Color(0xFF1B1E28)
val ObsidianElevated = Color(0xFF232734)
val HardwareBezel = Color(0xFF2D3344)
val HardwareSubtle = Color(0xFF3A4155)

// Text Hierarchy
val InkPrimary = Color(0xFFF4F6FA)
val InkSecondary = Color(0xFFA6B0C3)
val InkMuted = Color(0xFF6B7488)

// 4-Deck Luminous Accents
val Deck1Cyan = Color(0xFF00E5FF)
val Deck2Coral = Color(0xFFFF5E3A)
val Deck3Violet = Color(0xFFB388FF)
val Deck4Lime = Color(0xFF76FF03)

// Spectral Waveform Bands
val WaveBassRed = Color(0xFFFF3D57)
val WaveMidAmber = Color(0xFFFFB300)
val WaveHighCyan = Color(0xFF00E5FF)

// Meter & Telemetry Status
val MeterEmerald = Color(0xFF00E676)
val MeterAmber = Color(0xFFFFC400)
val MeterClipRed = Color(0xFFFF1744)
val CueBlue = Color(0xFF2979FF)
val LoopGold = Color(0xFFFFD54F)
val SyncActiveGreen = Color(0xFF00E676)

fun deckAccentColor(deckIndex: Int): Color = when (deckIndex) {
    0 -> Deck1Cyan
    1 -> Deck2Coral
    2 -> Deck3Violet
    3 -> Deck4Lime
    else -> Deck1Cyan
}
