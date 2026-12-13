package dev.kartpad.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import dev.kartpad.android.R

val DisplayFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val BodyFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

data class TelemetryColors(
    val good: Color,
    val warn: Color,
    val critical: Color,
    val cyan: Color,
    val crimson: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
)

val LocalTelemetryColors = staticCompositionLocalOf {
    TelemetryColors(
        good = Color(0xFF2CE59B),
        warn = Color(0xFFFFB020),
        critical = Color(0xFFFF4557),
        cyan = Color(0xFF20D6E8),
        crimson = Color(0xFFFF3342),
        cardBorder = Color(0xFF2A3242),
        subtleSurface = Color(0xFF151922),
    )
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF3342),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF530F17),
    onPrimaryContainer = Color(0xFFFFDADD),
    secondary = Color(0xFF20D6E8),
    onSecondary = Color(0xFF041C21),
    secondaryContainer = Color(0xFF0B3A42),
    onSecondaryContainer = Color(0xFFA8F3FC),
    tertiary = Color(0xFF2CE59B),
    onTertiary = Color(0xFF052116),
    background = Color(0xFF0E1117),
    onBackground = Color(0xFFF3F5F8),
    surface = Color(0xFF161B24),
    onSurface = Color(0xFFF3F5F8),
    surfaceVariant = Color(0xFF1F2633),
    onSurfaceVariant = Color(0xFF9BA6B8),
    outline = Color(0xFF2D3647),
    error = Color(0xFFFF4557),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFCC091F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADD),
    onPrimaryContainer = Color(0xFF410006),
    secondary = Color(0xFF007B8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC5F4FA),
    onSecondaryContainer = Color(0xFF002024),
    tertiary = Color(0xFF0A8F5C),
    onTertiary = Color.White,
    background = Color(0xFFF7F5EE),
    onBackground = Color(0xFF111620),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111620),
    surfaceVariant = Color(0xFFEBE8DE),
    onSurfaceVariant = Color(0xFF565E6E),
    outline = Color(0xFFD5D1C5),
    error = Color(0xFFBA1A1A),
)

private val KartPadTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val KartPadShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KartPadTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val telemetry = if (darkTheme) {
        TelemetryColors(
            good = Color(0xFF2CE59B),
            warn = Color(0xFFFFB020),
            critical = Color(0xFFFF4557),
            cyan = Color(0xFF20D6E8),
            crimson = Color(0xFFFF3342),
            cardBorder = Color(0xFF2A3242),
            subtleSurface = Color(0xFF141821),
        )
    } else {
        TelemetryColors(
            good = Color(0xFF0A8F5C),
            warn = Color(0xFFC47A00),
            critical = Color(0xFFCC091F),
            cyan = Color(0xFF007B8A),
            crimson = Color(0xFFCC091F),
            cardBorder = Color(0xFFDCD8CC),
            subtleSurface = Color(0xFFF0EDE4),
        )
    }
    CompositionLocalProvider(LocalTelemetryColors provides telemetry) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = KartPadTypography,
            shapes = KartPadShapes,
            content = content,
        )
    }
}
