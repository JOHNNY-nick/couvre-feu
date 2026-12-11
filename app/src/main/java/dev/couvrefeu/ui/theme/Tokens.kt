package dev.couvrefeu.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Couleurs d'un thème (docs/04-design.md). */
data class Palette(
    val bg: Color,
    val bgBlock: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val success: Color,
    val isDark: Boolean
)

/** Nuit indigo : thème sombre, et toujours pour l'écran de blocage. */
val DarkPalette = Palette(
    bg = Color(0xFF0F0D2E),
    bgBlock = Color(0xFF07061A),
    surface = Color(0xFF1E1B4B),
    surface2 = Color(0xFF17153D),
    border = Color(0xFF312E81),
    text = Color(0xFFEEF0FF),
    textMuted = Color(0xFFA5ABE0),
    accent = Color(0xFFF59E0B),
    onAccent = Color(0xFF1A1206),
    danger = Color(0xFFDC2626),
    success = Color(0xFF34D399),
    isDark = true
)

/** Thème clair (par défaut) : mêmes teintes, ambre assombri pour rester lisible sur fond blanc (WCAG AA). */
val LightPalette = Palette(
    bg = Color(0xFFF6F5FF),
    bgBlock = Color(0xFF07061A),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEEEDFB),
    border = Color(0xFFD9D7F2),
    text = Color(0xFF1E1B4B),
    textMuted = Color(0xFF55598A),
    accent = Color(0xFFB45309),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFDC2626),
    success = Color(0xFF047857),
    isDark = false
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Jetons de couleur du thème courant. */
object Tokens {
    val Bg: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.bg
    val BgBlock: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.bgBlock
    val Surface: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.surface
    val Surface2: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.surface2
    val Border: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.border
    val Text: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.text
    val TextMuted: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.textMuted
    val Accent: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.accent
    val OnAccent: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.onAccent
    val Danger: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.danger
    val Success: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.success
}
