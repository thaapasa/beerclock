package fi.tuska.beerclock.wear.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme

/**
 * Seeded from the phone app's dark palette (shared ui/theme/Color.kt) so the
 * watch matches the phone brand colors. Surfaces/background stay at the Wear
 * defaults (black) as is conventional on watches.
 */
private val BeerclockColors = ColorScheme(
    primary = Color(0xFF63D3FF),
    primaryDim = Color(0xFF006783),
    onPrimary = Color(0xFF003545),
    primaryContainer = Color(0xFF004D63),
    onPrimaryContainer = Color(0xFFBCE9FF),
    secondary = Color(0xFFB4CAD5),
    onSecondary = Color(0xFF1E333C),
    secondaryContainer = Color(0xFF354A53),
    onSecondaryContainer = Color(0xFFD0E6F2),
    tertiary = Color(0xFFC5C2EA),
    onTertiary = Color(0xFF2E2D4D),
    tertiaryContainer = Color(0xFF454364),
    onTertiaryContainer = Color(0xFFE2DFFF),
    onSurface = Color(0xFFE1E2E4),
    onSurfaceVariant = Color(0xFFC0C8CD),
    outline = Color(0xFF8A9297),
    outlineVariant = Color(0xFF40484C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun BeerclockTheme(
    content: @Composable () -> Unit,
) {
    // Watch-face-derived colors on Wear OS 6+, brand palette otherwise —
    // mirrors the phone's dynamic-palette-with-fallback pattern
    val colorScheme = dynamicColorScheme(LocalContext.current) ?: BeerclockColors
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
