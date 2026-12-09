package ro.cristiancasapu.karaoke.ui.activity

import org.junit.Assert.assertEquals
import org.junit.Test

/** The activity bar's line (emulator test of #58, 2026-12-09: a negative read "Fac negativul · 2/100"). */
class ActivityLineTest {
    @Test
    fun aCountIsShownAsACount() {
        assertEquals("Caut versurile · 37/412", Task(1, TaskKind.LYRICS, "Caut versurile", 37, 412, null).line())
        assertEquals("Curăț · 2/100", Task(1, TaskKind.CLEANUP, "Curăț", 2, 100, null).line())
    }

    @Test
    fun aPercentIsShownAsAPercent() {
        assertEquals("Fac negativul · 2%", Task(1, TaskKind.NEGATIVE, "Fac negativul", 2, 100, null, percent = true).line())
        assertEquals("Fac negativul", Task(1, TaskKind.NEGATIVE, "Fac negativul", null, null, null, percent = true).line())
    }
}
