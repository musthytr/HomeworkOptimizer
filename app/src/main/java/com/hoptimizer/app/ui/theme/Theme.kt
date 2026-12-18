package com.hoptimizer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.hoptimizer.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Vurgu rengi: canlı mercan. Siyah-beyaz sade zemin üzerinde tek güçlü renk. */
val Coral = Color(0xFFFF5A36)
val CoralSoftLight = Color(0xFFFFE8E2)
val CoralSoftDark = Color(0xFF3A1A12)
val Mint = Color(0xFF22C483)
val Amber = Color(0xFFF5A524)

/** Derslere sabit, birbirinden ayrışan canlı renkler. */
private val SubjectPalette = listOf(
    Color(0xFF4C7DFF), Color(0xFFFF5A36), Color(0xFF22C483), Color(0xFFA463F2),
    Color(0xFFF5A524), Color(0xFF14B8C4), Color(0xFFEC4899), Color(0xFF64748B),
)

fun subjectColor(subject: String): Color {
    if (subject.isBlank()) return SubjectPalette.last()
    val idx = (subject.lowercase().trim().hashCode() and 0x7fffffff) % SubjectPalette.size
    return SubjectPalette[idx]
}

/** Material renklerinin yetmediği yerler için ek renkler. */
@Immutable
data class ExtraColors(
    val accent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val success: Color,
    val warning: Color,
    val muted: Color,
    val card: Color,
    val cardHigh: Color,
    val hero: Color,
    val onHero: Color,
    val onHeroMuted: Color,
)

private val LightExtra = ExtraColors(
    accent = Coral, accentSoft = CoralSoftLight, onAccentSoft = Color(0xFF9A2A10),
    success = Mint, warning = Amber, muted = Color(0xFF6B7280),
    card = Color.White, cardHigh = Color(0xFFF0F1F4),
    hero = Color(0xFF0E1116), onHero = Color.White, onHeroMuted = Color(0xFFA9B0BC),
)

private val DarkExtra = ExtraColors(
    accent = Coral, accentSoft = CoralSoftDark, onAccentSoft = Color(0xFFFFB4A2),
    success = Mint, warning = Amber, muted = Color(0xFF9AA3AF),
    card = Color(0xFF16191E), cardHigh = Color(0xFF1F232A),
    hero = Color(0xFF1C2027), onHero = Color.White, onHeroMuted = Color(0xFFA9B0BC),
)

val LocalExtra = staticCompositionLocalOf { LightExtra }

object AppTheme {
    val extra: ExtraColors @Composable get() = LocalExtra.current
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E1116),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9EBF0),
    onPrimaryContainer = Color(0xFF0E1116),
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = CoralSoftLight,
    onSecondaryContainer = Color(0xFF9A2A10),
    tertiary = Mint,
    onTertiary = Color.White,
    background = Color(0xFFF4F5F8),
    onBackground = Color(0xFF0E1116),
    surface = Color(0xFFF4F5F8),
    onSurface = Color(0xFF0E1116),
    surfaceVariant = Color(0xFFE9EBF0),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF0F1F4),
    surfaceContainerHigh = Color(0xFFE9EBF0),
    surfaceContainerHighest = Color(0xFFE2E5EA),
    inverseSurface = Color(0xFF0E1116),
    inverseOnSurface = Color.White,
    outline = Color(0xFFD5D9E0),
    outlineVariant = Color(0xFFE6E8EC),
    error = Color(0xFFE5484D),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2F4F7),
    onPrimary = Color(0xFF0B0D10),
    primaryContainer = Color(0xFF262B33),
    onPrimaryContainer = Color(0xFFF2F4F7),
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = CoralSoftDark,
    onSecondaryContainer = Color(0xFFFFB4A2),
    tertiary = Mint,
    onTertiary = Color(0xFF04140D),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF0B0D10),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF1F232A),
    onSurfaceVariant = Color(0xFF9AA3AF),
    surfaceContainerLowest = Color(0xFF16191E),
    surfaceContainerLow = Color(0xFF16191E),
    surfaceContainer = Color(0xFF1C2026),
    surfaceContainerHigh = Color(0xFF22262D),
    surfaceContainerHighest = Color(0xFF2A2F37),
    inverseSurface = Color(0xFFF2F4F7),
    inverseOnSurface = Color(0xFF0B0D10),
    outline = Color(0xFF353A43),
    outlineVariant = Color(0xFF262A31),
    error = Color(0xFFFF6369),
    onError = Color(0xFF0B0D10),
)

/** Büyük başlıklar için MuseoModerno Bold (Google Fonts, OFL lisansı). */
@OptIn(ExperimentalTextApi::class)
val MuseoModerno = FontFamily(
    Font(R.font.museomoderno, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        displayMedium = t.displayMedium.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
        displaySmall = t.displaySmall.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineLarge = t.headlineLarge.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineMedium = t.headlineMedium.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineSmall = t.headlineSmall.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleLarge = t.titleLarge.copy(fontFamily = MuseoModerno, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun HomeworkTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
