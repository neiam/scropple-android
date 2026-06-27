package org.neiam.scropple.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palette borrowed from dms ("afterdark" / "her") so Scropple shares its identity.
private val AfterDark = darkColorScheme(
    primary = Color(0xFF7B79B5),
    secondary = Color(0xFFACABD5),
    background = Color(0xFF201D65),
    surface = Color(0xFF2A2675),
    onPrimary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFE7E6F5),
    onSurface = Color(0xFFE7E6F5),
)

private val Her = lightColorScheme(
    primary = Color(0xFFB57979),
    secondary = Color(0xFFD5ABAB),
    background = Color(0xFFFDF5F5),
    surface = Color(0xFFFFFFFF),
)

@Composable
fun ScroppleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) AfterDark else Her,
        content = content,
    )
}
