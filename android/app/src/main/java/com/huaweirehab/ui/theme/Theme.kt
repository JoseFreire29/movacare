package com.huaweirehab.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Paleta: rojo Huawei como color de marca + neutros fríos. El verde y el ámbar
// se reservan para estados (logrado / atención) y nunca se usan como "serie".

private val LightColors = lightColorScheme(
    primary = Color(0xFFD7262E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFDE7E8),
    onPrimaryContainer = Color(0xFF7A0B10),
    secondary = Color(0xFF0E8C8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F3F1),
    onSecondaryContainer = Color(0xFF043D3C),
    tertiary = Color(0xFF4F46E5),
    tertiaryContainer = Color(0xFFE6E5FC),
    onTertiaryContainer = Color(0xFF221C7A),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F6),
    onSurfaceVariant = Color(0xFF5B6475),
    surfaceContainer = Color(0xFFF7F8FB),
    surfaceContainerHigh = Color(0xFFEEF1F6),
    outline = Color(0xFFD5DAE3),
    outlineVariant = Color(0xFFE6E9EF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5A5F),
    onPrimary = Color(0xFF3B0004),
    primaryContainer = Color(0xFF4A1518),
    onPrimaryContainer = Color(0xFFFFD9DA),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF00201D),
    secondaryContainer = Color(0xFF0D3B37),
    onSecondaryContainer = Color(0xFFC4F5EE),
    tertiary = Color(0xFF8B87F5),
    tertiaryContainer = Color(0xFF29266B),
    onTertiaryContainer = Color(0xFFE2E0FF),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF161B22),
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF1F2630),
    onSurfaceVariant = Color(0xFF9AA4B2),
    surfaceContainer = Color(0xFF1A2029),
    surfaceContainerHigh = Color(0xFF222A35),
    outline = Color(0xFF353E4B),
    outlineVariant = Color(0xFF2A323D),
)

// Colores extra que Material3 no trae: estados y gradiente de marca.
@Immutable
data class RehabColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val chartGrid: Color,
    val brandGradient: Brush,
)

private val LightRehab = RehabColors(
    success = Color(0xFF15803D),
    successContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    chartGrid = Color(0xFFE6E9EF),
    brandGradient = Brush.linearGradient(listOf(Color(0xFFE63946), Color(0xFFB5121B), Color(0xFF7A0B26))),
)

private val DarkRehab = RehabColors(
    success = Color(0xFF4ADE80),
    successContainer = Color(0xFF113B22),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3D2E07),
    chartGrid = Color(0xFF2A323D),
    brandGradient = Brush.linearGradient(listOf(Color(0xFFE63946), Color(0xFF9E1420), Color(0xFF4C0A1F))),
)

val LocalRehabColors = staticCompositionLocalOf { LightRehab }

object RehabTheme {
    val colors: RehabColors
        @Composable get() = LocalRehabColors.current
}

private val AppTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

// Números grandes de los KPI: cifras tabulares para que no "bailen".
val NumberStyle = TextStyle(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum", letterSpacing = (-0.5).sp)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HuaweiRehabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRehabColors provides if (darkTheme) DarkRehab else LightRehab) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
