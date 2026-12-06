package ro.cristiancasapu.karaoke.player

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationTapTest {
    @Test
    fun tappingThePlayerNotificationReturnsToTheRunningAppOnThePlayer() {
        val i = NotificationTap.intent(ApplicationProvider.getApplicationContext())
        assertEquals(MainActivity::class.java.name, i.component?.className)
        assertEquals(NotificationTap.ACTION, i.action)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        assertTrue(NotificationTap.opensPlayer(i))
        assertTrue(!NotificationTap.opensPlayer(Intent(Intent.ACTION_MAIN)))
    }
}
