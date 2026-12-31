package com.kiit.nersentinel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val daylight = lightColorScheme(
    primary = Color(0xFF006756), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F3EA), onPrimaryContainer = Color(0xFF005544),
    secondary = Color(0xFF42635E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F1EF), onSecondaryContainer = Color(0xFF184A45),
    tertiary = Color(0xFF8B4900), tertiaryContainer = Color(0xFFFFEED1),
    onTertiaryContainer = Color(0xFF804200),
    background = Color(0xFFEDF3F7), onBackground = Color(0xFF102D40),
    surface = Color.White, onSurface = Color(0xFF102D40),
    surfaceVariant = Color(0xFFEAF0EF), onSurfaceVariant = Color(0xFF526769),
    surfaceContainer = Color(0xFFECF2F0), surfaceContainerHigh = Color(0xFFF6FAF9),
    surfaceContainerHighest = Color(0xFFE5EDEB),
    outlineVariant = Color(0xFFC8D8E0), outline = Color(0xFF526B78),
    error = Color(0xFFB52228), errorContainer = Color(0xFFFFE9E6),
    onErrorContainer = Color(0xFF9C1822)
)

private val dusk = darkColorScheme(
    primary = Color(0xFF77E2C2), onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF174A40), onPrimaryContainer = Color(0xFFA2F4D8),
    secondary = Color(0xFFA6CFC5), onSecondary = Color(0xFF0E2929),
    secondaryContainer = Color(0xFF253F40), onSecondaryContainer = Color(0xFFBCDFDC),
    tertiary = Color(0xFFFFCC7D), tertiaryContainer = Color(0xFF4B361C),
    onTertiaryContainer = Color(0xFFFFD897),
    background = Color(0xFF0D1B1F), onBackground = Color(0xFFECF6F3),
    surface = Color(0xFF17292D), onSurface = Color(0xFFECF6F3),
    surfaceVariant = Color(0xFF263B3F), onSurfaceVariant = Color(0xFFB4C8C8),
    surfaceContainer = Color(0xFF1B3035), surfaceContainerHigh = Color(0xFF22373B),
    surfaceContainerHighest = Color(0xFF32494C),
    outlineVariant = Color(0xFF31484A), outline = Color(0xFF8CA5A6),
    error = Color(0xFFFFA9A1), errorContainer = Color(0xFF502427),
    onErrorContainer = Color(0xFFFFBBB6)
)

@Composable
fun NERSentinelTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dusk else daylight, typography = Typography, content = content)
}
