package com.murodai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Indigo = Color(0xFF5B5BF7)
val Violet = Color(0xFF8E5CF7)
val Teal = Color(0xFF14B8A6)
val Coral = Color(0xFFFF6B6B)
val Amber = Color(0xFFF59E0B)
val Sky = Color(0xFF38BDF8)

private val Light = lightColorScheme(
    primary = Indigo, onPrimary = Color.White, primaryContainer = Color(0xFFE4E4FF), onPrimaryContainer = Color(0xFF15156B),
    secondary = Teal, onSecondary = Color.White, secondaryContainer = Color(0xFFCCF5EF), onSecondaryContainer = Color(0xFF00382F),
    tertiary = Violet, background = Color(0xFFF7F7FB), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFEDEDF5),
    onSurfaceVariant = Color(0xFF4A4A5E), outline = Color(0xFFC9C9D9), error = Coral,
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA5A5FF), onPrimary = Color(0xFF14146B), primaryContainer = Color(0xFF2F2F8F), onPrimaryContainer = Color(0xFFE4E4FF),
    secondary = Color(0xFF5EEAD4), onSecondary = Color(0xFF00382F), secondaryContainer = Color(0xFF0F4F47), onSecondaryContainer = Color(0xFFCCF5EF),
    tertiary = Color(0xFFC4A5FF), background = Color(0xFF0B0D17), surface = Color(0xFF12141F), surfaceVariant = Color(0xFF1D2030),
    onSurfaceVariant = Color(0xFFB9BBD0), outline = Color(0xFF3A3D52), error = Color(0xFFFF8A8A),
)

val Shapes3 = Shapes(
    small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp),
)

fun brandGradient(): Brush = Brush.linearGradient(listOf(Indigo, Violet, Teal))
fun gradientOf(a: Color, b: Color): Brush = Brush.linearGradient(listOf(a, b))

@Composable
fun MurodTheme(darkOverride: Boolean?, content: @Composable () -> Unit) {
    val dark = darkOverride ?: isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = Shapes3, content = content)
}
