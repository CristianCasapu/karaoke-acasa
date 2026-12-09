package ro.cristiancasapu.karaoke.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.R
import java.io.File

/**
 * Emulator test 2026-12-07: on a tablet set to English the app said „3 de piese” and „Muți 1 piese”.
 * The app is only in Romanian, so it counts with the Romanian rules (o piesă, 3 piese, 20 de piese) whatever the tablet's language.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ro")
class PluralTextsTest {
    private val ro: Context = ApplicationProvider.getApplicationContext()

    private fun q(ctx: Context, id: Int, n: Int, vararg extra: Any) = ctx.resources.getQuantityString(id, n, n, *extra)

    @Test
    fun songs() {
        assertEquals("o piesă", q(ro, R.plurals.songs, 1))
        assertEquals("3 piese", q(ro, R.plurals.songs, 3))
        assertEquals("20 de piese", q(ro, R.plurals.songs, 20))
    }

    @Test
    fun filesNamesAndTimes() {
        assertEquals("un fișier", q(ro, R.plurals.files_n, 1))
        assertEquals("2 fișiere", q(ro, R.plurals.files_n, 2))
        assertEquals("20 de fișiere", q(ro, R.plurals.files_n, 20))
        assertEquals("un nume", q(ro, R.plurals.names_n, 1))
        assertEquals("20 de nume", q(ro, R.plurals.names_n, 20))
        assertEquals("Am înlocuit o dată.", q(ro, R.plurals.replaced_n, 1))
        assertEquals("Am înlocuit de 3 ori.", q(ro, R.plurals.replaced_n, 3))
        assertEquals("Am înlocuit de 20 de ori.", q(ro, R.plurals.replaced_n, 20))
    }

    @Test
    fun moveConfirmForOneSong() {
        assertEquals("Muți o piesă în „Arhiva”? Versurile ei se mută odată cu ea.", q(ro, R.plurals.move_confirm, 1, "Arhiva"))
        assertEquals("Muți 3 piese în „Arhiva”? Versurile lor se mută odată cu ele.", q(ro, R.plurals.move_confirm, 3, "Arhiva"))
    }

    @Test
    fun organizeCounts() {
        assertEquals("Organizarea rulează acum: 1 din un fișier.", ro.resources.getQuantityString(R.plurals.organize_running_n, 1, 1, 1))
        assertEquals("Organizarea rulează acum: 3 din 20 de fișiere.", ro.resources.getQuantityString(R.plurals.organize_running_n, 20, 3, 20))
        assertEquals("1 nesigur", q(ro, R.plurals.unsure_n, 1))
        assertEquals("2 neschimbate", q(ro, R.plurals.unchanged_n, 2))
        assertEquals("1 amânat (AI indisponibil)", q(ro, R.plurals.deferred_n, 1))
        assertEquals("Unul nu a putut fi pus înapoi (numele vechi e ocupat sau fișierul lipsește); îl poți anula din nou din „Organizează biblioteca”.", q(ro, R.plurals.undone_failed, 1))
    }

    /** Guard: no count glued to a noun outside <plurals> („%1$d piese” says „1 piese”). */
    @Test
    fun noCountedNounOutsidePlurals() {
        val xml = File("src/main/res/values/strings.xml").readText()
        val singles = Regex("""<string name="([^"]+)">([^<]*)</string>""").findAll(xml)
            .filter { Regex("""%(\d\$)?d\s+(de\s+)?(piese|fișiere|ori|nume|nesigure|neschimbate|amânate)""").containsMatchIn(it.groupValues[2]) }
            .map { it.groupValues[1] }.toList()
        assertTrue("numbers glued to nouns outside <plurals>: $singles", singles.isEmpty())
    }
}
