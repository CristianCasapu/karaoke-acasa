package ro.cristiancasapu.karaoke.log

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlinx.serialization.Serializable
import ro.cristiancasapu.karaoke.BuildConfig
import java.io.File
import java.util.TimeZone

@Suppress("PropertyName")
@Serializable
data class DeviceScreen(val width_px: Int = 0, val height_px: Int = 0, val density_dpi: Int = 0, val smallest_width_dp: Int = 0)

/** `POST /api/v1/devices`: what this install runs on, so a problem can be tied to the phones it happens on. */
@Suppress("PropertyName")
@Serializable
data class DeviceProfile(
    val install_id: String,
    val brand: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val device: String = "",
    val product: String = "",
    val hardware: String = "",
    val android: String = "",
    val sdk: Int = 0,
    val security_patch: String = "",
    val abis: List<String> = emptyList(),
    val screen: DeviceScreen = DeviceScreen(),
    val ram_mb: Int = 0,
    val locale: String = "",
    val timezone: String = "",
    val app_version: String = "",
    val app_build: Int = 0,
)

object DeviceProfiles {
    private fun cut(s: String?) = (s ?: "").take(80)

    fun collect(ctx: Context): DeviceProfile {
        val res = ctx.resources
        val dm = res.displayMetrics
        val ram = runCatching {
            val mi = ActivityManager.MemoryInfo()
            ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
            (mi.totalMem / (1024 * 1024)).toInt()
        }.getOrDefault(0)
        return DeviceProfile(
            install_id = LogSetup.installId(ctx),
            brand = cut(Build.BRAND),
            manufacturer = cut(Build.MANUFACTURER),
            model = cut(Build.MODEL),
            device = cut(Build.DEVICE),
            product = cut(Build.PRODUCT),
            hardware = cut(Build.HARDWARE),
            android = (Build.VERSION.RELEASE ?: "").take(20),
            sdk = Build.VERSION.SDK_INT,
            security_patch = (Build.VERSION.SECURITY_PATCH ?: "").take(20),
            abis = Build.SUPPORTED_ABIS.orEmpty().take(8).map { it.take(80) },
            screen = DeviceScreen(dm.widthPixels, dm.heightPixels, dm.densityDpi, res.configuration.smallestScreenWidthDp),
            ram_mb = ram,
            locale = res.configuration.locales.toLanguageTags().take(40),
            timezone = TimeZone.getDefault().id.take(60),
            app_version = BuildConfig.VERSION_NAME,
            app_build = BuildConfig.VERSION_CODE,
        )
    }

    private fun sentFile(ctx: Context) = File(ctx.filesDir, "log/profile_sent")

    /**
     * Sends the profile at the first start and after each update (once per app version). Returns true when it was
     * sent now; a failure is tried again at the next start.
     */
    suspend fun ensure(ctx: Context, send: suspend (DeviceProfile) -> Boolean): Boolean {
        val f = sentFile(ctx)
        if (runCatching { f.readText().trim() }.getOrNull() == BuildConfig.VERSION_NAME) return false
        if (!runCatching { send(collect(ctx)) }.getOrDefault(false)) return false
        runCatching { f.parentFile?.mkdirs(); f.writeText(BuildConfig.VERSION_NAME) }
        return true
    }
}
