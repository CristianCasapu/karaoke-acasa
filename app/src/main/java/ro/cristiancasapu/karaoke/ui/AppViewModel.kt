package ro.cristiancasapu.karaoke.ui

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Build
import ro.cristiancasapu.karaoke.library.Trash
import android.os.Environment
import android.os.storage.StorageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import ro.cristiancasapu.karaoke.library.cleanup.CleanupWorker
import ro.cristiancasapu.karaoke.library.cleanup.CleanupJournal
import ro.cristiancasapu.karaoke.library.cleanup.JournalSummary
import ro.cristiancasapu.karaoke.library.cleanup.Report
import ro.cristiancasapu.karaoke.library.cleanup.TargetName
import ro.cristiancasapu.karaoke.library.cleanup.OwnerChoice
import ro.cristiancasapu.karaoke.library.Kinds
import ro.cristiancasapu.karaoke.ui.activity.TaskKind
import ro.cristiancasapu.karaoke.ui.activity.Task
import ro.cristiancasapu.karaoke.ui.activity.Outcome
import ro.cristiancasapu.karaoke.ui.activity.DoneAction
import ro.cristiancasapu.karaoke.ui.activity.Done
import ro.cristiancasapu.karaoke.ui.activity.BackgroundNotifier
import ro.cristiancasapu.karaoke.ui.activity.ActivityCenter
import ro.cristiancasapu.karaoke.library.cleanup.CleanupState
import ro.cristiancasapu.karaoke.library.cleanup.Cleanup
import kotlinx.coroutines.delay
import java.util.UUID
import ro.cristiancasapu.karaoke.log.TelemetryApi
import ro.cristiancasapu.karaoke.log.Device
import ro.cristiancasapu.karaoke.log.AppLog
import kotlinx.coroutines.sync.withLock
import ro.cristiancasapu.karaoke.log.LogSetup
import ro.cristiancasapu.karaoke.meta.ownedBy
import ro.cristiancasapu.karaoke.meta.with
import ro.cristiancasapu.karaoke.meta.Covers
import ro.cristiancasapu.karaoke.meta.SongInfo
import ro.cristiancasapu.karaoke.meta.MetaRepository
import ro.cristiancasapu.karaoke.meta.MetaApi
import ro.cristiancasapu.karaoke.meta.MetaStore
import kotlinx.coroutines.async
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ro.cristiancasapu.karaoke.settings.Transpose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.FolderTree
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.KindFilter
import ro.cristiancasapu.karaoke.library.MoveResult
import ro.cristiancasapu.karaoke.library.MusicRoot
import ro.cristiancasapu.karaoke.library.MusicScanner
import ro.cristiancasapu.karaoke.library.FileName
import ro.cristiancasapu.karaoke.player.ExternalAudio
import ro.cristiancasapu.karaoke.library.AudioFiles
import ro.cristiancasapu.karaoke.library.MusicIndex
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.ApiResult
import ro.cristiancasapu.karaoke.lyrics.ConnCheck
import ro.cristiancasapu.karaoke.lyrics.Edits
import ro.cristiancasapu.karaoke.lyrics.LyricsApi
import ro.cristiancasapu.karaoke.lyrics.ApiVersion
import ro.cristiancasapu.karaoke.lyrics.LyricsSearch
import ro.cristiancasapu.karaoke.lyrics.SearchBudget
import ro.cristiancasapu.karaoke.lyrics.SearchResult
import ro.cristiancasapu.karaoke.meta.CreditRules
import ro.cristiancasapu.karaoke.lyrics.LyricsRepository
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.settings.Settings
import ro.cristiancasapu.karaoke.BuildConfig
import ro.cristiancasapu.karaoke.update.Downloader
import ro.cristiancasapu.karaoke.update.Release
import ro.cristiancasapu.karaoke.update.UpdateChecker
import ro.cristiancasapu.karaoke.update.UpdatePolicy
import ro.cristiancasapu.karaoke.update.Version
import ro.cristiancasapu.karaoke.negative.NegStage
import ro.cristiancasapu.karaoke.negative.NegativeClient
import java.io.File

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data class UpToDate(val version: String) : UpdateUi
    data class Available(val release: Release) : UpdateUi
    data class Downloading(val release: Release, val percent: Int) : UpdateUi
    data class Ready(val release: Release, val apk: File) : UpdateUi
    data class Failed(val message: String) : UpdateUi
}

sealed interface Library {
    data object Scanning : Library
    data class Ready(val tracks: List<Track>, val suggestedRoot: File?) : Library
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val prefs: StateFlow<Prefs?> = settings.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val player = PlayerConnection(app).also { p ->
        viewModelScope.launch { settings.prefs.map { it.playMode }.distinctUntilChanged().collect { p.setMode(it) } }
        viewModelScope.launch { settings.prefs.map { it.autoPlay }.distinctUntilChanged().collect { p.setAutoPlay(it) } }
    }

    /** Where "Înapoi" from Setări goes: the screen the gear was tapped on. */
    var settingsReturn: Screen = Screen.Library

    fun openSettings(from: Screen) {
        settingsReturn = from
        screen.value = Screen.Settings
    }
    private val http = ro.cristiancasapu.karaoke.lyrics.LyricsHttp.client()

    private val _library = MutableStateFlow<Library>(Library.Scanning)
    val library: StateFlow<Library> = _library
    private val _lyrics = MutableStateFlow<LyricsUi>(LyricsUi.Loading)
    val lyrics: StateFlow<LyricsUi> = _lyrics
    val screen = MutableStateFlow<Screen>(Screen.Library)
    private var lyricsFor: String? = null

    // #57: where the saved lyrics came from, and what waits to go to the server.
    private val origins by lazy { ro.cristiancasapu.karaoke.lyrics.LyricsOrigins.of(getApplication<android.app.Application>().filesDir) }
    private val outbox by lazy { ro.cristiancasapu.karaoke.contrib.Outbox.of(getApplication<android.app.Application>().filesDir) }
    private val _origin = MutableStateFlow<ro.cristiancasapu.karaoke.lyrics.Origin?>(null)
    /** The origin of the lyrics of the song in the player. */
    val lyricsOrigin: StateFlow<ro.cristiancasapu.karaoke.lyrics.Origin?> = _origin
    private suspend fun refreshOrigin() {
        val p = lyricsFor
        val o = if (p == null) null else withContext(Dispatchers.IO) {
            // His own only while the file holds what he wrote (see [Origin.owns]).
            origins.get(p)?.let { o -> if (o.written && ro.cristiancasapu.karaoke.contrib.Contrib.writtenText(p)?.let(o::owns) != true) o.copy(written = false) else o }
        }
        // The song may have changed while the disk was read: an answer for the earlier one is not shown on this one.
        if (p == lyricsFor) _origin.value = o
    }
    private suspend fun savedRef(path: String): String? = withContext(Dispatchers.IO) { origins.get(path)?.ref }

    /** Hand-written lyrics go to the server by themselves, with nothing shown (owner, 2026-12-09). */
    private suspend fun queueContribution(path: String) {
        val audio = File(path)
        if (ro.cristiancasapu.karaoke.player.ExternalAudio.isLink(path)) return
        val g = guess(audio)
        val duration = trackFor(path)?.durationMs?.takeIf { it > 0 }?.div(1000.0)
        withContext(Dispatchers.IO) {
            if (!audio.isFile) return@withContext
            outbox.add(ro.cristiancasapu.karaoke.contrib.Entry.contribution(path, g.artist, g.title, duration, g.raw ?: audio.nameWithoutExtension, System.currentTimeMillis()))
            ro.cristiancasapu.karaoke.contrib.Contrib.kick(getApplication())
        }
    }

    /** "Raportează versurile": the report waits in the queue with what is on screen now; the lyrics stay as they are. */
    fun reportLyrics(path: String, reason: String) = viewModelScope.launch {
        val g = guess(File(path))
        withContext(Dispatchers.IO) {
            val o = origins.get(path)
            outbox.add(ro.cristiancasapu.karaoke.contrib.Entry.report(path, g.artist, g.title, o?.source, o?.ref, reason, System.currentTimeMillis()))
            origins.reported(path)
            ro.cristiancasapu.karaoke.contrib.Contrib.kick(getApplication())
        }
        refreshOrigin()
        // A toast, not a window to close: one tap sent the report, nothing more is asked of the user.
        ActivityCenter.finish(Done(TaskKind.LYRICS, str(R.string.lyrics_report_thanks), true, null))
    }
    private val _notice = MutableStateFlow<String?>(null)
    /** A one-time message (e.g. "Caută din nou" failed but the local lyrics stay). */
    val notice: StateFlow<String?> = _notice
    private val _lyricsSaved = MutableStateFlow(0)
    /** Grows each time a version is saved for a song: the library's rows look for their lyrics again. */
    val lyricsSaved: StateFlow<Int> = _lyricsSaved
    fun clearNotice() { _notice.value = null }

    // ---- metadate (album, an, copertă; artist și titlu pentru piesele fără tag-uri) ----

    private val metaStore by lazy { MetaStore.shared(File(getApplication<Application>().filesDir, "meta.json")) }
    private val _meta = MutableStateFlow<Map<String, SongInfo>>(emptyMap())
    /** What was found per song path; the cover is [Covers.of] the song when the file exists. */
    val meta: StateFlow<Map<String, SongInfo>> = _meta
    private val metaJobs = HashMap<String, Deferred<SongInfo?>>()

    private val vol = ro.cristiancasapu.karaoke.player.Volume(app)
    private val _volume = MutableStateFlow(vol.read())
    /** The phone's music volume, for the player's bar; follows the side buttons too. */
    val volume: StateFlow<ro.cristiancasapu.karaoke.player.VolumeLevel> = _volume

    fun setVolume(level: Int) {
        vol.set(level)
        _volume.value = vol.read()
    }

    // ---- ton (#41): the current song's step, its own or the general one ----

    private val transposeNow0 = kotlinx.coroutines.flow.combine(
        player.state.map { it.path }.distinctUntilChanged(),
        settings.prefs.map { it.transpose to it.transposeGeneral }.distinctUntilChanged(),
    ) { path, (own, general) -> Triple(Transpose.effective(path, own, general), path != null && path in own, general) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Triple(0, false, 0))
    /** The step the song plays at now (for the player's menu). */
    val transposeNow: StateFlow<Int> = transposeNow0.map { it.first }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    /** Whether the song has its own step (else it follows the general one). */
    val transposeOwn: StateFlow<Boolean> = transposeNow0.map { it.second }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** One step up or down for the song now playing (the menu stays open). */
    fun transposeBy(delta: Int) {
        val path = player.state.value.path ?: return
        viewModelScope.launch { settings.shiftTranspose(path, delta) }
    }

