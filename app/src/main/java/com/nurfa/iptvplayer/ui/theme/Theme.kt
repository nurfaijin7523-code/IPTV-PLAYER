package com.nurfa.iptvplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nurfa.iptvplayer.data.local.AccentTheme

val DeepNavyBg = Color(0xFF070B14)
val CardSurface = Color(0xCC0F172A)
val GlassBorder = Color(0x3394A3B8)
val GoldAccent = Color(0xFFF5C451)
val ElectricBlueAccent = Color(0xFF38BDF8)
val RoyalPurpleAccent = Color(0xFFA855F7)

@Composable
fun NurfaIptvTheme(
    accentTheme: AccentTheme = AccentTheme.GOLD,
    content: @Composable () -> Unit
) {
    val primary = when (accentTheme) {
        AccentTheme.GOLD -> GoldAccent
        AccentTheme.ELECTRIC_BLUE -> ElectricBlueAccent
        AccentTheme.ROYAL_PURPLE -> RoyalPurpleAccent
    }
    val secondary = when (accentTheme) {
        AccentTheme.GOLD -> ElectricBlueAccent
        AccentTheme.ELECTRIC_BLUE -> GoldAccent
        AccentTheme.ROYAL_PURPLE -> ElectricBlueAccent
    }

    val colors = darkColorScheme(
        primary = primary,
        secondary = secondary,
        background = DeepNavyBg,
        surface = Color(0xFF0E1526),
        surfaceVariant = Color(0xFF162038),
        onPrimary = Color(0xFF070B14),
        onSecondary = Color(0xFF070B14),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFE2E8F0)
    )

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
