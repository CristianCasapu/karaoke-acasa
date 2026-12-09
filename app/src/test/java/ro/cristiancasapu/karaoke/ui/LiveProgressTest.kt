package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.progress.Eta
import ro.cristiancasapu.karaoke.progress.LiveWork
import ro.cristiancasapu.karaoke.progress.ServerActivity
import ro.cristiancasapu.karaoke.progress.WorkKind
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** #58 (owner, 2026-12-09): the bar says, in Romanian, what the server is doing, how far it is and how long is left. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class LiveProgressTest {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun text(kind: WorkKind, a: ServerActivity?) = StageTexts.text(ctx, kind, a)

    @Test
    fun everyStepOfTheLyricsSearchHasItsText() {
        assertEquals("Caut versurile…", text(WorkKind.LYRICS, null))
        assertEquals("Caut informațiile piesei…", text(WorkKind.LYRICS, ServerActivity("meta")))
        assertEquals("Mă uit în biblioteca de versuri…", text(WorkKind.LYRICS, ServerActivity("store")))
        assertEquals("Caut după artist și titlu…", text(WorkKind.LYRICS, ServerActivity("artist_title")))
        assertEquals("Caut doar după titlu…", text(WorkKind.LYRICS, ServerActivity("title_only")))
        assertEquals("Caut pe internet…", text(WorkKind.LYRICS, ServerActivity("web_search")))
        assertEquals("Întreb asistentul AI…", text(WorkKind.LYRICS, ServerActivity("ai")))
        assertEquals("Caut autorii versurilor…", text(WorkKind.LYRICS, ServerActivity("credits")))
        assertEquals("Aleg cele mai bune variante…", text(WorkKind.LYRICS, ServerActivity("ranking")))
        // A step the app does not know yet is never shown as a code.
        assertEquals("Caut versurile…", text(WorkKind.LYRICS, ServerActivity("ceva_nou")))
    }

    @Test
    fun theNegativeAndTheJobHaveTheirOwn() {
        assertEquals("Descarc piesa…", text(WorkKind.JOB, ServerActivity("download")))
        assertEquals("Caut piesa…", text(WorkKind.JOB, ServerActivity("download", "search")))
        assertEquals("Pregătesc sunetul…", text(WorkKind.JOB, ServerActivity("convert")))
        assertEquals("Caut versurile…", text(WorkKind.JOB, ServerActivity("lyrics")))
        assertEquals("Analizez piesa…", text(WorkKind.JOB, ServerActivity("analysis")))
        assertEquals("Trimit piesa la separare…", text(WorkKind.NEGATIVE, ServerActivity("upload")))
        assertEquals("Scot vocea…", text(WorkKind.NEGATIVE, ServerActivity("separating")))
        assertEquals("Aduc negativul…", text(WorkKind.NEGATIVE, ServerActivity("fetch")))
        assertEquals("Pregătesc negativul…", text(WorkKind.NEGATIVE, ServerActivity("encode")))
        assertEquals("Scriu versurile din cântec…", text(WorkKind.NEGATIVE, ServerActivity("transcribing")))
        assertEquals("Potrivesc versurile cu muzica…", text(WorkKind.NEGATIVE, ServerActivity("aligning")))
        assertEquals("Lucrez…", text(WorkKind.NEGATIVE, ServerActivity("ceva_nou")))
    }

    @Test
    fun waitingInLineAndWhatWasFoundAreSaid() {
        assertEquals("La rând, locul 2…", text(WorkKind.NEGATIVE, ServerActivity("queued", queuePosition = 2)))
        assertEquals("La rând…", text(WorkKind.JOB, ServerActivity("queued")))
        assertEquals("Caut doar după titlu… (o variantă găsită)", text(WorkKind.LYRICS, ServerActivity("title_only", found = 1)))
        assertEquals("Caut pe internet… (3 variante găsite)", text(WorkKind.LYRICS, ServerActivity("web_search", found = 3)))
    }

    @Test
    fun theTimeLeftIsSaidInWords() {
        assertEquals("încă puțin", StageTexts.eta(ctx, Eta.Soon))
        assertEquals("încă aproximativ 10 secunde", StageTexts.eta(ctx, Eta.Seconds(10)))
        assertEquals("încă aproximativ 25 de secunde", StageTexts.eta(ctx, Eta.Seconds(25)))
        assertEquals("încă aproximativ un minut", StageTexts.eta(ctx, Eta.Minutes(1)))
        assertEquals("încă aproximativ 3 minute", StageTexts.eta(ctx, Eta.Minutes(3)))
        assertEquals("încă aproximativ 20 de minute", StageTexts.eta(ctx, Eta.Minutes(20)))
    }

    @Test
    fun theBarShowsTheStepThePercentAndTheTimeLeft() {
        var clock = 0L
        val live = LiveWork(WorkKind.LYRICS, typicalSec = null, clock = { clock })
        live.sample(ServerActivity("artist_title", progress = 40, etaSec = 22.0, found = 0))
        rule.setContent { KaraokeTheme { LiveProgress(live) } }
        rule.onNodeWithText("Caut după artist și titlu…").assertExists()
        rule.onNodeWithText("40% · încă aproximativ 20 de secunde").assertExists()
        rule.onNodeWithTag("live-bar").assertExists()
    }

    /** An old server says nothing: the text of the work, no made-up percent. */
    @Test
    fun withoutAnythingFromTheServerOnlyTheWorkIsNamed() {
        val live = LiveWork(WorkKind.LYRICS, typicalSec = null, clock = { 0L })
        rule.setContent { KaraokeTheme { LiveProgress(live) } }
        rule.onNodeWithText("Caut versurile…").assertExists()
        rule.onNodeWithText("0%", substring = true).assertDoesNotExist()
    }
}
