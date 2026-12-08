package ro.cristiancasapu.karaoke

import org.junit.Assert.assertTrue
import org.junit.Test
import ro.cristiancasapu.karaoke.ui.theme.Palette
import ro.cristiancasapu.karaoke.ui.theme.contrast

class ThemeContrastTest {
    private fun check(name: String, fg: Long, bg: Long, min: Double) {
        val c = contrast(fg, bg)
        assertTrue("$name: contrast %.2f < $min".format(c), c >= min)
    }

    @Test
    fun textHasAtLeast7to1() {
        for ((mode, p) in listOf("light" to Palette.Light, "dark" to Palette.Dark)) {
            check("$mode onBackground", p.onBackground, p.background, 7.0)
            check("$mode onSurface", p.onSurface, p.surface, 7.0)
            check("$mode onSurfaceVariant", p.onSurfaceVariant, p.surface, 7.0)
            check("$mode karaoke line", p.karaokeLine, p.surface, 7.0)
            check("$mode onPrimary", p.onPrimary, p.primary, 7.0)
        }
    }

    @Test
    fun dimmedLyricLinesOnTheDarkStageStayAbove7to1() {
        val p = Palette.Dark
        fun mix(fg: Long, bg: Long, a: Double): Long {
            fun ch(c: Long, sh: Int) = (c shr sh) and 0xFF
            fun m(sh: Int) = Math.round(ch(fg, sh) * a + ch(bg, sh) * (1 - a))
            return 0xFF000000 or (m(16) shl 16) or (m(8) shl 8) or m(0)
        }
        check("dark dimmed line", mix(p.onSurface, 0xFF1A0A12, 0.72), 0xFF1A0A12, 7.0)
        check("dark dimmed line on gradient top", mix(p.onSurface, 0xFF3A1428, 0.72), 0xFF3A1428, 7.0)
    }

    /**
     * Plan reparații C3, measured 2026-12-07: hearts and stars are drawn in primary; on every background they sit on
     * (lists, dialogs with Material's default container, the player's dark gradient) they keep 7:1 (8.2 lowest).
     */
    @Test
    fun heartsAndStarsKeep7to1OnEveryBackground() {
        val l = Palette.Light
        for ((name, bg) in listOf("background" to l.background, "surface" to l.surface, "surfaceVariant" to l.surfaceVariant, "dialog" to 0xFFECE6F0))
            check("light stars on $name", l.primary, bg, 7.0)
        val d = Palette.Dark
        for ((name, bg) in listOf("background" to d.background, "surface" to d.surface, "surfaceVariant" to d.surfaceVariant,
            "dialog" to 0xFF2B2930, "gradient top" to 0xFF3A1428, "gradient bottom" to 0xFF12070D))
            check("dark stars on $name", d.primary, bg, 7.0)
    }

    /**
     * #54, the window "Alege versurile": the cards are surfaceVariant on a plain surface. Their text (onSurface), the
     * coloured row of marks and the chorus label (primary) keep 7:1. A guard on the palette: it holds as written.
     */
    @Test
    fun theVersionsWindowKeeps7to1() {
        for ((mode, p) in listOf("light" to Palette.Light, "dark" to Palette.Dark)) {
            check("$mode card text", p.onSurface, p.surfaceVariant, 7.0)
            check("$mode card marks", p.primary, p.surfaceVariant, 7.0)
            check("$mode chorus label", p.primary, p.surface, 7.0)
        }
    }

    /** #54: the label "Refren" and the chorus bar are primary, on the player's dark stage (its three shades). */
    @Test
    fun theChorusLabelIsReadable() {
        val d = Palette.Dark
        for ((name, bg) in listOf("top" to 0xFF3A1428, "middle" to 0xFF1A0A12, "bottom" to 0xFF12070D)) check("chorus label on the stage, $name", d.primary, bg, 7.0)
    }

    @Test
    fun formulaMatchesWcagReference() {
        assertTrue(contrast(0xFF000000, 0xFFFFFFFF) in 20.99..21.01)
        assertTrue(contrast(0xFF777777, 0xFFFFFFFF) in 4.47..4.49)
    }
}
