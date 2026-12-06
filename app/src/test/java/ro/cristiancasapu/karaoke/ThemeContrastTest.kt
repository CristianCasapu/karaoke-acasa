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

    @Test
    fun formulaMatchesWcagReference() {
        assertTrue(contrast(0xFF000000, 0xFFFFFFFF) in 20.99..21.01)
        assertTrue(contrast(0xFF777777, 0xFFFFFFFF) in 4.47..4.49)
    }
}
