package ir.solosmarket.chargeyar.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val LocalRial = compositionLocalOf { false }

val Danger = Color(0xFFC0392B)
val Success = Color(0xFF1E8E5A)
val InfoBlue = Color(0xFF2980B9)

private val Primary = Color(0xFF0E7C6B)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    secondary = Color(0xFFB8860B),
    onSecondary = Color.White,
    background = Color(0xFFF4F7F6),
    onBackground = Color(0xFF1A2B27),
    surface = Color.White,
    onSurface = Color(0xFF1A2B27),
    surfaceVariant = Color(0xFFE6EEEB),
    onSurfaceVariant = Color(0xFF4B6360),
    error = Color(0xFFC0392B),
    outline = Color(0xFFAAB9B5)
)

@Composable
fun SolosTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = LightColors, content = content)
    }
}
