package com.tigertranslate.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warm orange palette that matches the tiger icon (#FF9A2E), with teal and violet accents.
private val Light = lightColorScheme(
    primary = Color(0xFFE8590C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE2C6),
    onPrimaryContainer = Color(0xFF4A1C00),
    secondary = Color(0xFF0B7285),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCBEFF3),
    onSecondaryContainer = Color(0xFF00363D),
    tertiary = Color(0xFF6741D9),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE5DCFF),
    onTertiaryContainer = Color(0xFF21005D),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF231A14),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF231A14),
    surfaceVariant = Color(0xFFF6ECE2),
    onSurfaceVariant = Color(0xFF53443A),
    outline = Color(0xFF85736A),
    outlineVariant = Color(0xFFDCCBBD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB877),
    onPrimary = Color(0xFF4E2200),
    primaryContainer = Color(0xFF6E3300),
    onPrimaryContainer = Color(0xFFFFDCC0),
    secondary = Color(0xFF8AD4DF),
    onSecondary = Color(0xFF00363D),
    secondaryContainer = Color(0xFF0A4E57),
    onSecondaryContainer = Color(0xFFCBEFF3),
    tertiary = Color(0xFFCDBFFF),
    onTertiary = Color(0xFF36009D),
    tertiaryContainer = Color(0xFF4E2CA8),
    onTertiaryContainer = Color(0xFFE5DCFF),
    background = Color(0xFF19120D),
    onBackground = Color(0xFFF0E0D6),
    surface = Color(0xFF231A14),
    onSurface = Color(0xFFF0E0D6),
    surfaceVariant = Color(0xFF3B2F27),
    onSurfaceVariant = Color(0xFFD8C7BA),
    outline = Color(0xFFA08D82),
    outlineVariant = Color(0xFF53443A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Fixed accent colours used for state dots and the header gradient. */
object AppAccent {
    val HeaderStart = Color(0xFFFFA940)
    val HeaderEnd = Color(0xFFF76707)
    val Recording = Color(0xFFE03131)
    val Ready = Color(0xFF2F9E44)
}

@Composable
fun HyMtTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
