package uk.family.physio

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Akash's Invictus palette (invictus-app Design/tokens.json): raspberry on off-white paper,
// warm-black paper in dark mode, deep teal as the second colour, ink for neutral buttons.
// Every text/fill pair is measured >= 4.5:1. Dynamic Color is off on purpose so the app
// looks the same every day for an older user.
private val Light = lightColorScheme(
    primary = Color(0xFFE3175B), onPrimary = Color.White,              // 4.63:1
    primaryContainer = Color(0xFFFCE4EC), onPrimaryContainer = Color(0xFF16161A),
    secondary = Color(0xFF0A7A7F), onSecondary = Color.White,          // 5.12:1
    tertiaryContainer = Color(0xFFFFF1F3), onTertiaryContainer = Color(0xFF8A1E33),
    background = Color(0xFFF9F9F8), onBackground = Color(0xFF16161A),  // 17.1:1
    surface = Color(0xFFF9F9F8), onSurface = Color(0xFF16161A),
    surfaceVariant = Color(0xFFF1F0EE), onSurfaceVariant = Color(0xFF64646C), // 5.57:1
    surfaceContainer = Color.White,
    outline = Color(0xFF8A8A92), outlineVariant = Color(0xFFE3E1DE),
    inverseSurface = Color(0xFF16161A), inverseOnSurface = Color(0xFFF9F9F8),
    error = Color(0xFFC4344F), onError = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color(0xFFF06A82), onPrimary = Color(0xFF1B1918),        // 5.91:1
    primaryContainer = Color(0xFF4A1424), onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = Color(0xFF5FD4D9), onSecondary = Color(0xFF1B1918),    // 9.9:1
    tertiaryContainer = Color(0xFF3A1F24), onTertiaryContainer = Color(0xFFFFB3C0),
    background = Color(0xFF1B1918), onBackground = Color(0xFFEFEBE6),
    surface = Color(0xFF1B1918), onSurface = Color(0xFFEFEBE6),
    surfaceVariant = Color(0xFF24211F), onSurfaceVariant = Color(0xFFA39B92), // 6.39:1
    surfaceContainer = Color(0xFF262320),
    outline = Color(0xFF7A736B), outlineVariant = Color(0xFF3A3633),
    inverseSurface = Color(0xFFEFEBE6), inverseOnSurface = Color(0xFF1B1918),
    error = Color(0xFFF06A82), onError = Color(0xFF1B1918),
)

// Material type roles, every size one step larger than default (and in sp, so the
// phone's own font-size setting still applies on top).
private val Big = Typography(
    displayLarge = TextStyle(fontSize = 120.sp, lineHeight = 128.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 21.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 21.sp, lineHeight = 33.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    labelLarge = TextStyle(fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp),
)

@Composable
fun PhysioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Big,
        content = content,
    )
}
