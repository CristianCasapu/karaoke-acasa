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
    /** Coral accent: decoration only (underline, badges background), never text on light surfaces. */
    val karaokeLineBg: Long,
    /** Tonal buttons, the sliders' empty track, the activity bar (Material's default was lilac). */
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    /** Menus, dialogs, bottom bars: plum-tinted steps of the surface, text on them is onSurface. */
    val surfaceContainerLowest: Long,
    val surfaceContainerLow: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val surfaceContainerHighest: Long,
) {
    val accent: Long get() = 0xFFFF6F4B

    companion object {
        // Colors of the icon (Recraft, 2026-12-06): plum to coral, on a warm cream.
        val Light = Palette(
            primary = 0xFF7A1C45, onPrimary = 0xFFFFFFFF,
            background = 0xFFFFF8F4, onBackground = 0xFF2A0F1E,
            surface = 0xFFFFFFFF, onSurface = 0xFF2A0F1E,
            surfaceVariant = 0xFFF6EAE6, onSurfaceVariant = 0xFF4A3540,
            karaokeLine = 0xFF7A1C45, karaokeLineBg = 0xFFFF6F4B,
            secondaryContainer = 0xFFF3DCE5, onSecondaryContainer = 0xFF2A0F1E,
            surfaceContainerLowest = 0xFFFFFFFF, surfaceContainerLow = 0xFFFFF8F4, surfaceContainer = 0xFFFAEFEC,
            surfaceContainerHigh = 0xFFF6EAE6, surfaceContainerHighest = 0xFFF1E2E0,
        )
        // The karaoke stage: dark plum, the current line bright white with a coral underline.
        val Dark = Palette(
            primary = 0xFFFFB4A1, onPrimary = 0xFF3A0B14,
            background = 0xFF1A0A12, onBackground = 0xFFFBEFEA,
            surface = 0xFF1F0D17, onSurface = 0xFFFBEFEA,
            surfaceVariant = 0xFF34202B, onSurfaceVariant = 0xFFE6D3DA,
            karaokeLine = 0xFFFFFFFF, karaokeLineBg = 0xFFFF6F4B,
            secondaryContainer = 0xFF4A2A3B, onSecondaryContainer = 0xFFFBEFEA,
            surfaceContainerLowest = 0xFF140810, surfaceContainerLow = 0xFF1F0D17, surfaceContainer = 0xFF26121D,
            surfaceContainerHigh = 0xFF2E1824, surfaceContainerHighest = 0xFF34202B,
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
