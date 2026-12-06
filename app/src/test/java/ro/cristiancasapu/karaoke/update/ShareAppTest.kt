package ro.cristiancasapu.karaoke.update

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ShareAppTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun bestApkIsTheDownloadedOneOnlyWhenNewer() {
        val inst = File("i.apk")
        val dl = File("d.apk")
        assertEquals(dl, ShareApp.bestApk(inst, "0.1.0", dl, "0.2.0"))
        assertEquals(inst, ShareApp.bestApk(inst, "0.2.0", dl, "0.2.0"))
        assertEquals(inst, ShareApp.bestApk(inst, "0.2.0", null, null))
    }

    @Test
    fun linkIntentCarriesTextAndLatestLink() {
        val i = ShareApp.linkIntent(ctx)
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("text/plain", i.type)
        val text = i.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(text.startsWith("Karaoke Acasă:"))
        assertTrue(text.endsWith("https://github.com/CristianCasapu/karaoke-acasa/releases/latest"))
    }

    @Test
    fun apkIntentSharesAContentUriWithReadPermission() {
        val apk = File(ctx.cacheDir, "x.apk").apply { writeText("apk") }
        val i = ShareApp.apkIntent(ctx, apk, "0.2.0")
        assertEquals("application/vnd.android.package-archive", i.type)
        @Suppress("DEPRECATION")
        val uri = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString().endsWith("karaoke-acasa-0.2.0.apk"))
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("apk", File(ctx.cacheDir, "share/karaoke-acasa-0.2.0.apk").readText())
    }
}
