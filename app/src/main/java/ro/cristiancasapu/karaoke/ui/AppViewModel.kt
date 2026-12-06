package ro.cristiancasapu.karaoke.ui

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.FolderTree
import ro.cristiancasapu.karaoke.library.MoveResult
import ro.cristiancasapu.karaoke.library.MusicRoot
import ro.cristiancasapu.karaoke.library.MusicScanner
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.ApiResult
import ro.cristiancasapu.karaoke.lyrics.ConnCheck
import ro.cristiancasapu.karaoke.lyrics.Edits
import ro.cristiancasapu.karaoke.lyrics.LyricsApi
import ro.cristiancasapu.karaoke.lyrics.LyricsFetcher
import ro.cristiancasapu.karaoke.lyrics.LyricsRepository
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.LyricsSource
import ro.cristiancasapu.karaoke.lyrics.Sidecar
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.settings.Settings
import java.io.File
import java.util.concurrent.TimeUnit

sealed interface Library {
    data object Scanning : Library
    data class Ready(val tracks: List<Track>, val suggestedRoot: File?) : Library
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val prefs: StateFlow<Prefs?> = settings.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val player = PlayerConnection(app)
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()

    private val _library = MutableStateFlow<Library>(Library.Scanning)
    val library: StateFlow<Library> = _library
    private val _lyrics = MutableStateFlow<LyricsUi>(LyricsUi.Loading)
    val lyrics: StateFlow<LyricsUi> = _lyrics
    private var lyricsFor: String? = null

    private fun str(id: Int, vararg args: Any) = getApplication<Application>().getString(id, *args)

