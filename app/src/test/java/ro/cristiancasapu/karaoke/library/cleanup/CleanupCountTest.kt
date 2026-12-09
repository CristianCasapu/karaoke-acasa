package ro.cristiancasapu.karaoke.library.cleanup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.cristiancasapu.karaoke.library.Track
import java.io.File

/** Final review #1: "Organizează biblioteca" counts the untidy files every time, not only before the first run. */
@RunWith(RobolectricTestRunner::class)
class CleanupCountTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private fun t(name: String) = Track(File("/s/Music/$name.mp3"), name, "", 1000, 0)
    private val tracks = listOf(t("Artistul Unu - Melodia Unu - melodie"), t("melodia doi copie"), t("track03"))

    @Test
    fun countsUntidyFilesBeforeTheFirstRun() {
        File(ctx.filesDir, "cleanup").deleteRecursively()
        assertEquals(2, Cleanup.toOrganize(ctx, tracks, emptyMap()))
    }

    @Test
    fun stillCountsUntidyFilesAfterTheFirstManualRun() {
        Cleanup.markFirstDone(ctx)
        assertEquals(2, Cleanup.toOrganize(ctx, tracks, emptyMap()))
    }
}
