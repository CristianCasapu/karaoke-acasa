package ro.cristiancasapu.karaoke

import org.junit.Assert.assertEquals
import org.junit.Test

class AppInfoTest {
    @Test
    fun applicationId() {
        assertEquals("ro.cristiancasapu.karaoke", BuildConfig.APPLICATION_ID)
    }
}
