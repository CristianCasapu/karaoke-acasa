package ro.cristiancasapu.karaoke.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalPalette = staticCompositionLocalOf { Palette.Light }

@Composable
fun KaraokeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) Palette.Dark else Palette.Light
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(p.primary), onPrimary = Color(p.onPrimary),
            background = Color(p.background), onBackground = Color(p.onBackground),
            surface = Color(p.surface), onSurface = Color(p.onSurface),
            surfaceVariant = Color(p.surfaceVariant), onSurfaceVariant = Color(p.onSurfaceVariant),
            secondaryContainer = Color(p.secondaryContainer), onSecondaryContainer = Color(p.onSecondaryContainer),
            surfaceContainerLowest = Color(p.surfaceContainerLowest), surfaceContainerLow = Color(p.surfaceContainerLow),
            surfaceContainer = Color(p.surfaceContainer), surfaceContainerHigh = Color(p.surfaceContainerHigh),
            surfaceContainerHighest = Color(p.surfaceContainerHighest),
        )
    } else {
        lightColorScheme(
            primary = Color(p.primary), onPrimary = Color(p.onPrimary),
            background = Color(p.background), onBackground = Color(p.onBackground),
            surface = Color(p.surface), onSurface = Color(p.onSurface),
            surfaceVariant = Color(p.surfaceVariant), onSurfaceVariant = Color(p.onSurfaceVariant),
            secondaryContainer = Color(p.secondaryContainer), onSecondaryContainer = Color(p.onSecondaryContainer),
            surfaceContainerLowest = Color(p.surfaceContainerLowest), surfaceContainerLow = Color(p.surfaceContainerLow),
            surfaceContainer = Color(p.surfaceContainer), surfaceContainerHigh = Color(p.surfaceContainerHigh),
            surfaceContainerHighest = Color(p.surfaceContainerHighest),
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