    fun volumeRoots(): Set<File> {
        val sm = getApplication<Application>().getSystemService(StorageManager::class.java)
        val dirs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) sm.storageVolumes.mapNotNull { it.directory } else emptyList()
        @Suppress("DEPRECATION")
        return (dirs + Environment.getExternalStorageDirectory()).toSet()
    }

    fun scan() {
        _library.value = Library.Scanning
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) { MusicScanner(getApplication()).scan().filter { it.file.isFile } }
            _library.value = Library.Ready(tracks, MusicRoot.guess(tracks, volumeRoots()))
        }
    }

    fun entries(dir: File, sort: Sort, query: String): List<Entry> {
        val lib = _library.value as? Library.Ready ?: return emptyList()
        val listed = FolderTree(lib.tracks).list(dir, sort, query)
        if (query.isNotBlank()) return listed
        val known = listed.filterIsInstance<Entry.Folder>().map { it.dir }.toSet()
        val empty = dir.listFiles { f -> f.isDirectory && !f.isHidden && f !in known }.orEmpty()
            .map { Entry.Folder(it, 0, 0, 0) }.sortedBy { it.label.lowercase() }
        return listed.filterIsInstance<Entry.Folder>() + empty + listed.filterIsInstance<Entry.Song>()
    }

    // ---- organizare ----

    private fun rescan(vararg files: File) {
        MediaScannerConnection.scanFile(getApplication(), files.map { it.path }.toTypedArray(), null, null)
    }

    private fun replaceTracks(change: (List<Track>) -> List<Track>) {
        val lib = _library.value as? Library.Ready ?: return
        _library.value = lib.copy(tracks = change(lib.tracks))
    }

    fun createFolder(parent: File, name: String): String? = when (val r = FileOps.createFolder(parent, name)) {
        is FileOpResult.Ok -> null
        FileOpResult.InvalidName -> str(R.string.name_invalid)
        FileOpResult.Exists -> str(R.string.name_exists)
        is FileOpResult.Failed -> str(R.string.op_failed, r.message)
    }

    fun move(tracks: List<Track>, dest: File): String? = when (val r = FileOps.move(tracks.map { it.file }, dest)) {
        is MoveResult.Done -> {
            val moved = tracks.associate { it.file to File(dest, it.file.name) }
            replaceTracks { all -> all.map { t -> moved[t.file]?.let { t.copy(file = it) } ?: t } }
            rescan(*(moved.keys + moved.values).toTypedArray())
            null
        }
        is MoveResult.Conflict -> str(R.string.move_conflict, r.names.joinToString(", "))
        is MoveResult.Failed -> str(R.string.op_failed, r.message)
    }

    fun rename(track: Track, newName: String): String? = when (val r = FileOps.rename(track.file, newName)) {
        is FileOpResult.Ok -> {
            replaceTracks { all -> all.map { if (it.file == track.file) it.copy(file = r.file, title = null) else it } }
            rescan(track.file, r.file)
            null
        }
        FileOpResult.InvalidName -> str(R.string.name_invalid)
        FileOpResult.Exists -> str(R.string.name_exists)
        is FileOpResult.Failed -> str(R.string.op_failed, r.message)
    }

    // ---- versuri ----

    private suspend fun api(): LyricsFetcher? {
        val p = settings.current()
        val token = settings.token()
        if (p.apiUrl.isBlank() || token.isNullOrBlank()) return null
        return LyricsApi(p.apiUrl, token, http)
    }

    private fun trackFor(path: String): Track? =
        (_library.value as? Library.Ready)?.tracks?.firstOrNull { it.file.path == path }

    private fun guess(audio: File): TitleGuess {
        val t = trackFor(audio.path)
        return TitleGuess.from(t?.artist, t?.title, audio.name)
    }

    fun loadLyrics(path: String?, force: Boolean = false) {
        if (path == null || (path == lyricsFor && !force)) return
        lyricsFor = path
        _lyrics.value = LyricsUi.Loading
        viewModelScope.launch {
            val audio = File(path)
            val duration = trackFor(path)?.durationMs?.takeIf { it > 0 }?.div(1000.0)
            val fetcher = api()
            val repo = LyricsRepository(fetcher ?: LyricsFetcher { _, _, _ -> ApiResult.Error("") })
            val loaded = if (force && fetcher != null) {
                repo.refresh(audio, guess(audio), duration)
            } else {
                repo.readLocal(audio) ?: if (fetcher == null) null else repo.load(audio, guess(audio), duration)
            }
            if (path != lyricsFor) return@launch
            if (loaded?.source == LyricsSource.API && !loaded.lyrics!!.synced) settings.markEdited(path, false)
            _lyrics.value = when {
                loaded == null -> LyricsUi.NoServer
                loaded.lyrics != null -> LyricsUi.Shown(loaded.lyrics, isEdited(path, loaded.lyrics))
                else -> LyricsUi.Message(message(loaded.problem))
            }
        }
    }

    private suspend fun isEdited(path: String, l: Lyrics) =
        if (l.synced) Edits.isMarked(l) else path in settings.current().editedTxt

    private fun message(p: ApiResult?): String = when (p) {
        ApiResult.NotFound, null -> str(R.string.lyrics_not_found)
        ApiResult.Offline -> str(R.string.lyrics_offline)
        ApiResult.Unauthorized -> str(R.string.lyrics_unauthorized)
        is ApiResult.Error -> str(R.string.lyrics_error, p.message)
        is ApiResult.Found -> str(R.string.lyrics_not_found)
    }

    fun saveEdited(path: String, edited: Lyrics) {
        viewModelScope.launch {
            val repo = LyricsRepository { _, _, _ -> ApiResult.NotFound }
            repo.save(File(path), edited)
            if (!edited.synced) settings.markEdited(path, true)
            if (path == lyricsFor) _lyrics.value = LyricsUi.Shown(edited, true)
        }
    }

    fun hasLyricsFile(path: String) = Sidecar.all(File(path)).any { it.isFile }

    // ---- setări ----

    fun saveServer(url: String, token: String) = viewModelScope.launch {
        settings.setApiUrl(url)
        if (token.isNotBlank()) settings.setToken(token)
    }

    suspend fun checkConnection(url: String, token: String): String {
        val t = token.ifBlank { settings.token().orEmpty() }
        return when (val r = LyricsApi(url.trim().trimEnd('/'), t, http).check()) {
            is ConnCheck.Ok -> str(R.string.conn_ok, r.version)
            ConnCheck.BadToken -> str(R.string.conn_bad_token)
            ConnCheck.Offline -> str(R.string.conn_fail)
        }
    }

    fun setFont(v: Int) = viewModelScope.launch { settings.setFont(v) }
    fun setKaraoke(v: Boolean) = viewModelScope.launch { settings.setKaraoke(v) }
    fun setSort(v: Sort) = viewModelScope.launch { settings.setSort(v) }
    fun setRoot(v: File) = viewModelScope.launch { settings.setMusicRoot(v.path) }
    fun setAboutShown() = viewModelScope.launch { settings.setAboutShown() }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
