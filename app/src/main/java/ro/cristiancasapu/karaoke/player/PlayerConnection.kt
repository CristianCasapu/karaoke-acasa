package ro.cristiancasapu.karaoke.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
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
) {
    /** The title, else the file name: never empty while a song is loaded (plan reparații B8). */
    val label: String get() = title.ifBlank { path?.let { java.io.File(it).nameWithoutExtension }.orEmpty() }
}

/** The UI side of PlaybackService: a MediaController plus the state the screens show. */
/** [connect] false: no playback session (screenshots on the JVM). */
class PlayerConnection(context: Context, connect: Boolean = true) {
    private val _state = MutableStateFlow(NowPlaying())
    val state: StateFlow<NowPlaying> = _state
    private val _connected = MutableStateFlow(false)
    /** True once the playback session answered: from then on [state] tells which song is loaded. */
    val connected: StateFlow<Boolean> = _connected
    private var controller: MediaController? = null
    private var mode = PlayMode.NEXT

    /** Applied at once to the running player; "doar piesa curentă" takes effect from the next song started. */
    fun setMode(m: PlayMode) {
        mode = m
        controller?.let(::applyMode)
    }

    private fun applyMode(c: MediaController) {
        val p = mode.plan()
        c.repeatMode = p.repeat
        c.shuffleModeEnabled = p.shuffle
    }
    // Never crash the app when the playback session cannot be reached: the screens just show nothing playing.
    private val future = if (!connect) null else runCatching {
        MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
    }.getOrNull()

    init {
        future?.addListener({
            val c = runCatching { future!!.get() }.getOrNull() ?: return@addListener
            controller = c
            applyMode(c)
            applyPitch(c)
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = refresh()
            })
            refresh()
            _connected.value = true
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
        val (queued, first) = mode.queue(items, start)
        c.setMediaItems(queued, first, 0)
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
    /** Stops and empties the queue: the session goes idle, so its notification and the "se redă acum" bar go away. */
    fun stop() {
        controller?.run { stop(); clearMediaItems() }
        _state.value = NowPlaying()
    }
    /** The wanted pitch factor (#41); kept until the controller connects, and kept across songs by the player. */
    private var pitch = 1f

    /** Higher or lower without a change of speed (Media3's Sonic). */
    fun setPitch(factor: Float) {
        pitch = factor
        controller?.let { applyPitch(it) }
    }

    private fun applyPitch(c: MediaController) {
        if (c.playbackParameters.pitch != pitch) c.playbackParameters = PlaybackParameters(1f, pitch)
    }

    /** Songs gone to the trash leave the queue, so playback never reaches a missing file (review I5). */
    fun forget(paths: Set<String>) {
        val c = controller ?: return
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (i != c.currentMediaItemIndex && c.getMediaItemAt(i).mediaId in paths) c.removeMediaItem(i)
        }
    }
    fun seekTo(ms: Long) = controller?.seekTo(ms)
    fun back10() = controller?.seekBack()
    fun fwd10() = controller?.seekForward()
    fun previous() = controller?.seekToPreviousMediaItem()
    fun next() = controller?.seekToNextMediaItem()

    fun release() { future?.let { MediaController.releaseFuture(it) } }
}