    /** The song follows the general step again. */
    fun transposeReset() {
        val path = player.state.value.path ?: return
        viewModelScope.launch { settings.setTranspose(path, null) }
    }

    fun setTransposeGeneral(n: Int) = viewModelScope.launch { settings.setTransposeGeneral(n) }

    init {
        viewModelScope.launch { _lyrics.collect { refreshOrigin() } }
        // What a closed app left unsent goes on from here.
        viewModelScope.launch(Dispatchers.IO) { if (outbox.all().isNotEmpty()) ro.cristiancasapu.karaoke.contrib.Contrib.kick(getApplication()) }
        ActivityCenter.failText = str(R.string.activity_failed)
        viewModelScope.launch { vol.changes().collect { _volume.value = it } }
        startLog()
        watchCleanup()
        notifyInBackground()
        viewModelScope.launch {
            _meta.value = withContext(Dispatchers.IO) { metaStore.all() }
            // Looked up when a song starts: by the time the owner opens the player the cover is usually there.
            player.state.map { it.path }.distinctUntilChanged().collect { p -> if (p != null) launch { metaFor(p) } }
        }
        // A rating reaches the file once its song is no longer the one loaded (spec „Favorite și stele”).
        viewModelScope.launch {
            ro.cristiancasapu.karaoke.library.tags.RatingTriggers.loadedPaths(player.connected, player.state.map { it.path })
                .collect { flushRatings(it) }
        }
    }

    // ---- favorite și stele (spec 2026-12-07) ----

