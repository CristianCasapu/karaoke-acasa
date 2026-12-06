package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerDefaultsTest {
    private val d = ServerDefaults("https://srv.example:2053/", "k".repeat(32))

    @Test
    fun emptySettingsUseTheBuiltInServer() {
        assertEquals("https://srv.example:2053", d.url(""))
        assertEquals("k".repeat(32), d.token(null))
    }

    @Test
    fun savedValuesWin() {
        assertEquals("https://alt", d.url("https://alt"))
        assertEquals("t", d.token("t"))
    }

    @Test
    fun debugBuildsWithoutSecretsHaveNoToken() {
        val none = ServerDefaults("", "")
        assertEquals("", none.url(""))
        assertEquals(null, none.token(null))
    }
}
