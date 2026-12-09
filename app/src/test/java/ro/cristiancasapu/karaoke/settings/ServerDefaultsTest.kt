package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerDefaultsTest {
    private val d = ServerDefaults("https://srv.example:2053/", "k".repeat(32))

    @Test
    fun theBuiltInServerIsUsed() {
        assertEquals("https://srv.example:2053", d.url)
        assertEquals("k".repeat(32), d.token(null))
        assertEquals("k".repeat(32), d.token(""))
    }

    /** Owner, 2026-12-09: a premium key typed in Settings replaces the built-in one. */
    @Test
    fun aSavedKeyWins() {
        assertEquals("t", d.token("t"))
    }

    @Test
    fun debugBuildsWithoutSecretsHaveNoToken() {
        val none = ServerDefaults("", "")
        assertEquals("", none.url)
        assertEquals(null, none.token(null))
    }
}
