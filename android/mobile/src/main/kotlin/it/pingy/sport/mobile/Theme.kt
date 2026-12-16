package it.pingy.sport.mobile

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Giallo-verde pallina per te, azzurro per l'avversario: gli stessi colori dell'orologio. */
private val Volt = Color(0xFFD4F53C)
private val VoltDeep = Color(0xFF4A6B00)
private val Sky = Color(0xFF4FB3FF)
private val SkyDeep = Color(0xFF0B6FB8)

private val DarkScheme = darkColorScheme(
    primary = Volt, onPrimary = Color(0xFF0B0E11),
    primaryContainer = Color(0xFF2E3A0A), onPrimaryContainer = Volt,
    secondary = Sky, onSecondary = Color(0xFF04121F),
    secondaryContainer = Color(0xFF0E2C44), onSecondaryContainer = Sky,
    tertiary = Color(0xFFFFC53D), onTertiary = Color(0xFF1F1500),
    error = Color(0xFFFF6B6B), onError = Color(0xFF2A0000),
    background = Color(0xFF0B0E11), onBackground = Color(0xFFF2F5F7),
    surface = Color(0xFF0B0E11), onSurface = Color(0xFFF2F5F7),
    surfaceVariant = Color(0xFF222A33), onSurfaceVariant = Color(0xFF9AA6B2),
    surfaceContainerLowest = Color(0xFF080A0C), surfaceContainerLow = Color(0xFF12171C),
    surfaceContainer = Color(0xFF161B21), surfaceContainerHigh = Color(0xFF1C232A), surfaceContainerHighest = Color(0xFF242C35),
    outline = Color(0xFF3A4652), outlineVariant = Color(0xFF252D36),
)

private val LightScheme = lightColorScheme(
    primary = VoltDeep, onPrimary = Color.White,
    primaryContainer = Volt, onPrimaryContainer = Color(0xFF1A2600),
    secondary = SkyDeep, onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EAFF), onSecondaryContainer = Color(0xFF00243F),
    tertiary = Color(0xFF8A5A00), onTertiary = Color.White,
    error = Color(0xFFC62828), onError = Color.White,
    background = Color(0xFFF4F6F2), onBackground = Color(0xFF14181B),
    surface = Color(0xFFF4F6F2), onSurface = Color(0xFF14181B),
    surfaceVariant = Color(0xFFE3E8E0), onSurfaceVariant = Color(0xFF5B6670),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFBF8),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF0F3EE), surfaceContainerHighest = Color(0xFFE8ECE6),
    outline = Color(0xFFB8C0B5), outlineVariant = Color(0xFFE1E6DE),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun RacquetTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppTypography, shapes = AppShapes, content = content)

/** Colori di significato: tu, l'avversario, attenzione, errore. Seguono il tema chiaro o scuro. */
object Tone {
    val me: Color @Composable get() = MaterialTheme.colorScheme.primary
    val opp: Color @Composable get() = MaterialTheme.colorScheme.secondary
    val warn: Color @Composable get() = MaterialTheme.colorScheme.tertiary
    val bad: Color @Composable get() = MaterialTheme.colorScheme.error
    val muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
}
