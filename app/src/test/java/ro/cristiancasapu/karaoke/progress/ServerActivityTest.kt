package ro.cristiancasapu.karaoke.progress

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** #58: what the server says it is doing, read without ever failing on a field it adds, drops or mistypes. */
class ServerActivityTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun read(s: String) = ServerActivity.from(Json.parseToJsonElement(s))

    @Test
    fun theWholeObjectIsRead() {
        val a = read("""{"stage":"lyrics","detail":"providers","step":3,"steps":5,"progress":47,"eta_seconds":21,
            "elapsed_seconds":12.5,"queue_position":0,"found":2,"machine":null,"started_at":"x","new":1}""")!!
        assertEquals(ServerActivity("lyrics", "providers", 3, 5, 47, 21.0, 12.5, 0, 2), a)
    }

    @Test
    fun anythingCanBeMissingOrOdd() {
        assertEquals(ServerActivity("queued"), read("""{"stage":"queued","progress":null,"eta_seconds":"soon","step":"x"}"""))
        assertEquals(ServerActivity(null, progress = 100), read("""{"progress":140}"""))
        assertEquals(ServerActivity(null, progress = 0, etaSec = 0.0), read("""{"progress":-3,"eta_seconds":-9}"""))
        assertNull(read("null"))
        assertNull(read("[1]"))
        assertNull(read("\"x\""))
    }

    /** How long such work took before, on this device: the estimate when the server gives none. */
    @Test
    fun theTypicalDurationIsTheMedianOfTheLastRuns() {
        val f = File(tmp.root, "d/durate.txt")
        assertNull(DurationStats(f).typical("lyrics"))
        val s = DurationStats(f)
        for (v in listOf(5.0, 7.0, 60.0)) s.record("lyrics", v)
        s.record("negative", 55.0)
        assertEquals(7.0, DurationStats(f).typical("lyrics")!!, 0.01)
        assertEquals(55.0, DurationStats(f).typical("negative")!!, 0.01)
        // Only the last twenty count, and nonsense is not kept.
        for (i in 1..20) s.record("lyrics", 10.0)
        s.record("lyrics", -1.0); s.record("lyrics", Double.NaN); s.record("lyrics", 1e9)
        assertEquals(10.0, DurationStats(f).typical("lyrics")!!, 0.01)
        f.writeText("strica\tt\n\nlyrics\n")
        assertNull(DurationStats(f).typical("lyrics"))
    }
}
