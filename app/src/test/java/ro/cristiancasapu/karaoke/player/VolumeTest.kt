package ro.cristiancasapu.karaoke.player

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class VolumeTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val am = ctx.getSystemService(AudioManager::class.java)

    @Test
    fun setChangesTheMusicStreamAndClamps() {
        val v = Volume(ctx)
        v.set(3)
        assertEquals(3, am.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertEquals(3, v.read().level)
        v.set(v.read().max + 10)
        assertEquals(v.read().max, am.getStreamVolume(AudioManager.STREAM_MUSIC))
        v.set(-4)
        assertEquals(0, v.read().level)
    }

    @Test
    fun stepMovesOneNotch() {
        val v = Volume(ctx)
        v.set(5)
        v.step(+1)
        assertEquals(6, v.read().level)
        v.step(-1); v.step(-1)
        assertEquals(4, v.read().level)
    }
}
