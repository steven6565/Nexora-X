package com.nexora.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class NexoraColors(
    val bg: Color,
    val bgAlt: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val borderGlow: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentDim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val warning: Color,
    val info: Color,
    val mapOcean: Color,
    val mapLand: Color,
    val isDark: Boolean
)

/** Deep OLED true-black theme with crisp neon-green glass surfaces. */
val DarkNexoraColors = NexoraColors(
    bg = Color(0xFF000000),
    bgAlt = Color(0xFF050907),
    card = Color(0xFF09110C),
    cardElevated = Color(0xFF0E1912),
    border = Color(0xFF1A3023),
    borderGlow = Color(0x7A00FF66),
    accent = Color(0xFF00FF66),
    accentSoft = Color(0xFF80FFB2),
    accentDim = Color(0x2600FF66),
    textPrimary = Color(0xFFF2FFF7),
    textSecondary = Color(0xFF9AC5AC),
    textMuted = Color(0xFF5D806B),
    danger = Color(0xFFFF4D5A),
    warning = Color(0xFFFFB84D),
    info = Color(0xFF38BDF8),
    mapOcean = Color(0xFF020604),
    mapLand = Color(0xFF152E20),
    isDark = true
)

val LightNexoraColors = NexoraColors(
    bg = Color(0xFFF3F8F5),
    bgAlt = Color(0xFFE7F2EB),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFF5FBF7),
    border = Color(0xFFC5DEC8),
    borderGlow = Color(0x88009944),
    accent = Color(0xFF009944),
    accentSoft = Color(0xFF00C258),
    accentDim = Color(0x1E009944),
    textPrimary = Color(0xFF08160E),
    textSecondary = Color(0xFF345842),
    textMuted = Color(0xFF668872),
    danger = Color(0xFFD92D3A),
    warning = Color(0xFFD47B00),
    info = Color(0xFF0284C7),
    mapOcean = Color(0xFFE8F2EC),
    mapLand = Color(0xFFB7DEC6),
    isDark = false
)

val LocalNexoraColors = staticCompositionLocalOf { DarkNexoraColors }

object NexoraTheme {
    val colors: NexoraColors
        @Composable get() = LocalNexoraColors.current
}

@Composable
fun NexoraXTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val nx = if (darkTheme) DarkNexoraColors else LightNexoraColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = nx.accent,
            onPrimary = Color(0xFF001A09),
            secondary = nx.accentSoft,
            background = nx.bg,
            surface = nx.card,
            onBackground = nx.textPrimary,
            onSurface = nx.textPrimary,
            error = nx.danger,
            outline = nx.border
        )
    } else {
        lightColorScheme(
            primary = nx.accent,
            onPrimary = Color.White,
            secondary = nx.accentSoft,
            background = nx.bg,
            surface = nx.card,
            onBackground = nx.textPrimary,
            onSurface = nx.textPrimary,
            error = nx.danger,
            outline = nx.border
        )
    }

    CompositionLocalProvider(LocalNexoraColors provides nx) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}
