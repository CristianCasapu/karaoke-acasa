package ro.cristiancasapu.karaoke.log

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.BuildConfig
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DeviceProfileTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Before fun clean() { File(ctx.filesDir, "log").deleteRecursively() }

    @Test
    fun profileDescribesThePhoneAndTheInstall() {
        val p = DeviceProfiles.collect(ctx)
        assertEquals(LogSetup.installId(ctx), p.install_id)
        assertEquals(35, p.sdk)
        assertEquals(BuildConfig.VERSION_NAME, p.app_version)
        assertEquals(411, p.screen.smallest_width_dp)
        assertTrue(p.screen.density_dpi > 0 && p.screen.width_px > 0)
        assertTrue(p.abis.isNotEmpty() || p.model.isNotEmpty())
        assertTrue(p.locale.isNotEmpty() && p.timezone.isNotEmpty())
        assertTrue(Regex("^[A-Za-z0-9-]{8,64}$").matches(p.install_id))
    }

    @Test
    fun sentOncePerVersionAndAgainAfterAnUpdate() = runTest {
        val sent = mutableListOf<DeviceProfile>()
        var answer = true
        val send: suspend (DeviceProfile) -> Boolean = { sent += it; answer }
        assertTrue(DeviceProfiles.ensure(ctx, send))
        assertFalse(DeviceProfiles.ensure(ctx, send)) // already sent for this version
        assertEquals(1, sent.size)
        File(ctx.filesDir, "log/profile_sent").writeText("0.0.1") // as if the app was updated since
        assertTrue(DeviceProfiles.ensure(ctx, send))
        assertEquals(2, sent.size)
    }

    @Test
    fun aFailedSendIsTriedAgainNextTime() = runTest {
        var calls = 0
        assertFalse(DeviceProfiles.ensure(ctx) { calls++; false })
        assertTrue(DeviceProfiles.ensure(ctx) { calls++; true })
        assertEquals(2, calls)
    }

    @Test
    fun registerPostsTheProfileWithTheToken() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"install_id":"x","first_seen":"a","last_seen":"b"}"""))
        server.start()
        val ok = TelemetryApi(server.url("").toString().trimEnd('/'), "tok", OkHttpClient()).register(DeviceProfiles.collect(ctx))
        val req = server.takeRequest()
        server.shutdown()
        assertTrue(ok)
        assertEquals("/api/v1/devices", req.path)
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals(35, body["sdk"]!!.jsonPrimitive.int)
        assertTrue(body["screen"]!!.jsonObject.containsKey("density_dpi"))
    }
}
