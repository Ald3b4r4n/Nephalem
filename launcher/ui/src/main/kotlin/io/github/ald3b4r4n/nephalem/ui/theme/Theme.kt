package io.github.ald3b4r4n.nephalem.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Paleta infernal: carmesim, brasa e ouro envelhecido sobre noite profunda. */
object Brand {
    val Blood = Color(0xFF8E0E16)
    val Crimson = Color(0xFFC8202B)
    val Ember = Color(0xFFFF5A1F)
    val Flame = Color(0xFFFF9A3C)
    val Gold = Color(0xFFE8B866)
    val GoldLight = Color(0xFFF7DCA0)
    val GoldDark = Color(0xFF9C7334)
    val Night = Color(0xFF0B0607)
    val Ash = Color(0xFF8C7F7A)
    val Green = Color(0xFF4CC38A)

    val fireGradient = Brush.horizontalGradient(listOf(Blood, Crimson, Ember, Flame))
    val goldGradient = Brush.verticalGradient(listOf(GoldLight, Gold, GoldDark))
    val heroScrim = Brush.verticalGradient(
        0f to Color.Transparent,
        0.45f to Color(0x66000000),
        1f to Night,
    )

    /** Brilho carmesim no alto da tela, que continua o céu da arte acima dela. */
    val skyGlow = Brush.verticalGradient(
        0f to Color(0xFF3A0A0D),
        0.22f to Color(0xCC2A0709),
        0.5f to Color(0x33140405),
        1f to Color.Transparent,
    )
}

@Immutable
data class NephalemColors(
    val card: Color,
    val cardBorder: Color,
    val muted: Color,
    val track: Color,
)

val LocalNephalemColors = staticCompositionLocalOf {
    NephalemColors(Color.Black, Color.Black, Color.Gray, Color.DarkGray)
}

private val Scheme = darkColorScheme(
    primary = Color(0xFFE0353F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A0E12),
    onPrimaryContainer = Color(0xFFFFDAD7),
    secondary = Brand.Gold,
    onSecondary = Color(0xFF2A1A00),
    secondaryContainer = Color(0xFF3D2B10),
    onSecondaryContainer = Brand.GoldLight,
    tertiary = Brand.Flame,
    background = Brand.Night,
    onBackground = Color(0xFFF1E6E2),
    surface = Color(0xFF130B0C),
    onSurface = Color(0xFFF1E6E2),
    surfaceVariant = Color(0xFF241718),
    onSurfaceVariant = Color(0xFFC4B2AD),
    surfaceContainer = Color(0xFF1A1011),
    surfaceContainerHigh = Color(0xFF221516),
    surfaceContainerHighest = Color(0xFF2C1C1D),
    outline = Color(0xFF5A4340),
    outlineVariant = Color(0xFF3A2A28),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000),
)

private val base = Typography()

/** Serifada nos títulos para lembrar inscrições góticas, sem depender de fontes externas. */
private val Display = FontFamily.Serif

private val NephalemTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
    displayMedium = base.displayMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
    displaySmall = base.displaySmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium),
)

@Composable
fun NephalemTheme(content: @Composable () -> Unit) {
    val extra = NephalemColors(
        card = Color(0xE6170D0E),
        cardBorder = Color(0xFF3B2522),
        muted = Brand.Ash,
        track = Color(0xFF2E1E1D),
    )
    CompositionLocalProvider(LocalNephalemColors provides extra) {
        MaterialTheme(colorScheme = Scheme, typography = NephalemTypography) {
            // A raiz do app não é uma Surface: sem isto, textos sem cor explícita saem pretos no fundo escuro.
            CompositionLocalProvider(LocalContentColor provides Scheme.onBackground, content = content)
        }
    }
}
