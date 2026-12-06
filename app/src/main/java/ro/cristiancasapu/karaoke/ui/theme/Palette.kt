package ro.cristiancasapu.karaoke.ui.theme

import kotlin.math.pow

/** Colors as ARGB longs, so the contrast rules are tested on the JVM (CLAUDE.md: text >= 7:1). */
data class Palette(
    val primary: Long,
    val onPrimary: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val karaokeLine: Long,
    val karaokeLineBg: Long,
) {
    companion object {
        val Light = Palette(
            primary = 0xFF0B3D91, onPrimary = 0xFFFFFFFF,
            background = 0xFFFFFFFF, onBackground = 0xFF111111,
            surface = 0xFFFFFFFF, onSurface = 0xFF111111,
            surfaceVariant = 0xFFE8ECF4, onSurfaceVariant = 0xFF2B2F36,
            karaokeLine = 0xFF0B3D91, karaokeLineBg = 0xFFDDE7FB,
        )
        val Dark = Palette(
            primary = 0xFFAFCBFF, onPrimary = 0xFF061A3A,
            background = 0xFF000000, onBackground = 0xFFF2F2F2,
            surface = 0xFF121212, onSurface = 0xFFF2F2F2,
            surfaceVariant = 0xFF23272E, onSurfaceVariant = 0xFFD6DAE2,
            karaokeLine = 0xFFFFE082, karaokeLineBg = 0xFF2E2A1A,
        )
    }
}

private fun channel(c: Long, shift: Int): Double {
    val v = ((c shr shift) and 0xFF) / 255.0
    return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
}

private fun luminance(c: Long) = 0.2126 * channel(c, 16) + 0.7152 * channel(c, 8) + 0.0722 * channel(c, 0)

/** WCAG 2.1 contrast ratio between two opaque colors. */
fun contrast(a: Long, b: Long): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}
