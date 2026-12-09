package ro.cristiancasapu.karaoke.ui

import android.content.Context
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.progress.Eta
import ro.cristiancasapu.karaoke.progress.LiveWork
import ro.cristiancasapu.karaoke.progress.ServerActivity
import ro.cristiancasapu.karaoke.progress.WorkKind

/** The server's step codes, in the app's own words (#58). A code the app does not know is never shown. */
object StageTexts {
    private fun stage(kind: WorkKind, a: ServerActivity?): Int = when (kind) {
        WorkKind.LYRICS -> lyrics(a?.stage) ?: R.string.lyrics_loading
        WorkKind.JOB -> job(a) ?: R.string.stage_working
        // One bar for the whole negative: the song's own steps come first.
        WorkKind.NEGATIVE -> job(a) ?: when (a?.stage) {
            "upload" -> R.string.stage_upload
            "separating" -> R.string.stage_separating
            "fetch" -> R.string.stage_fetch
            "encode" -> R.string.stage_encode
            "sources" -> R.string.stage_sources
            "model_download" -> R.string.stage_model
            "finding_original" -> R.string.stage_find_original
            "transcribing" -> R.string.stage_transcribing
            "aligning" -> R.string.stage_aligning
            else -> R.string.stage_working
        }
    }

    private fun job(a: ServerActivity?): Int? = when (a?.stage) {
        "download" -> if (a.detail == "search") R.string.stage_find_song else R.string.stage_download
        "convert" -> R.string.stage_convert
        "lyrics" -> lyrics(a.detail) ?: R.string.lyrics_loading
        "analysis" -> R.string.stage_analysis
        else -> null
    }

    private fun lyrics(code: String?): Int? = when (code) {
        "meta" -> R.string.stage_meta
        "store" -> R.string.stage_store
        "artist_title", "providers" -> R.string.stage_artist_title
        "title_only" -> R.string.stage_title_only
        "canonical" -> R.string.stage_canonical
        "web_search" -> R.string.stage_web
        "ai" -> R.string.stage_ai
        "credits" -> R.string.stage_credits
        "ranking" -> R.string.stage_ranking
        else -> null
    }

    fun text(ctx: Context, kind: WorkKind, a: ServerActivity?): String {
        if (a?.stage == "queued") {
            val place = a.queuePosition ?: 0
            return if (place > 0) ctx.getString(R.string.stage_queued_at, place) else ctx.getString(R.string.stage_queued)
        }
        val base = ctx.getString(stage(kind, a))
        val found = a?.found ?: 0
        return if (kind == WorkKind.LYRICS && found > 0) {
            ctx.getString(R.string.stage_with_found, base, ctx.resources.getQuantityString(R.plurals.stage_found, found, found))
        } else base
    }

    fun eta(ctx: Context, e: Eta): String = when (e) {
        Eta.Soon -> ctx.getString(R.string.eta_soon)
        is Eta.Seconds -> ctx.resources.getQuantityString(R.plurals.eta_seconds, e.n, e.n)
        is Eta.Minutes -> ctx.resources.getQuantityString(R.plurals.eta_minutes, e.n, e.n)
    }
}

private const val TEXT_TICK_MS = 250L

/** What is being done, how far it is and how long is left; the percent moves between two answers of the server. */
@Composable
fun LiveProgress(live: LiveWork, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val activity by live.activity.collectAsState()
    // Re-read about every frame while on screen (in tests the clock is read once).
    // The bar is drawn anew every frame (the clock is read only where it is drawn); the texts change a few times a second.
    var frame by remember(live) { mutableLongStateOf(live.now()) }
    var now by remember(live) { mutableLongStateOf(live.now()) }
    LaunchedEffect(live, activity) {
        frame = live.now(); now = frame
        while (true) withInfiniteAnimationFrameMillis {
            frame = live.now()
            if (frame - now >= TEXT_TICK_MS) now = frame
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(StageTexts.text(ctx, live.kind, activity), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (live.measured) {
            val f = live.fraction(now)
            LinearProgressIndicator(progress = { live.fraction(frame) }, modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp).testTag("live-bar"))
            val percent = (f * 100).toInt()
            val left = live.eta(now)?.let { StageTexts.eta(ctx, it) }
            Text(
                if (left == null) ctx.getString(R.string.live_percent, percent) else ctx.getString(R.string.live_percent_eta, percent, left),
                style = MaterialTheme.typography.titleMedium,
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp).testTag("live-bar"))
        }
    }
}