    private val ratingFlush = kotlinx.coroutines.sync.Mutex()
    private val ratingWriter = ro.cristiancasapu.karaoke.library.tags.RatingWriter(
        pending = { settings.current().ratingPending },
        ratings = { settings.current().ratings },
        done = { settings.pendingDone(it) },
        retry = { p, stamp -> settings.pendingRetry(p, stamp) },
        // The copy renamed over a song takes it out of Android's index: ask for it again, or it leaves the library.
        index = { files -> withTimeoutOrNull(15_000) { MusicIndex.index(getApplication(), files) } },
        allowed = { p -> Roots.allows(Roots.normalize(settings.current().musicRoots), p) },
        written = { p, stars, stamp ->
            // Android dates the rewritten song "now": keep the date it had, for "Cele mai noi".
            (_library.value as? Library.Ready)?.tracks?.firstOrNull { it.file.path == p }?.let { t ->
                withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.library.AddedDates.of(getApplication<Application>().filesDir).keep(p, t.dateAddedSec) }
            }
            settings.pendingWritten(p, stars, stamp)
        },
    )

    /** #54, D-0008: the credits go into the files the way the stars do, after them, in the same pass. */
    private val creditsWriter = ro.cristiancasapu.karaoke.library.tags.CreditsWriter(
        pending = { settings.current().creditsPending },
        // From the store, not from the list on screen: the store follows a moved file at once and is there before
        // the list is filled at start (review, finding 2).
        credits = { p -> withContext(Dispatchers.IO) { metaStore.get(p) }?.let { CreditRules.wantedTags(it) } },
        known = { p -> withContext(Dispatchers.IO) { metaStore.get(p) } != null },
        done = { settings.creditsDone(it) },
        retry = { p, stamp -> settings.creditsRetry(p, stamp) },
        index = { files -> withTimeoutOrNull(15_000) { MusicIndex.index(getApplication(), files) } },
        allowed = { p -> Roots.allows(Roots.normalize(settings.current().musicRoots), p) },
        written = { p ->
            // Android dates the rewritten song "now": keep the date it had, for "Cele mai noi".
            (_library.value as? Library.Ready)?.tracks?.firstOrNull { it.file.path == p }?.let { t ->
                withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.library.AddedDates.of(getApplication<Application>().filesDir).keep(p, t.dateAddedSec) }
            }
        },
    )

    /** Writes the queued ratings, then the queued credits, except the [loaded] song's; one pass at a time, and never a crash. */
    private fun flushRatings(loaded: String?) = viewModelScope.launch {
        // The loaded song is asked again for each file: one started during the pass is left alone.
        val loadedNow = { if (player.connected.value) player.state.value.path else loaded }
        ratingFlush.withLock {
            try {
                ratingWriter.flush(loadedNow)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w("rating", "scriere eșuată", mapOf("type" to e.javaClass.simpleName))
            }
            try {
                creditsWriter.flush(loadedNow)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w("credits", "scriere eșuată", mapOf("type" to e.javaClass.simpleName))
            }
        }
    }

    /**
     * A song's stored credits changed ([before] to [after]): when what would go into its file changed too, the file
     * is queued. Nothing is written here, and never under the player (see [creditsWriter]).
     */
    private suspend fun queueCredits(path: String, before: SongInfo?, after: SongInfo) {
        try {
            val want = CreditRules.wantedTags(after) ?: return
            fun key(t: ro.cristiancasapu.karaoke.library.tags.Tags?) = t?.let { listOf(it.lyricist, it.composer, it.album, it.year) }
            if (key(before?.let { CreditRules.wantedTags(it) }) == key(want)) return
            val f = File(path)
            if (!ro.cristiancasapu.karaoke.library.tags.TagFile.supports(f)) return
            val stamp = withContext(Dispatchers.IO) { if (f.isFile) f.length() to f.lastModified() else null } ?: return
            settings.creditsQueue(path, stamp)
            if (player.connected.value) flushRatings(player.state.value.path)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w("credits", "necoadă", mapOf("type" to e.javaClass.simpleName))
        }
    }

    /** #54 "Detalii": who wrote the song: the file's own tag first, else what the app knows (a guess is marked). */
    suspend fun shownCredits(path: String): ro.cristiancasapu.karaoke.meta.ShownCredits {
        val tags = withContext(Dispatchers.IO) {
            runCatching { File(path).takeIf { it.isFile && ro.cristiancasapu.karaoke.library.tags.TagFile.supports(it) }?.let { ro.cristiancasapu.karaoke.library.tags.TagFile.read(it) } }.getOrNull()
        }
        return CreditRules.shown(tags, _meta.value[path])
    }

    /** [stars] 1–5, or null to remove the rating; saved at once, written to the files later. */
    fun rate(paths: List<String>, stars: Int?) = viewModelScope.launch {
        ro.cristiancasapu.karaoke.settings.SafeSave.run({ e ->
            AppLog.w("rating", "nesalvat", mapOf("type" to e.javaClass.simpleName, "count" to paths.size))
            _notice.value = str(R.string.rating_not_saved)
        }) {
            withContext(Dispatchers.IO) { settings.setRating(paths, stars) { p -> File(p).let { it.length() to it.lastModified() } } }
        } ?: return@launch
        if (player.connected.value) flushRatings(player.state.value.path)
    }

    /** The song's metadata, asked of the server once (concurrent callers share the same request). */
    suspend fun metaFor(path: String): SongInfo? {
        if (ExternalAudio.isLink(path)) return null
        // #54: a song the app knew before credits existed goes to the server once more, for them.
        _meta.value[path]?.takeUnless { CreditRules.needsAsking(it) }?.let { return it }
        val job = metaJobs.getOrPut(path) { viewModelScope.async { fetchMeta(path) } }
        return try { job.await() } finally { metaJobs.remove(path) }
    }

    private suspend fun fetchMeta(path: String): SongInfo? {
        if (settings.current().apiUrl.isBlank() || trackFor(path) == null) return null
        return ActivityCenter.track(TaskKind.META, str(R.string.activity_meta, File(path).nameWithoutExtension)) { _ ->
            val had = _meta.value[path]?.album
            val info = fetchMetaNow(path)
            // The album is announced when it is new, not at every later question for the credits.
            Outcome(info, info?.takeUnless { it.otherTitle }?.album?.takeIf { had == null }?.let { str(R.string.toast_meta_found, it) })
        }
    }

    private suspend fun fetchMetaNow(path: String): SongInfo? {
        val p = settings.current()
        val token = settings.token()
        if (p.apiUrl.isBlank() || token.isNullOrBlank()) return null
        val track = trackFor(path) ?: return null
        val file = File(path)
        val lyricsApi = LyricsApi(p.apiUrl, token, http)
        val api = MetaApi(p.apiUrl, token, http)
        val had = _meta.value[path]
        val info = MetaRepository(metaStore, api, api).ensure(
            track, TitleGuess.from(track.artist, track.title, file.name),
            // The names the file itself has: the ones on screen may come from an older answer about another song.
            own = { withContext(Dispatchers.IO) { ownNames(file) } },
        ) {
            if (track.tagged) null else lyricsApi.parse(file.nameWithoutExtension)?.let { TitleGuess(it.artist, it.title) }
        } ?: return null
        _meta.update { it + (path to info) }
        queueCredits(path, had, info)
        CoverCache.changed()
        replaceTracks { all -> all.map { if (it.file.path == path) it.with(info) else it } }
        return info
    }

    private fun ownNames(file: File): TitleGuess {
        val tags = runCatching {
            file.takeIf { it.isFile && ro.cristiancasapu.karaoke.library.tags.TagFile.supports(it) }?.let { ro.cristiancasapu.karaoke.library.tags.TagFile.read(it) }
        }.getOrNull()
        return TitleGuess.from(tags?.artist, tags?.title, file.name)
    }

    /** #49, "Caută informațiile" from Detalii: the names typed become the song's, then album, year and cover. */
    fun searchInfo(path: String, g: TitleGuess) = viewModelScope.launch {
        val more = rememberOwnerIdentity(path, g).join().let { _meta.value[path] }
        // An answer about another title is not "found": it only shows in "Detalii", and other names are worth a try.
        _notice.value = more?.takeUnless { it.otherTitle }?.album?.let { str(R.string.info_found, listOfNotNull(it, more.year?.toString()).joinToString(", ")) }
            ?: str(R.string.info_try_other)
    }

    /** "Caută manual": what the owner typed is the song's identity from now on (first in the order of sources). */
    private fun rememberOwnerIdentity(path: String, g: TitleGuess) = viewModelScope.launch {
        val info = withContext(Dispatchers.IO) { metaStore.get(path).ownedBy(g.artist, g.title).also { metaStore.put(path, it) } }
        _meta.value = _meta.value + (path to info)
        replaceTracks { all -> all.map { if (it.file.path == path) it.with(info) else it } }
        // #49: the album, year and cover for the names typed (the owner's names stay).
        val p = settings.current(); val token = settings.token()
        val track = trackFor(path)
        if (p.apiUrl.isBlank() || token.isNullOrBlank() || track == null) return@launch
        val api = MetaApi(p.apiUrl, token, http)
        val more = withTimeoutOrNull(ro.cristiancasapu.karaoke.lyrics.SearchBudget.META_MS) {
            MetaRepository(metaStore, api, api).details(track, g)
        } ?: return@launch
        _meta.update { it + (path to more) }
        queueCredits(path, info, more)
        CoverCache.changed()
        replaceTracks { all -> all.map { if (it.file.path == path) it.with(more) else it } }
    }

    private fun str(id: Int, vararg args: Any) = getApplication<Application>().getString(id, *args)
    private fun plural(id: Int, n: Int) = getApplication<Application>().resources.getQuantityString(id, n, n)

    fun volumeRoots(): Set<File> {
        val sm = getApplication<Application>().getSystemService(StorageManager::class.java)
        val dirs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) sm.storageVolumes.mapNotNull { it.directory } else emptyList()
        @Suppress("DEPRECATION")
        return (dirs + Environment.getExternalStorageDirectory()).toSet()
    }

    fun scanOnce() { if (_library.value !is Library.Ready) scan() }

    /** The device's own storage, where `Music` is made if missing (owner, 2026-12-09). */
    @Suppress("DEPRECATION")
    private fun internalStorage(): File = Environment.getExternalStorageDirectory()

    /** The folders the scan proposes (see [ro.cristiancasapu.karaoke.library.LibraryFolders]). */
    fun foundFolders(): List<ro.cristiancasapu.karaoke.library.FoundFolder> {
        val lib = _library.value as? Library.Ready ?: return emptyList()
        return ro.cristiancasapu.karaoke.library.LibraryFolders.found(lib.tracks, volumeRoots().toList(), internalStorage())
    }

    /** Makes `Music` on the device's storage when it is missing; never fails the scan (no access, read-only…). */
    private fun ensureMusicDir() {
        if (!hasStorageAccess(getApplication())) return
        runCatching { File(internalStorage(), ro.cristiancasapu.karaoke.library.LibraryFolders.MUSIC).let { if (!it.exists()) it.mkdirs() } }
            .onFailure { AppLog.w("library", "Music necreat", mapOf("error" to (it.message ?: ""))) }
    }

    /** The folders ticked on the first start, as a whole. */
    fun setRoots(dirs: List<File>) = viewModelScope.launch {
        settings.addMusicRoots(dirs.map { it.path })
        indexThenScan(dirs)
    }

    fun scan() {
        _library.value = Library.Scanning
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                ensureMusicDir()
                val scanner = MusicScanner(getApplication())
                val migrated = migrateLegacyNegatives(scanner)
                val first = (scanner.scan() + migrated).distinctBy { it.file.path }.filter { it.file.isFile }
                // Emulator test 2026-12-07: rated songs whose index entry was lost come back before they are shown.
                // Ratings of songs deleted meanwhile go; a file Android never lists is asked for once only.
                // Not while files are being moved or renamed (a song between two names looks deleted), nor without
                // access to the files (they all look missing) (final review #13).
                if (fileOps.get() == 0 && ActivityCenter.running.value.isEmpty() && hasStorageAccess(getApplication())) settings.pruneRatings()
                val tried = ro.cristiancasapu.karaoke.library.tags.RatingSeen(File(getApplication<Application>().filesDir, "reindex-tried.txt"))
                val lost = ro.cristiancasapu.karaoke.library.tags.RatingIndex
                    .lost(settings.current().ratings.keys, first.mapTo(HashSet()) { it.file.path })
                    .filter { AudioFiles.allowed(it) }
                    .let { l -> tried.fresh(l.map { it.path }).toSet().let { f -> l.filter { it.path in f } } }
                if (lost.isEmpty()) first else {
                    // Counted as tried only once Android answered: a timed-out request is asked again (final review #18).
                    if (withTimeoutOrNull(15_000) { MusicIndex.index(getApplication(), lost) } != null) tried.add(lost.map { it.path })
                    AppLog.i("library", "note reindexate", mapOf("files" to lost.size))
                    (scanner.scan() + migrated).distinctBy { it.file.path }.filter { it.file.isFile }
                }
            }
            val known = _meta.value
            val dated = withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.library.AddedDates.of(getApplication<Application>().filesDir).apply(tracks) }
            val withMeta = dated.map { t -> t.with(known[t.file.path]) }
            _library.value = Library.Ready(withMeta, MusicRoot.guess(withMeta, volumeRoots()))
            cleanNewFiles(withMeta)
            countToClean(withMeta)
            importRatings(withMeta)
        }
    }

    private var ratingImport: kotlinx.coroutines.Job? = null

    /**
     * Ratings already in the tags of files the app has not seen (new songs, a reinstall), in the background and in
     * small batches; a song rated or un-rated in the app, or still queued, keeps the app's choice.
     */
    private fun importRatings(tracks: List<Track>) {
        if (ratingImport?.isActive == true) return
        ratingImport = viewModelScope.launch(Dispatchers.IO) {
            try {
                val seen = ro.cristiancasapu.karaoke.library.tags.RatingSeen.of(getApplication<Application>().filesDir)
                val roots = Roots.normalize(settings.current().musicRoots)
                val fresh = seen.fresh(Roots.within(roots, tracks).map { it.file.path })
                for (chunk in fresh.chunked(50)) {
                    val p = settings.current()
                    val known = p.ratings + p.ratingPending.associate { it.path to 0 }
                    val pass = ro.cristiancasapu.karaoke.library.tags.RatingImport.pass(chunk, known)
                    if (pass.found.isNotEmpty()) settings.adoptRatings(pass.found)
                    // Only what was read counts as seen; stuck reads stop the import until the next scan.
                    seen.add(pass.tried)
                    if (pass.stopped) break
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w("rating", "import eșuat", mapOf("type" to e.javaClass.simpleName))
            }
        }
    }

    // ---- curățenia bibliotecii (spec 2026-12-06, 5.7–5.9) ----

    private val _cleanup = MutableStateFlow(CleanupState(false))
    /** The running cleanup batch, if any (progress for the spinner and the activity panel). */
    val cleanup: StateFlow<CleanupState> = _cleanup

    private fun watchCleanup() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { Cleanup.resume(app, Roots.normalize(settings.current().musicRoots)) } }
            val states = runCatching { Cleanup.state(app) }.getOrNull() ?: return@launch
            states.collect { s ->
                val was = _cleanup.value.running
                _cleanup.value = s
                ActivityCenter.external(CLEANUP_TASK, if (s.running) {
                    Task(0, TaskKind.CLEANUP, str(R.string.cleanup_title) + (if (s.phase.isNotBlank()) " · ${s.phase}" else ""),
                        s.done.takeIf { s.total > 0 }, s.total.takeIf { it > 0 }, s.what.ifBlank { null })
                } else null)
                if (was && !s.running) {
                    val id = s.lastId
                    val r = id?.let { withContext(Dispatchers.IO) { Cleanup.report(app, it) } }
                    if (r != null) ActivityCenter.finish(Done(TaskKind.CLEANUP, CleanupWorker.summary(app, r), true, DoneAction.Report(id)))
                }
                // A batch ended: names and metadata changed on disk.
                if (was && !s.running) {
                    _meta.value = withContext(Dispatchers.IO) { metaStore.all() }
                    CoverCache.changed()
                    forgetListings()
                    scan()
                }
            }
        }
    }

    /** After a scan: new files go in a small automatic batch, once the owner ran the first cleanup (spec 5.7). */
    private fun cleanNewFiles(tracks: List<Track>) = viewModelScope.launch(Dispatchers.IO) {
        val app = getApplication<Application>()
        runCatching {
            val batch = Cleanup.autoNew(app, Roots.normalize(settings.current().musicRoots), tracks, settings.current().autoCleanup, Cleanup.firstDone(app))
            if (batch.isNotEmpty() && Cleanup.start(app, manual = false, batch)) {
                AppLog.i("cleanup", "lot automat", mapOf("files" to batch.size))
            }
        }.onFailure { AppLog.w("cleanup", "lot automat nepornit", mapOf("error" to it.toString())) }
    }

    /** "Curăță biblioteca acum" / the banner's "Pornește": every file not already in the owner's format. */
    fun startCleanup(): Boolean {
        val lib = _library.value as? Library.Ready ?: return false
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val mine = chosen(lib.tracks)
            val started = mine.isNotEmpty() && runCatching { Cleanup.start(app, manual = true, mine) }.getOrDefault(false)
            AppLog.i("cleanup", if (started) "pornită manual" else "nepornită", mapOf("files" to mine.size))
        }
        return true
    }

    fun stopCleanup() { runCatching { Cleanup.cancel(getApplication()) } }

    /** The batch whose report is open, from the toast's "Raport". */
    val reportOpen = MutableStateFlow<Pair<String, Report>?>(null)

    fun onDoneAction(a: DoneAction) {
        when (a) {
            is DoneAction.Report -> viewModelScope.launch {
                val r = withContext(Dispatchers.IO) { Cleanup.report(getApplication(), a.batchId) } ?: return@launch
                reportOpen.value = a.batchId to r
            }
        }
    }

    /** "Ascultă și alege": the report line being decided (its index), or null. */
    val choosing = MutableStateFlow<Int?>(null)

    private fun choicePath(): String? {
        val (_, r) = reportOpen.value ?: return null
        return choosing.value?.let { r.lines.getOrNull(it)?.path }
    }

    /** Plays the unsure file (or pauses it), without leaving the screen. */
    fun previewChoice() {
        val path = choicePath() ?: return
        if (player.state.value.path == path) player.toggle()
        else player.play(listOf(Track(File(path), null, null, 0, 0)), 0, asked = true)
    }

    fun closeChoice() {
        if (player.state.value.path == choicePath()) player.stop()
        choosing.value = null
    }

    /** The owner's artist and title: the file is renamed, its tags written, and the app keeps them as the owner's. */
    fun saveChoice(artist: String, title: String) = viewModelScope.launch {
        val (id, r) = reportOpen.value ?: return@launch
        val i = choosing.value ?: return@launch
        val path = r.lines.getOrNull(i)?.path ?: return@launch
        if (player.state.value.path == path) player.stop() // the file is renamed now
        val app = getApplication<Application>()
        val kind = Kinds.of(Track(File(path), null, null, 0, 0), settings.current().kindMarks)
        val done = withContext(Dispatchers.IO) {
            OwnerChoice.apply(r, i, artist, title, kind, metaStore) { m -> remapMarks(m) }?.also { (_, after) -> Cleanup.saveReport(app, id, after) }
        }
        if (done == null) { _notice.value = str(R.string.choose_failed); return@launch }
        val (file, after) = done
        AppLog.i("cleanup", "ales de proprietar", mapOf("from" to File(path).name, "to" to file.name))
        reportOpen.value = id to after
        choosing.value = null
        _meta.value = withContext(Dispatchers.IO) { metaStore.all() }
        rescan(File(path), file)
        ActivityCenter.finish(Done(TaskKind.RENAME, str(R.string.toast_chosen, file.name), true, null))
    }

    /** Organizing renames and tags files: only inside the folders chosen in Settings, never the rest of the phone. */
    private suspend fun chosen(tracks: List<Track>): List<Track> =
        Roots.within(Roots.normalize(settings.current().musicRoots), tracks)

    private fun recount() { (_library.value as? Library.Ready)?.let { countToClean(it.tracks) } }

    private val _toClean = MutableStateFlow(0)
    val toClean: StateFlow<Int> = _toClean

    private fun countToClean(tracks: List<Track>) = viewModelScope.launch(Dispatchers.IO) {
        _toClean.value = Cleanup.toOrganize(getApplication(), chosen(tracks), settings.current().kindMarks)
    }

    private val _batches = MutableStateFlow<List<JournalSummary>>(emptyList())
    /** The cleanups that can be undone (Settings). */
    val batches: StateFlow<List<JournalSummary>> = _batches

    fun loadBatches() = viewModelScope.launch(Dispatchers.IO) {
        _batches.value = CleanupJournal(Cleanup.dir(getApplication())).list().filter { it.finished }
    }

    fun setAutoCleanup(v: Boolean) = viewModelScope.launch { settings.setAutoCleanup(v) }

    /** "Anulează": old tags and names back, last file first; the app's marks and metadata follow. */
    fun undoCleanup(id: String) = viewModelScope.launch {
        if (_cleanup.value.running) { _notice.value = str(R.string.busy_cleanup); return@launch }
        val u = ActivityCenter.track(TaskKind.CLEANUP, str(R.string.undo_running)) { _ ->
            val r = CleanupJournal(Cleanup.dir(getApplication())).undo(id, metaStore) { m -> remapMarks(m) }
            Outcome(r, if (r.failed == 0) str(R.string.toast_undone, plural(R.plurals.files_n, r.restored)) else str(R.string.toast_undone_partial, plural(R.plurals.files_n, r.restored), plural(R.plurals.undone_failed, r.failed)), r.failed == 0)
        }
        AppLog.i("cleanup", "anulată", mapOf("id" to id, "files" to u.restored, "failed" to u.failed))
        // The undone files were renamed or rewritten: without this they can leave Android's index and the library.
        if (u.touched.isNotEmpty()) withContext(Dispatchers.IO) { withTimeoutOrNull(30_000) { MusicIndex.index(getApplication(), u.touched) } }
        reportOpen.value = null
        _meta.value = withContext(Dispatchers.IO) { metaStore.all() }
        CoverCache.changed()
        forgetListings()
        loadBatches()
        scan()
    }

    private fun notifyInBackground() = viewModelScope.launch {
        ActivityCenter.finished.collect { d ->
            // The cleanup's own worker posts its result; the rest is posted here when the app is not on screen.
            if (!Cleanup.visible && d.kind != TaskKind.CLEANUP) BackgroundNotifier.post(getApplication(), d)
        }
    }

    private companion object {
        const val CLEANUP_TASK = -1L
    }

    // The tree asks for every visible folder: the filtered tracks and each listing are computed once,
    // until the library, the filter, the marks or the folders on disk change.
    private var listedTracks: List<Track>? = null
    private var listedFilter: KindFilter? = null
    private var listedMarks: Map<String, Kind>? = null
    private var filtered: List<Track> = emptyList()
    private val listings = HashMap<List<Any>, List<Entry>>()

    /** Folders were created on disk: listings must be read again. */
    private fun forgetListings() { listedTracks = null }

    fun entries(
        dir: File, sort: Sort, query: String, roots: List<File>,
        filter: KindFilter = KindFilter.ALL, marks: Map<String, Kind> = emptyMap(),
        ratings: Map<String, Int> = emptyMap(),
    ): List<Entry> {
        val lib = _library.value as? Library.Ready ?: return emptyList()
        if (lib.tracks !== listedTracks || filter != listedFilter || marks != listedMarks || ratings != listedRatings) {
            listedTracks = lib.tracks
            listedFilter = filter
            listedMarks = marks
            listedRatings = ratings
            filtered = filter.apply(lib.tracks, marks)
            listings.clear()
        }
        return listings.getOrPut(listOf(dir, sort, query, roots)) { listEntries(dir, sort, query, roots, filter, filtered, ratings) }
    }

    private var listedRatings: Map<String, Int> = emptyMap()

    private fun listEntries(dir: File, sort: Sort, query: String, roots: List<File>, filter: KindFilter, tracks: List<Track>, ratings: Map<String, Int>): List<Entry> {
        // „Muzică favorită” (spec 2026-12-07): the favourites inside the music folders, under the same filter.
        val favorites = if (ratings.isEmpty()) emptyList() else ro.cristiancasapu.karaoke.library.Favorites.of(Roots.within(roots, tracks), ratings)
        if (dir == Roots.FAVORITES) return favorites.map { Entry.Song(it) }
        if (dir == Roots.HOME) {
            return if (query.isBlank()) Roots.home(roots, tracks, favorites.size) else Roots.search(roots, tracks, sort, query)
        }
        val listed = FolderTree(tracks).list(dir, sort, query)
        if (query.isNotBlank()) return listed
        // With a filter, folders without such songs are hidden, so empty ones are not added either.
        if (filter != KindFilter.ALL) return Roots.withFavorites(dir, roots, listed, favorites.size)
        val known = listed.filterIsInstance<Entry.Folder>().map { it.dir }.toSet()
        val empty = dir.listFiles { f -> f.isDirectory && !f.isHidden && f !in known }.orEmpty()
            .map { Entry.Folder(it, 0, 0, 0) }.sortedBy { it.label.lowercase() }
        return Roots.withFavorites(dir, roots, listed.filterIsInstance<Entry.Folder>() + empty + listed.filterIsInstance<Entry.Song>(), favorites.size)
    }

    /** Once per old negative: "(negativ).m4a" → ".mp4" (MediaStore learns of it later, so the tracks are returned). */
    private suspend fun migrateLegacyNegatives(scanner: MusicScanner): List<Track> {
        val moved = mutableMapOf<File, File>()
        val tracks = scanner.legacyNegatives().mapNotNull { t ->
            if (!t.file.isFile) return@mapNotNull null
            (FileOps.toMp4(t.file) as? FileOpResult.Ok)?.let { r -> moved[t.file] = r.file; t.copy(file = r.file) }
        }
        if (moved.isNotEmpty()) {
            val paths = moved.entries.associate { it.key.path to it.value.path }
            settings.remapEdited(paths)
            settings.remapChoose(paths)
            settings.remapKinds(paths)
            settings.remapTranspose(paths)
            settings.remapRatings(paths)
            settings.remapCredits(paths)
            rescan(*(moved.keys + moved.values).toTypedArray())
        }
        return tracks
    }

    // ---- organizare ----

    private fun rescan(vararg files: File) {
        MediaScannerConnection.scanFile(getApplication(), files.map { it.path }.toTypedArray(), null, null)
    }

    private fun replaceTracks(change: (List<Track>) -> List<Track>) {
        // Atomic: a bulk search and a delete may both change the list (review I3).
        _library.update { lib -> if (lib is Library.Ready) lib.copy(tracks = change(lib.tracks)) else lib }
    }

    fun setKind(tracks: List<Track>, kind: Kind) = viewModelScope.launch { settings.setKinds(tracks.map { it.file.path }, kind) }

    fun createFolder(parent: File, name: String): String? = when (val r = FileOps.createFolder(parent, name)) {
        is FileOpResult.Ok -> { forgetListings(); null }
        FileOpResult.InvalidName -> str(R.string.name_invalid)
        FileOpResult.Exists -> str(R.string.name_exists)
        is FileOpResult.Failed -> str(R.string.op_failed, r.message)
    }

    private fun isPlaying(tracks: List<Track>) = player.state.value.path.let { p -> p != null && tracks.any { it.file.path == p } }

    private fun remapMarks(moves: Map<File, File>) = viewModelScope.launch {
        val paths = moves.entries.associate { it.key.path to it.value.path }
        withContext(Dispatchers.IO) {
            metaStore.remap(paths)
            // #42: a negative's hidden original goes where the negative went.
            ro.cristiancasapu.karaoke.negative.Originals.follow(moves)
        }
        _meta.value = _meta.value.entries.associate { (k, v) -> (paths[k] ?: k) to v }
        settings.remapEdited(paths)
        settings.remapChoose(paths)
        settings.remapKinds(paths)
        settings.remapTranspose(paths)
        settings.remapRatings(paths)
        settings.remapCredits(paths)
    }

    /** Moves and renames running now, until their ratings follow the new names: ratings are not pruned meanwhile. */
    private val fileOps = java.util.concurrent.atomic.AtomicInteger()

    private inline fun <T> guarded(block: () -> T): T {
        fileOps.incrementAndGet()
        try { return block() } finally { fileOps.decrementAndGet() }
    }

    private fun guardUntil(job: kotlinx.coroutines.Job) {
        fileOps.incrementAndGet()
        job.invokeOnCompletion { fileOps.decrementAndGet() }
    }

    fun move(tracks: List<Track>, dest: File): String? {
        if (isPlaying(tracks)) return str(R.string.busy_playing)
        if (tracks.all { it.file.parentFile == dest }) return null
        // Final review #5: to a card the files are copied and compared byte by byte: never on the UI thread.
        fileOps.incrementAndGet()
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { FileOps.move(tracks.map { it.file }, dest) }
                moveDone(tracks, dest, r)?.let { _notice.value = it }
            } finally {
                fileOps.decrementAndGet()
            }
        }
        return null
    }

    // ---- coș (#44/#45, D-0005): never away for good ----

    private val _trashRequest = MutableStateFlow<android.content.IntentSender?>(null)
    /** Android's own question for the system trash (API 30+); MainActivity shows it and answers [trashAnswered]. */
    val trashRequest: kotlinx.coroutines.flow.StateFlow<android.content.IntentSender?> = _trashRequest
    private var pendingTrash: List<File> = emptyList()
    /** One delete at a time, until Android's answer (review I1): a second request or a double tap does nothing. */
    private val trashGate = Trash.Gate()

    /** The MediaStore row of a file (audio, then video for .mp4), or null when MediaStore does not know it. */
    private fun mediaUri(f: File): android.net.Uri? {
        val cr = getApplication<Application>().contentResolver
        for (base in listOf(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI)) {
            runCatching {
                cr.query(base, arrayOf(android.provider.MediaStore.MediaColumns._ID), "${android.provider.MediaStore.MediaColumns.DATA} = ?", arrayOf(f.path), null)?.use { c ->
                    if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(base, c.getLong(0))
                }
            }
        }
        return null
    }

    fun trash(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        if (isPlaying(tracks)) { _notice.value = str(R.string.busy_playing); return }
        if (!trashGate.tryStart()) return
        fileOps.incrementAndGet()
        viewModelScope.launch {
            var asked = false
            try {
                val files = tracks.map { it.file }
                val uris = withContext(Dispatchers.IO) { files.associateWith { mediaUri(it) } }
                val split = Trash.split(files, Build.VERSION.SDK_INT) { f -> uris[f]?.let { android.content.ContentUris.parseId(it) } }
                if (split.folder.isNotEmpty()) {
                    val roots = Roots.normalize(settings.current().musicRoots)
                    val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.ROOT).format(java.util.Date())
                    when (val r = withContext(Dispatchers.IO) { Trash.toFolder(split.folder, roots) { stamp } }) {
                        is MoveResult.Done -> {
                            remapMarks(Trash.destinations(split.folder, r.moved, roots))
                            removed(split.folder)
                            rescan(*(split.folder + r.moved).toTypedArray())
                            if (split.system.isEmpty()) _notice.value = plural(R.plurals.trashed, split.folder.size)
                        }
                        is MoveResult.Conflict -> {
                            removed(Trash.left(split.folder))
                            _notice.value = str(R.string.move_conflict, r.names.joinToString(", "))
                        }
                        is MoveResult.Failed -> {
                            // Songs moved before the failure are no longer where the list says (review I2).
                            Trash.left(split.folder).let { if (it.isNotEmpty()) { removed(it); rescan(*it.toTypedArray()) } }
                            AppLog.w("trash", "esuat", mapOf("count" to split.folder.size))
                            _notice.value = str(R.string.op_failed, r.message)
                        }
                    }
                }
                if (split.system.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val cr = getApplication<Application>().contentResolver
                    pendingTrash = split.system.map { it.first }
                    _trashRequest.value = android.provider.MediaStore.createTrashRequest(cr, pendingTrash.mapNotNull { uris[it] }, true).intentSender
                    asked = true
                }
            } catch (e: Exception) {
                AppLog.w("trash", "esuat", mapOf("type" to e.javaClass.simpleName, "count" to tracks.size))
                _notice.value = str(R.string.op_failed, e.javaClass.simpleName)
            } finally {
                fileOps.decrementAndGet()
                if (!asked) { pendingTrash = emptyList(); trashGate.done() }
            }
        }
    }

    /** The question is on screen: not asked again if the activity is recreated meanwhile. */
    fun trashShown() { _trashRequest.value = null }

    /** Android's trash question was answered: on yes the songs leave the library (they stay restorable ~30 days). */
    fun trashAnswered(ok: Boolean) {
        val files = pendingTrash
        pendingTrash = emptyList()
        _trashRequest.value = null
        trashGate.done()
        if (!ok || files.isEmpty()) return
        removed(files)
        _notice.value = plural(R.plurals.trashed, files.size)
    }

    private fun removed(files: List<File>) {
        val gone = files.toSet()
        replaceTracks { all -> all.filterNot { it.file in gone } }
        player.forget(gone.map { it.path }.toSet())
        forgetListings()
        viewModelScope.launch { settings.forgetChoose(gone.map { it.path }) }
    }

    // ---- informații și versuri în masă (#45) ----

    fun findAll(tracks: List<Track>) = viewModelScope.launch {
        val fetcher = api() ?: run { _notice.value = str(R.string.lyrics_no_server); return@launch }
        val repo = LyricsRepository()
        ActivityCenter.track(TaskKind.LYRICS, str(R.string.activity_find_all, plural(R.plurals.songs, tracks.size))) { progress ->
            // On the main thread, like the player's own search: the network and the disk go to IO inside (review I3).
            val r = run {
                ro.cristiancasapu.karaoke.lyrics.BulkLyrics.run(
                    tracks.map { it.file },
                    hasLyrics = { f -> withContext(Dispatchers.IO) { repo.readLocal(f)?.lyrics != null } },
                    // Quietly: one "album found" toast per song would bury the result.
                    meta = { f -> if (_meta.value[f.path]?.takeUnless { CreditRules.needsAsking(it) } == null) withTimeoutOrNull(SearchBudget.META_MS) { fetchMetaNow(f.path) } },
                    find = { f ->
                        when (val found = searchAlone(fetcher, repo, f, SearchBudget())) {
                            is SearchResult.Saved -> ro.cristiancasapu.karaoke.lyrics.BulkLyrics.Found.SAVED
                            is SearchResult.Choose -> ro.cristiancasapu.karaoke.lyrics.BulkLyrics.Found.CHOOSE
                            is SearchResult.Failed ->
                                if (found.problem == ApiResult.Offline || found.problem == ApiResult.Unauthorized || found.problem == ApiResult.Forbidden || found.problem is ApiResult.Busy) throw ro.cristiancasapu.karaoke.lyrics.BulkLyrics.NoServer()
                                else ro.cristiancasapu.karaoke.lyrics.BulkLyrics.Found.NONE
                            else -> ro.cristiancasapu.karaoke.lyrics.BulkLyrics.Found.NONE
                        }
                    },
                    progress = { d, t -> progress.set(d, t) },
                    failed = { e -> AppLog.w("lyrics", "masa", mapOf("type" to e.javaClass.simpleName)) },
                )
            }
            val have = r.found + r.skipped
            val songs = plural(R.plurals.songs, r.total)
            val text = when {
                r.stopped -> str(R.string.find_all_stopped, have, songs)
                r.choose > 0 -> str(R.string.find_all_done_choose, have, songs, r.choose)
                else -> str(R.string.find_all_done, have, songs)
            }
            Outcome(Unit, text, ok = !r.stopped)
        }
        forgetListings()
    }

    /**
     * The search with nobody there to choose (#54, D-0009): a sure version is saved, with its credits; several unsure
     * ones mark the song "alege versurile", unless it already has lyrics (those stay, and are never marked).
     */
    private suspend fun searchAlone(api: LyricsApi, repo: LyricsRepository, audio: File, budget: SearchBudget): SearchResult {
        val path = audio.path
        val duration = trackFor(path)?.durationMs?.takeIf { it > 0 }?.div(1000.0)
        val r = LyricsSearch.find(api, repo, audio, guess(audio), duration, lyricistFor(path), budget, attended = false, savedRef = savedRef(path))
        logSearch(r, attended = false)
        when (r) {
            is SearchResult.Saved -> { keepCredits(path, r.version, chosen = false); settings.markChoose(path, false) }
            is SearchResult.Choose -> if (withContext(Dispatchers.IO) { repo.readLocal(audio)?.lyrics } == null) settings.markChoose(path, true)
            else -> Unit
        }
        return r
    }

    /** "Caută versurile din nou" from a song's ⋮: the open player's panel when it is that song, else quietly. */
    fun lyricsAgain(track: Track) {
        val path = track.file.path
        if (path == lyricsFor) { loadLyrics(path, force = true); return }
        viewModelScope.launch {
            val fetcher = api() ?: run { _notice.value = str(R.string.lyrics_no_server); return@launch }
            val name = track.file.nameWithoutExtension
            ActivityCenter.track(TaskKind.LYRICS, str(R.string.activity_lyrics, name)) { _ ->
                val budget = SearchBudget()
                val repo = LyricsRepository()
                // The details first, so the lyrics are searched with the names they found (#47).
                budget.step(SearchBudget.META_MS) { metaFor(path) }
                val hadLyrics = withContext(Dispatchers.IO) { repo.readLocal(track.file)?.lyrics } != null
                when (val r = searchAlone(fetcher, repo, track.file, budget)) {
                    is SearchResult.Saved -> Outcome(Unit, str(R.string.toast_lyrics_found, name))
                    is SearchResult.Choose -> Outcome(
                        Unit,
                        if (hadLyrics) plural(R.plurals.lyrics_again_kept, r.versions.size)
                        else getApplication<Application>().resources.getQuantityString(R.plurals.lyrics_again_choose, r.versions.size, r.versions.size, name),
                    )
                    SearchResult.NothingNew -> Outcome(Unit, str(R.string.versions_none_new))
                    SearchResult.NotFound ->
                        if (hadLyrics) Outcome(Unit, str(R.string.versions_none_new))
                        else Outcome(Unit, str(R.string.lyrics_again_none, name), ok = false)
                    is SearchResult.Failed -> Outcome(Unit, message(r.problem), ok = false)
                }
            }
            forgetListings()
        }
    }

    private fun moveDone(tracks: List<Track>, dest: File, r: MoveResult): String? = when (r) {
        is MoveResult.Done -> {
            val moved = tracks.associate { it.file to File(dest, it.file.name) }
            replaceTracks { all -> all.map { t -> moved[t.file]?.let { t.copy(file = it) } ?: t } }
            guardUntil(remapMarks(moved))
            rescan(*(moved.keys + moved.values).toTypedArray())
            ActivityCenter.finish(Done(TaskKind.MOVE, str(R.string.toast_moved, plural(R.plurals.files_n, moved.size), dest.name), true, null))
            null
        }
        is MoveResult.Conflict -> str(R.string.move_conflict, r.names.joinToString(", "))
        is MoveResult.Failed -> str(R.string.op_failed, r.message)
    }

    fun rename(track: Track, newName: String): String? =
        if (isPlaying(listOf(track))) str(R.string.busy_playing) else renameNow(track, newName)

    private fun renameNow(track: Track, newName: String): String? = when (val r = guarded { FileOps.rename(track.file, newName) }) {
        is FileOpResult.Ok -> {
            replaceTracks { all -> all.map { if (it.file == track.file) it.renamed(r.file) else it } }
            guardUntil(remapMarks(mapOf(track.file to r.file)))
            rescan(track.file, r.file)
            ActivityCenter.finish(Done(TaskKind.RENAME, str(R.string.toast_renamed, r.file.name), true, null))
            null
        }
        FileOpResult.InvalidName -> str(R.string.name_invalid)
        FileOpResult.Exists -> str(R.string.name_exists)
        is FileOpResult.Failed -> str(R.string.op_failed, r.message)
    }

    // ---- jurnalul aplicației (trimis la server pentru depanare, proprietarul 2026-12-06) ----

    private fun startLog() {
        LogSetup.ensure(getApplication())
        AppLog.i("app", "pornire", mapOf("version" to BuildConfig.VERSION_NAME))
        viewModelScope.launch { LogSetup.registerDevice(getApplication()) }
        viewModelScope.launch {
            while (true) {
                AppLog.flush()
                delay(60_000)
            }
        }
    }

    // ---- versuri ----

    private suspend fun api(): LyricsApi? {
        val p = settings.current()
        val token = settings.token()
        if (p.apiUrl.isBlank() || token.isNullOrBlank()) return null
        // Whether this server has the step-by-step search is learned once per address.
        if (p.apiUrl != steppedFor) { steppedFor = p.apiUrl; steppedOff = java.util.concurrent.atomic.AtomicBoolean(false) }
        return LyricsApi(p.apiUrl, token, http, steppedOff = steppedOff).also { askStats(it, p.apiUrl) }
    }

    @Volatile private var steppedFor: String? = null
    @Volatile private var steppedOff = java.util.concurrent.atomic.AtomicBoolean(false)
    private val durations by lazy { ro.cristiancasapu.karaoke.progress.DurationStats.of(getApplication<android.app.Application>().filesDir) }
    /** The server's own statistics, asked once per address; until they come (or without them) the device's count. */
    @Volatile private var serverStats: ro.cristiancasapu.karaoke.progress.ServerStats? = null
    @Volatile private var statsFor: String? = null

    private fun askStats(api: LyricsApi, url: String) {
        if (statsFor == url) return
        statsFor = url
        serverStats = null
        viewModelScope.launch { serverStats = runCatching { api.activityStats() }.getOrNull() }
    }

    private fun typical(kind: ro.cristiancasapu.karaoke.progress.WorkKind, minutes: Double?): Double? {
        val server = when (kind) {
            ro.cristiancasapu.karaoke.progress.WorkKind.LYRICS -> "search"
            ro.cristiancasapu.karaoke.progress.WorkKind.JOB -> "job"
            ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE -> "instrumental"
        }
        return serverStats?.typical(server, minutes ?: ro.cristiancasapu.karaoke.progress.ServerStats.UNKNOWN_MINUTES)
            ?: runCatching { durations.typical(kind.stat) }.getOrNull()
    }

    private val _lyricsWork = MutableStateFlow<ro.cristiancasapu.karaoke.progress.LiveWork?>(null)
    /** #58: the lyrics search on screen, as the server tells it; null when none runs. */
    val lyricsWork: StateFlow<ro.cristiancasapu.karaoke.progress.LiveWork?> = _lyricsWork
    private val _negativeWork = MutableStateFlow<ro.cristiancasapu.karaoke.progress.LiveWork?>(null)
    val negativeWork: StateFlow<ro.cristiancasapu.karaoke.progress.LiveWork?> = _negativeWork

    private fun trackFor(path: String): Track? =
        (_library.value as? Library.Ready)?.tracks?.firstOrNull { it.file.path == path }

    private fun guess(audio: File): TitleGuess {
        val t = trackFor(audio.path)
        return TitleGuess.from(t?.artist, t?.title, audio.name)
    }

    /** "Trimite versurile" (owner, 2026-12-08): the lyrics next to the song, as text, through Android's own window. */
    fun shareLyrics(path: String) = viewModelScope.launch {
        val ok = runCatching {
            val file = File(path)
            val lyrics = withContext(Dispatchers.IO) { LyricsRepository().readLocal(file)?.lyrics } ?: return@runCatching false
            val g = guess(file)
            val text = ro.cristiancasapu.karaoke.lyrics.LyricsShare.text(g.title, g.artist, lyrics, str(R.string.stanza_chorus))
            ShareSong.launch(getApplication(), ShareSong.lyricsIntent(text), str(R.string.share_lyrics))
        }.getOrDefault(false)
        if (!ok) _notice.value = str(R.string.share_failed)
    }

    /** "Trimite negativul" / "Trimite melodia": the audio file as it is; the receiver may only read it. */
    fun shareAudio(path: String, negative: Boolean) = viewModelScope.launch {
        val ok = runCatching {
            val file = File(path)
            val uri = withContext(Dispatchers.IO) { ShareSong.audioUri(getApplication(), file) } ?: return@runCatching false
            ShareSong.launch(getApplication(), ShareSong.audioIntent(uri, file.name), str(if (negative) R.string.share_negative else R.string.share_song))
        }.getOrDefault(false)
        if (!ok) _notice.value = str(R.string.share_failed)
    }

    /** What "Caută manual" starts from: the tags, or the file name. */
    fun lyricsGuess(path: String?): TitleGuess = path?.let { guess(File(it)) } ?: TitleGuess(null, "")

    /** Who wrote the lyrics, for the request: the file's own tag first, else what the app knows for sure. */
    private suspend fun lyricistFor(path: String): String? {
        val tag = withContext(Dispatchers.IO) {
            runCatching { File(path).takeIf { it.isFile && ro.cristiancasapu.karaoke.library.tags.TagFile.supports(it) }?.let { ro.cristiancasapu.karaoke.library.tags.TagFile.read(it)?.lyricist } }.getOrNull()
        }
        return CreditRules.lyricistParam(tag, _meta.value[path])
    }

    /** The log gets numbers and kinds only: never a title, an artist or a verse. */
    private fun logSearch(r: SearchResult, attended: Boolean) {
        val (kind, count) = when (r) {
            is SearchResult.Saved -> "salvat" to 1
            is SearchResult.Choose -> "de ales" to r.versions.size
            SearchResult.NothingNew -> "nimic nou" to 0
            SearchResult.NotFound -> "negăsit" to 0
            is SearchResult.Failed -> "eșec" to 0
        }
        AppLog.i("lyrics", "variante", mapOf("result" to kind, "count" to count, "attended" to attended))
    }

    /**
     * The credits of a saved version go to the song (#54): album and year fill, names by [CreditRules.merge]. Those
     * of a version saved without the owner choosing it count only when the server was sure of the song.
     */
    private suspend fun keepCredits(path: String, v: ApiVersion, chosen: Boolean) {
        // #57: every version saved passes through here; its origin is kept for a report and for a corrected version.
        withContext(Dispatchers.IO) {
            origins.saved(path, v.lyrics.source, v.lyrics.ref)
            ro.cristiancasapu.karaoke.contrib.Contrib.writtenText(path)?.let { origins.rehash(path, it) }
        }
        if (path == lyricsFor) refreshOrigin()
        val asked = guess(File(path)).title
        // Called for every version saved, by a search or by the owner's choice: the list shows the song's mark.
        _lyricsSaved.update { it + 1 }
        // The lyrics are saved by now: trouble with the app's own storage (a full disk) must not take the app down.
        val (had, next) = ro.cristiancasapu.karaoke.settings.SafeSave.run({ e -> AppLog.w("credits", "nepăstrat", mapOf("type" to e.javaClass.simpleName)) }) {
            withContext(Dispatchers.IO) {
                val had = metaStore.get(path)
                val base = had ?: SongInfo(origin = ro.cristiancasapu.karaoke.meta.Origin.NONE)
                val next = CreditRules.withVersion(base, CreditRules.ofVersion(v, chosen, asked))
                if (next != base) metaStore.put(path, next)
                had to next.takeIf { it != base }
            }
        } ?: return
        if (next == null) return
        _meta.update { it + (path to next) }
        queueCredits(path, had, next)
    }

    fun loadLyrics(path: String?, force: Boolean = false, manual: TitleGuess? = null) = searchLyrics(path, force, manual, TaskKind.LYRICS)

    /**
     * The lyrics of the song in the player (#54). Lyrics on disk are shown as they are; a search ([force]: "Caută
     * versurile din nou", "Alte variante", "Caută manual" with the names in [manual]) goes on past them but never
     * replaces them: what it finds is offered in the window. A song without lyrics gets the only version found.
     */
    private fun searchLyrics(path: String?, force: Boolean, manual: TitleGuess?, kind: TaskKind) {
        if (path == null || (path == lyricsFor && !force)) return
        if (ExternalAudio.isLink(path)) {
            // Opened from a file manager without a real file: there is nowhere to read or save lyrics.
            lyricsFor = path
            _lyrics.value = LyricsUi.Message(str(R.string.open_no_lyrics))
            return
        }
        lyricsFor = path
        _lyricsWork.value = null
        _lyrics.value = LyricsUi.Loading
        viewModelScope.launch {
            val name = File(path).nameWithoutExtension
            ActivityCenter.track(kind, str(if (kind == TaskKind.VERSIONS) R.string.activity_versions else R.string.activity_lyrics, name)) { _ ->
                val audio = File(path)
                val repo = LyricsRepository()
                val local = withContext(Dispatchers.IO) { repo.readLocal(audio)?.lyrics }
                val had = local?.let { LyricsUi.Shown(it, isEdited(path, it)) }
                fun show(state: LyricsUi) { if (path == lyricsFor) _lyrics.value = state }
                if (had != null && !force) { show(had); return@track Outcome(Unit, null) }
                val fetcher = api() ?: run {
                    show(had ?: LyricsUi.NoServer)
                    return@track Outcome(Unit, if (force) str(R.string.lyrics_no_server) else null, ok = false)
                }
                // Owner 2026-12-07: every step of the search together ends in under a minute.
                val budget = SearchBudget()
                // Lyrics are looked up with the artist and title the metadata found, the file name being the fallback;
                // the details get a few seconds only, so they never eat the minute. Meanwhile the panel names the step,
                // without a percent: the search's own bar starts with the search (emulator test, 2026-12-09: started
                // before the details, it ran to 88% on the usual duration before the server's first answer).
                if (manual == null) {
                    val details = ro.cristiancasapu.karaoke.progress.LiveWork(ro.cristiancasapu.karaoke.progress.WorkKind.LYRICS, typicalSec = null)
                    details.sample(ro.cristiancasapu.karaoke.progress.ServerActivity("meta"))
                    if (path == lyricsFor) _lyricsWork.value = details
                    try {
                        budget.step(SearchBudget.META_MS) { metaFor(path) }
                    } finally {
                        _lyricsWork.compareAndSet(details, null)
                    }
                }
                // #58: the panel follows the search; the usual duration on this device sets the pace until the server speaks.
                val work = ro.cristiancasapu.karaoke.progress.LiveWork(
                    ro.cristiancasapu.karaoke.progress.WorkKind.LYRICS,
                    withContext(Dispatchers.IO) { typical(ro.cristiancasapu.karaoke.progress.WorkKind.LYRICS, trackFor(path)?.durationMs?.takeIf { it > 0 }?.div(60_000.0)) },
                )
                if (path == lyricsFor) _lyricsWork.value = work
                val stepped = ro.cristiancasapu.karaoke.lyrics.LyricsVersions { a, t, d, raw, by -> fetcher.versionsStepped(a, t, d, raw, by) { work.sample(it) } }
                val duration = trackFor(path)?.durationMs?.takeIf { it > 0 }?.div(1000.0)
                // Names typed by hand still go with the file name, for the server's own reading of it.
                val asked = manual?.withRaw(audio.nameWithoutExtension) ?: guess(audio)
                val end = try {
                    LyricsSearch.search(stepped, repo, audio, asked, duration, lyricistFor(path), budget, attended = true, savedRef = savedRef(path))
                } finally {
                    _lyricsWork.compareAndSet(work, null)
                }
                val r = end.result
                if (r is SearchResult.Saved || r is SearchResult.Choose) {
                    // Not waited for: the result goes on screen first.
                    val took = work.elapsedSec()
                    viewModelScope.launch(Dispatchers.IO) { runCatching { durations.record("lyrics", took) } }
                }
                logSearch(r, attended = true)
                // What the song has on disk now: another search for it may have saved lyrics since this one began.
                val now = end.local?.let { LyricsUi.Shown(it, isEdited(path, it)) }
                // A search nobody asked for never puts the window or a message over lyrics the song got meanwhile.
                if (!force && now != null && r !is SearchResult.Saved) { show(now); return@track Outcome(Unit, null) }
                when (r) {
                    is SearchResult.Saved -> {
                        val l = r.loaded.lyrics!!
                        keepCredits(path, r.version, chosen = false)
                        settings.markChoose(path, false)
                        if (!l.synced) settings.markEdited(path, false)
                        show(LyricsUi.Shown(l, isEdited(path, l)))
                        forgetListings()
                        // Shown even when the file could not be written; then the message says so.
                        r.loaded.problem?.let { Outcome(Unit, message(it), ok = false) } ?: Outcome(Unit, str(R.string.toast_lyrics_found, name))
                    }
                    is SearchResult.Choose -> {
                        show(LyricsUi.Versions(r.versions, now, open = true))
                        Outcome(Unit, str(R.string.versions_found, r.versions.size))
                    }
                    SearchResult.NothingNew -> {
                        show(now ?: LyricsUi.Suggest(asked))
                        Outcome(Unit, str(R.string.versions_none_new))
                    }
                    SearchResult.NotFound -> {
                        // Never a dead end: without lyrics, the screen that leads on (other names, search again).
                        show(now ?: LyricsUi.Suggest(asked))
                        if (now != null) Outcome(Unit, str(R.string.versions_none_new)) else Outcome(Unit, str(R.string.lyrics_try_other), ok = false)
                    }
                    is SearchResult.Failed -> {
                        show(now ?: LyricsUi.Message(message(r.problem)))
                        Outcome(Unit, message(r.problem), ok = false)
                    }
                }
            }
        }
    }

    /** "Alte variante" and "Caută manual": the versions for [start] (the song's own names when null). */
    fun searchVersions(path: String?, start: TitleGuess? = null) {
        if (path == null || ExternalAudio.isLink(path)) return
        if (start != null && start.title.isNotBlank()) rememberOwnerIdentity(path, start)
        searchLyrics(path, force = true, manual = start?.takeIf { it.title.isNotBlank() }, kind = TaskKind.VERSIONS)
    }

    /** The owner picked a version: saved next to the song, replacing what it had; its credits go to the song. */
    fun chooseVersion(path: String?, v: ApiVersion) {
        if (path == null || path != lyricsFor) return
        viewModelScope.launch {
            val before = savedRef(path)
            val corrected = v.lyrics.revised_at != null && before != null && v.lyrics.ref != before
            val loaded = LyricsRepository().choose(File(path), v.lyrics)
            val l = loaded.lyrics ?: run { _notice.value = message(loaded.problem); return@launch }
            keepCredits(path, v, chosen = true)
            settings.markChoose(path, false)
            if (!l.synced) settings.markEdited(path, false)
            forgetListings()
            if (path != lyricsFor) return@launch
            _lyrics.value = LyricsUi.Shown(l, isEdited(path, l))
            ActivityCenter.finish(Done(TaskKind.LYRICS, str(if (corrected) R.string.lyrics_corrected_saved else R.string.toast_version_saved), true, null))
            if (loaded.problem != null) _notice.value = message(loaded.problem)
        }
    }

    /** "Renunță" in the window: the lyrics the song had come back; without any, the versions wait, closed. */
    fun closeVersions() {
        val v = _lyrics.value as? LyricsUi.Versions ?: return
        _lyrics.value = v.back ?: v.copy(open = false)
    }

    /** "Alege versurile (N)": the window again, with the versions already found. */
    fun reopenVersions() {
        val v = _lyrics.value as? LyricsUi.Versions ?: return
        _lyrics.value = v.copy(open = true)
    }

    private suspend fun isEdited(path: String, l: Lyrics) =
        if (l.synced) Edits.isMarked(l) else path in settings.current().editedTxt

    private fun message(p: ApiResult?): String = when (p) {
        ApiResult.NotFound, null -> str(R.string.lyrics_not_found)
        ApiResult.Offline -> str(R.string.lyrics_offline)
        ApiResult.Unauthorized -> str(R.string.lyrics_unauthorized)
        ApiResult.Forbidden -> str(R.string.lyrics_forbidden)
        is ApiResult.Busy -> str(R.string.lyrics_busy)
        is ApiResult.Error -> str(R.string.lyrics_error, p.message)
    }

    /** Saves and returns null, or returns the message to show (the editor stays open). */
    suspend fun saveEdited(path: String, edited: Lyrics): String? {
        // #57: his own hand-written text, about to change? Asked before the file is rewritten.
        val mine = !edited.synced && withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.contrib.Contrib.writtenText(path)?.let { origins.get(path)?.owns(it) } == true }
        val ok = LyricsRepository().save(File(path), edited)
        if (!ok) return str(R.string.save_failed)
        if (!edited.synced) settings.markEdited(path, true)
        // #57: his own hand-written text, changed: the new form goes up. An edit over a version of a source never does.
        if (mine) {
            withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.contrib.Contrib.writtenText(path)?.let { origins.written(path, it) } }
            queueContribution(path)
        }
        if (path == lyricsFor) _lyrics.value = LyricsUi.Shown(edited, true)
        // Lyrics written from the library: the list shows the song's mark at once.
        _lyricsSaved.update { it + 1 }
        return null
    }

    /** "Scrie versurile": see [LyricsRepository.saveNew]; saved, they are the owner's own lyrics for the song. */
    suspend fun saveWritten(path: String, written: Lyrics, replace: Boolean): ro.cristiancasapu.karaoke.lyrics.NewSave {
        val r = LyricsRepository().saveNew(File(path), written, replace)
        if (r == ro.cristiancasapu.karaoke.lyrics.NewSave.SAVED) {
            settings.markEdited(path, true)
            settings.markChoose(path, false)
            withContext(Dispatchers.IO) { ro.cristiancasapu.karaoke.contrib.Contrib.writtenText(path)?.let { origins.written(path, it) } }
            queueContribution(path)
            if (path == lyricsFor) { refreshOrigin(); _lyrics.value = LyricsUi.Shown(written, true) }
            _lyricsSaved.update { it + 1 }
        }
        return r
    }

    /** The owner kept the lyrics a search brought while he wrote: the player shows them if this is its song. */
    fun showFound(path: String) {
        _lyricsSaved.update { it + 1 }
        if (path == lyricsFor) loadLyrics(path)
    }

    // ---- negativ ----

    private val _negative = MutableStateFlow<NegStage?>(null)
    val negative: StateFlow<NegStage?> = _negative
    val sharedLink = MutableStateFlow("")

    fun hasServer(p: Prefs) = p.apiUrl.isNotBlank() && p.hasToken

    /** Runs in the ViewModel: the screen can be left while the server works. */
    /** The folder open in the library: the default place for a new negativ. */
    val libraryDir = MutableStateFlow<File?>(null)

    /** Shows or hides one of the player's buttons (Setări → Redare, owner 2026-12-09). */
    fun setButtonShown(b: ro.cristiancasapu.karaoke.player.PlayerButton, shown: Boolean) {
        viewModelScope.launch { settings.setButtonShown(b, shown) }
    }

    /** The folder open in the library, kept for the next start too (owner, 2026-12-09). */
    fun rememberDir(dir: File) {
        if (libraryDir.value == dir) return
        libraryDir.value = dir
        viewModelScope.launch { settings.setLastDir(ro.cristiancasapu.karaoke.library.LastDir.toSave(dir)) }
    }

    /**
     * #58: each of the two stages on the server (the song, then the negative) has its own bar, fed by what the
     * server says; a server that says nothing still gives its percent.
     */
    private fun followNegative(st: NegStage) {
        val (kind, a) = when (st) {
            is NegStage.Downloading -> ro.cristiancasapu.karaoke.progress.WorkKind.JOB to (st.activity ?: ro.cristiancasapu.karaoke.progress.ServerActivity("download", progress = st.percent))
            is NegStage.Separating -> ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE to (st.activity ?: ro.cristiancasapu.karaoke.progress.ServerActivity("separating", progress = st.percent))
            else -> {
                _negativeWork.value?.let { w ->
                    negJobSec?.let { j -> runCatching { durations.record(ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE.stat, w.elapsedSec() - j) } }
                }
                _negativeWork.value = null
                return
            }
        }
        var w = _negativeWork.value
        if (w == null) {
            val jobSec = typical(ro.cristiancasapu.karaoke.progress.WorkKind.JOB, null)
            val separationSec = typical(ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE, null)
            negPhases = ro.cristiancasapu.karaoke.progress.NegativePhases(jobSec, separationSec)
            negJobSec = null
            w = ro.cristiancasapu.karaoke.progress.LiveWork(
                ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE,
                if (jobSec != null && separationSec != null) jobSec + separationSec else null,
            )
            _negativeWork.value = w
        }
        // The song's part ends where the separation's begins: each is remembered for the next estimate.
        if (kind == ro.cristiancasapu.karaoke.progress.WorkKind.NEGATIVE && negJobSec == null) {
            negJobSec = w.elapsedSec().also { s -> runCatching { durations.record(ro.cristiancasapu.karaoke.progress.WorkKind.JOB.stat, s) } }
        }
        w.sample(negPhases?.overall(kind, a) ?: a)
    }

    @Volatile private var negPhases: ro.cristiancasapu.karaoke.progress.NegativePhases? = null
    @Volatile private var negJobSec: Double? = null

    fun startNegative(text: String, dest: File) {
        if (_negative.value.let { it is NegStage.Downloading || it is NegStage.Separating || it == NegStage.Saving }) return
        viewModelScope.launch {
            val p = settings.current()
            val token = settings.token()
            if (p.apiUrl.isBlank() || token.isNullOrBlank()) return@launch
            // A bar left by a run that ended badly is not shown again.
            _negativeWork.value = null
            _negative.value = NegStage.Downloading(0)
            val r = ActivityCenter.track(TaskKind.NEGATIVE, str(R.string.activity_negative)) { pr ->
                val out = NegativeClient(p.apiUrl, token, http, onLyrics = { f, source, ref -> origins.saved(f.path, source, ref) }).create(text, dest) { st ->
                    followNegative(st)
                    _negative.value = st
                    when (st) {
                        // The bar's own smooth percent, as on the negative screen.
                        is NegStage.Downloading, is NegStage.Separating -> pr.percent(_negativeWork.value?.let { (it.fraction() * 100).toInt() } ?: (st as? NegStage.Downloading)?.percent ?: (st as NegStage.Separating).percent)
                        else -> Unit
                    }
                }
                _negativeWork.value = null
                when (out) {
                    is NegStage.Done -> Outcome(out, str(R.string.toast_negative_done, out.file.name))
                    is NegStage.Failed -> Outcome(out, out.message ?: out.error.name, ok = false)
                    else -> Outcome(out, null)
                }
            }
            if (r is NegStage.Done) {
                val (artist, title) = FileName.complete(r.file, null, null)
                val track = Track(r.file, title, artist, 0, System.currentTimeMillis() / 1000)
                replaceTracks { all -> all.filterNot { it.file == r.file } + track }
                rescan(r.file)
            }
            _negative.value = r
        }
    }

    /**
     * "Deschide cu Karaoke Acasă": play the file, with its lyrics when it is found on disk.
     * On a cold start the library is still being scanned: wait for it (at most 15 s) so the file can be matched.
     * Without a real file the song still plays, from the file manager's link, without lyrics (plan, Task 16).
     */
    fun openExternal(uri: android.net.Uri) {
        viewModelScope.launch {
            scanOnce()
            val lib = withTimeoutOrNull(15_000) { _library.first { it is Library.Ready } } as? Library.Ready
            val file = withContext(Dispatchers.IO) { ExternalAudio.resolve(getApplication(), uri, lib?.tracks.orEmpty()) }
            if (file == null) {
                val name = withContext(Dispatchers.IO) { ExternalAudio.displayName(getApplication(), uri) }
                val (artist, title) = FileName.complete(File(name), null, null)
                player.playUri(uri, title, artist)
                screen.value = Screen.Player
                return@launch
            }
            val t = trackFor(file.path) ?: FileName.complete(file, null, null).let { (a, ti) -> Track(file, ti, a, 0, 0) }
            player.play(listOf(t), 0)
            screen.value = Screen.Player
        }
    }

    fun playNegative() {
        val done = _negative.value as? NegStage.Done ?: return
        val t = trackFor(done.file.path) ?: Track(done.file, done.file.nameWithoutExtension, null, 0, 0)
        player.play(listOf(t), 0)
        screen.value = Screen.Player
    }

    // ---- setări ----

    /**
     * "Salvează" a premium key (owner, 2026-12-09): the server checks it first; only a good one is saved, and it is
     * then used instead of the built-in key, which stays in the app.
     */
    suspend fun saveKey(typed: String): KeySaveUi {
        val r = ro.cristiancasapu.karaoke.settings.PremiumKey.save(
            typed, check = { LyricsApi(settings.current().apiUrl, it, http).check() }, store = { settings.setToken(it) },
        )
        return when (r) {
            is ConnCheck.Ok -> KeySaveUi(true, str(R.string.key_saved, r.version))
            ConnCheck.BadToken -> KeySaveUi(false, str(R.string.key_bad))
            ConnCheck.Offline -> KeySaveUi(false, str(R.string.key_offline))
            null -> KeySaveUi(false, "")
        }
    }

    /**
     * "Verifică legătura": the built-in server answers, and the key is good (owner, 2026-12-09) — the one just typed,
     * else the saved one, else the built-in one.
     */
    suspend fun checkConnection(typed: String): String {
        val t = typed.ifBlank { settings.token().orEmpty() }
        return when (val r = LyricsApi(settings.current().apiUrl, t, http).check()) {
            is ConnCheck.Ok -> str(R.string.conn_ok, r.version)
            ConnCheck.BadToken -> str(R.string.conn_bad_token)
            ConnCheck.Offline -> str(R.string.conn_fail)
        }
    }

    // ---- actualizări ----

    private val _update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val update: StateFlow<UpdateUi> = _update
    var bannerDismissed = MutableStateFlow(false)

    private fun updatesDir() = File(getApplication<Application>().cacheDir, "updates")

    /** At start: at most every 6 hours. From Settings: always ([manual]). */
    fun checkUpdates(manual: Boolean, now: Long = System.currentTimeMillis()) = viewModelScope.launch {
        val p = settings.current()
        if (!manual && (!p.autoUpdate || !UpdatePolicy.due(now, p.lastUpdateCheck))) return@launch
        if (_update.value is UpdateUi.Downloading) return@launch
        _update.value = UpdateUi.Checking
        val rel = UpdateChecker(http).latest()
        settings.setLastUpdateCheck(now)
        _update.value = when {
            rel == null -> if (manual) UpdateUi.Failed(str(R.string.update_check_failed)) else UpdateUi.Idle
            !Version.isNewer(rel.version, BuildConfig.VERSION_NAME) -> UpdateUi.UpToDate(BuildConfig.VERSION_NAME)
            else -> UpdateUi.Available(rel)
        }
        val avail = _update.value
        if (avail is UpdateUi.Available) {
            bannerDismissed.value = false
            if (p.autoUpdate) download(avail.release)
        }
    }

    fun download(rel: Release) = viewModelScope.launch {
        if (_update.value is UpdateUi.Downloading) return@launch
        val target = File(updatesDir(), "karaoke-acasa-${rel.version}.apk")
        if (target.isFile && target.length() == rel.size) {
            _update.value = UpdateUi.Ready(rel, target)
            return@launch
        }
        updatesDir().listFiles()?.forEach { it.delete() }
        _update.value = UpdateUi.Downloading(rel, 0)
        val apk = ActivityCenter.track(TaskKind.UPDATE, str(R.string.activity_update, rel.version)) { pr ->
            val f = Downloader(http).fetch(rel.apkUrl, rel.size, target) { pct -> _update.value = UpdateUi.Downloading(rel, pct); pr.set(pct, 100) }
            if (f != null) Outcome(f, str(R.string.toast_update_done, rel.version)) else Outcome(null, str(R.string.update_failed, "descărcare"), ok = false)
        }
        _update.value = if (apk != null) UpdateUi.Ready(rel, apk) else UpdateUi.Failed(str(R.string.update_failed, "descărcare"))
    }

    /** The newest APK we have: a downloaded update if it is newer, else the installed one (for "Trimite fișierul APK"). */
    fun apkToShare(): Pair<File, String> {
        val installed = File(getApplication<Application>().applicationInfo.sourceDir)
        val ready = _update.value as? UpdateUi.Ready
        val f = ro.cristiancasapu.karaoke.update.ShareApp.bestApk(installed, BuildConfig.VERSION_NAME, ready?.apk, ready?.release?.version)
        return f to (if (f == installed) BuildConfig.VERSION_NAME else ready!!.release.version)
    }

    fun setAutoUpdate(v: Boolean) = viewModelScope.launch { settings.setAutoUpdate(v) }

    fun setFont(v: Int) = viewModelScope.launch { settings.setFont(v) }
    fun stopPlayback() = player.stop()
    fun setUiSize(v: ro.cristiancasapu.karaoke.ui.theme.UiStep) = viewModelScope.launch { settings.setUiSize(v) }
    fun setLyricsShare(v: Int) = viewModelScope.launch { settings.setLyricsShare(v) }
    fun setPlayMode(m: ro.cristiancasapu.karaoke.player.PlayMode) = viewModelScope.launch { settings.setPlayMode(m) }
    fun setKaraoke(v: Boolean) = viewModelScope.launch { settings.setKaraoke(v) }
    fun setAutoPlay(v: Boolean) = viewModelScope.launch { settings.setAutoPlay(v) }
    fun toggleAutoPlay() { viewModelScope.launch { settings.toggleAutoPlay() } }
    fun nextPlayMode() { viewModelScope.launch { settings.nextPlayMode() } }
    fun setSort(v: Sort) = viewModelScope.launch { settings.setSort(v) }
    /** A folder chosen: Android indexes its songs first, so the ones copied just now show up (bug 2026-12-07). */
    fun setRoot(v: File) = viewModelScope.launch {
        settings.addMusicRoot(v.path)
        indexThenScan(listOf(v))
    }

    /** "Caută din nou": Android indexes the songs on disk under the chosen folders (or the whole storage), then a scan. */
    fun rescan() = viewModelScope.launch {
        val roots = Roots.normalize(settings.current().musicRoots).filter { it.isDirectory }
        indexThenScan(roots.ifEmpty { volumeRoots().toList() })
    }

    private suspend fun indexThenScan(dirs: List<File>) {
        _library.value = Library.Scanning
        withContext(Dispatchers.IO) {
            val files = dirs.flatMap { MusicIndex.files(it) }.distinct()
            withTimeoutOrNull(60_000) { MusicIndex.index(getApplication(), files) }
            AppLog.i("library", "indexare cerută", mapOf("files" to files.size))
        }
        scan()
    }
    fun removeRoot(v: String) = viewModelScope.launch { settings.removeMusicRoot(v); recount() }
    fun setAboutShown() = viewModelScope.launch { settings.setAboutShown() }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
