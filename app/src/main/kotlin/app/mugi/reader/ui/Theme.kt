package app.mugi.reader.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.mugi.reader.R

/** Palette from GTM Lab's theme rev 3 (design §6): near-black, greys, one warm accent. */
object Mugi {
    val Bg = Color(0xFF0D0D0D)
    val Surface = Color(0xFF141414)
    val Surface2 = Color(0xFF1A1A1A)
    val Border = Color(0xFF1F1F1F)
    val Input = Color(0xFF2A2A2A)
    val Fg = Color(0xFFF5F5F5)
    val Muted = Color(0xFF9A9A9A)
    val Faint = Color(0xFF6B6B6B)
    val Accent = Color(0xFFE8C46A)
    val AccentSoft = Color(0x1FE8C46A)
    val Violet = Color(0xFFA78BFA)
    val Sky = Color(0xFF38BDF8)
    val Orange = Color(0xFFFB923C)
    val Pink = Color(0xFFF472B6)
    val Green = Color(0xFF34D399)
    val Danger = Color(0xFFE5665F)
    val Scrim = Color(0xB3000000)
}

@OptIn(ExperimentalTextApi::class)
private fun grotesk(w: Int) = Font(R.font.space_grotesk, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

@OptIn(ExperimentalTextApi::class)
private fun mono(w: Int) = Font(R.font.jetbrains_mono, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Grotesk = FontFamily(grotesk(400), grotesk(500), grotesk(600), grotesk(700))
val Mono = FontFamily(mono(400), mono(500), mono(600))

object Type {
    val display = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(600), fontSize = 30.sp, letterSpacing = (-0.6).sp, lineHeight = 36.sp)
    val title = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(600), fontSize = 20.sp, letterSpacing = (-0.3).sp, lineHeight = 26.sp)
    val heading = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(600), fontSize = 16.sp, letterSpacing = (-0.1).sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(400), fontSize = 15.sp, lineHeight = 22.sp)
    val bodyMedium = body.copy(fontWeight = FontWeight(500))
    val small = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(400), fontSize = 13.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight(600), fontSize = 11.sp, letterSpacing = 1.1.sp, lineHeight = 14.sp)
    val mono = TextStyle(fontFamily = Mono, fontWeight = FontWeight(500), fontSize = 12.sp, lineHeight = 16.sp)
}

@Composable
fun MugiTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Mugi.Fg, onPrimary = Mugi.Bg, secondary = Mugi.Accent, onSecondary = Mugi.Bg,
        background = Mugi.Bg, onBackground = Mugi.Fg, surface = Mugi.Surface, onSurface = Mugi.Fg,
        surfaceVariant = Mugi.Surface2, onSurfaceVariant = Mugi.Muted, outline = Mugi.Input, outlineVariant = Mugi.Border,
        surfaceContainer = Mugi.Surface, surfaceContainerHigh = Mugi.Surface2, surfaceContainerHighest = Mugi.Input,
        surfaceContainerLow = Mugi.Surface, surfaceContainerLowest = Mugi.Bg, error = Mugi.Danger,
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography.copy(
        bodyLarge = Type.body, bodyMedium = Type.body, bodySmall = Type.small,
        titleLarge = Type.title, titleMedium = Type.heading, titleSmall = Type.bodyMedium,
        labelLarge = Type.bodyMedium, labelMedium = Type.small, labelSmall = Type.label,
        headlineSmall = Type.title, headlineMedium = Type.display,
    ), content = content)
}
