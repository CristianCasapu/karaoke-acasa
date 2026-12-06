package ro.cristiancasapu.karaoke.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import ro.cristiancasapu.karaoke.R
import java.io.File

/** "Trimite aplicația": the permanent link to the latest release, or the APK file itself. */
object ShareApp {
    const val LATEST = "https://github.com/CristianCasapu/karaoke-acasa/releases/latest"

    fun bestApk(installed: File, installedVersion: String, downloaded: File?, downloadedVersion: String?): File =
        if (downloaded != null && downloadedVersion != null && Version.isNewer(downloadedVersion, installedVersion)) downloaded else installed

    fun linkIntent(ctx: Context): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, ctx.getString(R.string.share_text, LATEST))
    }

    fun apkIntent(ctx: Context, apk: File, version: String): Intent {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val copy = File(dir, "karaoke-acasa-$version.apk")
        apk.copyTo(copy, overwrite = true)
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", copy)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(copy.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun chooser(ctx: Context, i: Intent): Intent =
        Intent.createChooser(i, ctx.getString(R.string.share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
