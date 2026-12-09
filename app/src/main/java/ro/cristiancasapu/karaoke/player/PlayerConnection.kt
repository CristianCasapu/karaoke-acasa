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
) {
    /** The title, else the file name: never empty while a song is loaded (plan reparații B8). */
    val label: String get() = title.ifBlank { path?.let { java.io.File(it).nameWithoutExtension }.orEmpty() }

    /** The song's names as the library has them now (corrected while it plays, #49), else as playback began. */
    fun named(track: ro.cristiancasapu.karaoke.library.Track?): NowPlaying =
        if (track == null) this else copy(title = track.label, artist = track.artist)
}

/** The UI side of PlaybackService: a MediaController plus the state the screens show. */
/** [connect] false: no playback session (screenshots on the JVM). */
class PlayerConnection(context: Context, connect: Boolean = true) {
    companion object {
        /** Whether a song given to the player starts by itself: with "Redare automată" on, or when a Play button [asked] for it. */
        fun playsAtOnce(autoPlay: Boolean, asked: Boolean): Boolean = autoPlay || asked
    }

    private val _state = MutableStateFlow(NowPlaying())
    val state: StateFlow<NowPlaying> = _state
    private val _connected = MutableStateFlow(false)
    /** True once the playback session answered: from then on [state] tells which song is loaded. */
    val connected: StateFlow<Boolean> = _connected
    private var controller: MediaController? = null
    private var mode = PlayMode.NEXT

    /** Applied at once to the running player ("Doar asta" too: its stop at the end is the playback service's). */
    fun setMode(m: PlayMode) {
        mode = m
        controller?.let(::applyMode)
    }

    private var autoPlay = false

    /** "Redare automată": off, a song that is opened is loaded and waits for Play (owner, 2026-12-08). */
    fun setAutoPlay(on: Boolean) { autoPlay = on }

    private fun start(c: MediaController, asked: Boolean = false) { if (playsAtOnce(autoPlay, asked)) c.play() else c.pause() }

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
        if (switched != null && c.currentMediaItem?.mediaId != switched?.mediaId) backToNegative(c)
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

    /** [asked]: a Play button was pressed for this song (not a song being opened): it plays whatever "Redare automată" says. */
    fun play(queue: List<Track>, start: Int, asked: Boolean = false) {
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
        start(c, asked)
    }

    /** A song from a file manager's link, when its real file is not known (no lyrics). */
    fun playUri(uri: Uri, title: String, artist: String?) {
        val c = controller ?: return
        c.setMediaItem(
            MediaItem.Builder().setMediaId(uri.toString()).setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).build()).build(),
        )
        c.prepare()
        start(c)
    }

    fun toggle() = controller?.run { if (isPlaying) pause() else { if (playbackState == Player.STATE_ENDED) seekTo(0); play() } }
    /** Stops and empties the queue: the session goes idle, so its notification and the "se redă acum" bar go away. */
    fun stop() {
        controller?.run { stop(); clearMediaItems() }
        _state.value = NowPlaying()
    }
    private val _original = MutableStateFlow(false)
    /** #42: the song that plays is its original (with the voice); each song starts on its negative. */
    val original: StateFlow<Boolean> = _original
    private var switched: MediaItem? = null

    /** Negative ↔ original for the song that plays, from the same second; its id stays the negative's path. */
    fun switchOriginal(on: Boolean) {
        val c = controller ?: return
        val item = c.currentMediaItem ?: return
        val negative = java.io.File(item.mediaId)
        val file = if (on) ro.cristiancasapu.karaoke.negative.Originals.of(negative).takeIf { it.isFile } ?: return else negative
        val pos = c.currentPosition
        val i = c.currentMediaItemIndex
        if (on) switched = item.buildUpon().setUri(Uri.fromFile(negative)).build()
        c.replaceMediaItem(i, item.buildUpon().setUri(Uri.fromFile(file)).build())
        c.seekTo(i, pos)
        if (!on) switched = null
        _original.value = on
    }

    /** Another song started: the one left on its original goes back to its negative in the queue. */
    private fun backToNegative(c: MediaController) {
        val back = switched ?: return
        switched = null
        _original.value = false
        for (i in 0 until c.mediaItemCount) {
            if (i != c.currentMediaItemIndex && c.getMediaItemAt(i).mediaId == back.mediaId) { c.replaceMediaItem(i, back); break }
        }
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
    private val transport = Transport { autoPlay }

    private fun queueOf(c: MediaController) = object : Transport.Queue {
        override val count get() = c.mediaItemCount
        override val nextIndex get() = c.nextMediaItemIndex.takeIf { it != androidx.media3.common.C.INDEX_UNSET }
        override val previousIndex get() = c.previousMediaItemIndex.takeIf { it != androidx.media3.common.C.INDEX_UNSET }
        override fun goTo(index: Int) = c.seekToDefaultPosition(index)
        override fun toStart() = c.seekTo(0)
        override fun play() = c.play()
        override fun pause() = c.pause()
    }

    /** Owner, 2026-12-09: always active, round at the ends of the folder, and "Redare automată" decides whether it plays. */
    fun previous() { controller?.let { transport.previous(queueOf(it)) } }
    fun next() { controller?.let { transport.next(queueOf(it)) } }
    fun restart() { controller?.let { transport.restart(queueOf(it)) } }

    fun release() { future?.let { MediaController.releaseFuture(it) } }
}
