package ro.cristiancasapu.karaoke.settings

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ro.cristiancasapu.karaoke.lyrics.ConnCheck

/**
 * Owner, 2026-12-09: a premium key is checked with the server before it is saved; a bad one is not saved. The
 * built-in key stays in the app either way.
 */
class PremiumKeyTest {
    private var stored: String? = null

    private fun save(typed: String, answer: ConnCheck) = runBlocking {
        PremiumKey.save(typed, check = { answer }, store = { stored = it })
    }

    @Test
    fun aGoodKeyIsSaved() {
        assertEquals(ConnCheck.Ok("0.14.0"), save("  premium-123 ", ConnCheck.Ok("0.14.0")))
        assertEquals("premium-123", stored)
    }

    @Test
    fun aBadKeyIsNotSaved() {
        assertEquals(ConnCheck.BadToken, save("gresita", ConnCheck.BadToken))
        assertNull(stored)
    }

    @Test
    fun noAnswerMeansNotSaved() {
        assertEquals(ConnCheck.Offline, save("premium-123", ConnCheck.Offline))
        assertNull(stored)
    }

    @Test
    fun anEmptyKeyIsNeitherCheckedNorSaved() {
        var asked = false
        runBlocking { PremiumKey.save("  ", check = { asked = true; ConnCheck.Ok("x") }, store = { stored = it }) }
        assertEquals(false, asked)
        assertNull(stored)
    }
}
