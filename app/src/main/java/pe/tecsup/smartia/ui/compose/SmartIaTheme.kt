package pe.tecsup.smartia.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Paleta SmartIA: índigo, ámbar y crema suave.
private val Light = lightColorScheme(
    primary = Color(0xFF43358C), onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE5F8), onPrimaryContainer = Color(0xFF211D50),
    secondary = Color(0xFF92500B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBE5F8), onSecondaryContainer = Color(0xFF211D50),
    tertiary = Color(0xFF92500B), onTertiary = Color.White,
    background = Color(0xFFF8F5EF), onBackground = Color(0xFF211C38),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF211C38),
    surfaceVariant = Color(0xFFF0EAF8), onSurfaceVariant = Color(0xFF615C73),
    surfaceContainer = Color(0xFFF0EAF8), surfaceContainerHigh = Color(0xFFF0EAF8),
    tertiaryContainer = Color(0xFFFFF0D8), onTertiaryContainer = Color(0xFF713B05),
    outline = Color(0xFF9288A7), outlineVariant = Color(0xFFDED9E8),
    error = Color(0xFFA32D28), onError = Color.White,
    errorContainer = Color(0xFFFCE6E1), onErrorContainer = Color(0xFF79241F)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFF4BA55), onPrimary = Color(0xFF18182B),
    primaryContainer = Color(0xFF514489), onPrimaryContainer = Color(0xFFEBE5F8),
    secondary = Color(0xFFF4BA55), onSecondary = Color(0xFF18182B),
    secondaryContainer = Color(0xFFF4BA55), onSecondaryContainer = Color(0xFF211C38),
    tertiary = Color(0xFFF4BA55), onTertiary = Color(0xFF18182B),
    background = Color(0xFF18182B), onBackground = Color(0xFFFAF7FF),
    surface = Color(0xFF25233A), onSurface = Color(0xFFFAF7FF),
    surfaceVariant = Color(0xFF302B49), onSurfaceVariant = Color(0xFFC7C0D4),
    surfaceContainer = Color(0xFF25233A), surfaceContainerHigh = Color(0xFF302B49),
    tertiaryContainer = Color(0xFF473621), onTertiaryContainer = Color(0xFFF4BA55),
    outline = Color(0xFFC7C0D4), outlineVariant = Color(0xFF45405B),
    error = Color(0xFFFFB4AB), onError = Color(0xFF611914),
    errorContainer = Color(0xFF512723), onErrorContainer = Color(0xFFFFDAD4)
)
private val base = Typography()
private val Type = base.copy(
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 27.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = 25.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 22.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontSize = 11.sp)
)
private val FormShapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(24.dp))

@Composable
internal fun SmartIaTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = FormShapes, content = content)
}
