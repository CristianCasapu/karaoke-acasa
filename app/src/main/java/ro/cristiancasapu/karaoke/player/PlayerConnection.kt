package ro.cristiancasapu.karaoke.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ro.cristiancasapu.karaoke.library.Track

data class NowPlaying(
    val path: String? = null,
    val title: String = "",
    val artist: String? = null,
    val playing: Boolean = false,
    val durationMs: Long = 0,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
)

/** The UI side of PlaybackService: a MediaController plus the state the screens show. */
class PlayerConnection(context: Context) {
    private val _state = MutableStateFlow(NowPlaying())
    val state: StateFlow<NowPlaying> = _state
    private var controller: MediaController? = null
    private val future = MediaController.Builder(
        context, SessionToken(context, ComponentName(context, PlaybackService::class.java)),
    ).buildAsync()

    init {
        future.addListener({
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = refresh()
            })
            refresh()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun refresh() {
        val c = controller ?: return
        val md = c.mediaMetadata
        _state.value = NowPlaying(
            path = c.currentMediaItem?.mediaId,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString(),
            playing = c.isPlaying,
            durationMs = c.duration.coerceAtLeast(0),
            hasPrevious = c.hasPreviousMediaItem(),
            hasNext = c.hasNextMediaItem(),
        )
    }

    val positionMs: Long get() = controller?.currentPosition ?: 0

    fun play(queue: List<Track>, start: Int) {
        val c = controller ?: return
        val items = queue.map { t ->
            MediaItem.Builder()
                .setMediaId(t.file.path)
                .setUri(Uri.fromFile(t.file))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(t.label).setArtist(t.artist).build())
                .build()
        }
        c.setMediaItems(items, start, 0)
        c.prepare()
        c.play()
    }

    /** A song from a file manager's link, when its real file is not known (no lyrics). */
    fun playUri(uri: Uri, title: String, artist: String?) {
        val c = controller ?: return
        c.setMediaItem(
            MediaItem.Builder().setMediaId(uri.toString()).setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).build()).build(),
        )
        c.prepare()
        c.play()
    }

    fun toggle() = controller?.run { if (isPlaying) pause() else { if (playbackState == Player.STATE_ENDED) seekTo(0); play() } }
    fun seekTo(ms: Long) = controller?.seekTo(ms)
    fun back10() = controller?.seekBack()
    fun fwd10() = controller?.seekForward()
    fun previous() = controller?.seekToPreviousMediaItem()
    fun next() = controller?.seekToNextMediaItem()

    fun release() = MediaController.releaseFuture(future)
}
