package ro.cristiancasapu.karaoke.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ro.cristiancasapu.karaoke.BuildConfig
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.KindMarks
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.player.PlayMode
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.store by preferencesDataStore(name = "setari")

data class Prefs(
    val apiUrl: String = "",
    val hasToken: Boolean = false,
    /** A premium key saved from Settings (owner, 2026-12-09), used instead of the built-in one. */
    val premiumKey: Boolean = false,
    val sort: Sort = Sort.AZ,
    val fontSp: Int = FONT_DEFAULT,
    val karaoke: Boolean = false,
    /** Owner, 2026-12-08: off means every song is loaded and waits for Play, wherever it comes from. */
    val autoPlay: Boolean = false,
    val musicRoot: String? = null,
    /** All music folders, in the order the owner added them; the first one holds "Negative". */
    val musicRoots: List<String> = emptyList(),
    /** The folder open in the library, reopened at the next start (owner, 2026-12-09). */
    val lastDir: String? = null,
    /** The player's buttons the owner hid (Setări → Redare, 2026-12-09). */
    val hiddenButtons: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet(),
    val editedTxt: Set<String> = emptySet(),
    /** #54: songs whose lyrics wait for the owner's choice (see [ChooseMarks]). */
    val chooseLyrics: Set<String> = emptySet(),
    /** Songs the owner marked by hand as negativ or melodie (path -> kind). */
    val kindMarks: Map<String, Kind> = emptyMap(),
    val playMode: PlayMode = PlayMode.NEXT,
    val aboutShown: Boolean = false,
    val autoUpdate: Boolean = true,
    /** "Curăță automat fișierele noi" (spec 5.7, on by default). */
    val autoCleanup: Boolean = true,
    val lastUpdateCheck: Long = 0,
    val uiSize: ro.cristiancasapu.karaoke.ui.theme.UiStep = ro.cristiancasapu.karaoke.ui.theme.UiStep.SMALL,
    val lyricsShare: Int = LYRICS_SHARE_DEFAULT,
    /** Stars 1–5 per song (path -> stars), the source of truth for „Muzică favorită”. */
    val ratings: Map<String, Int> = emptyMap(),
    /** Files whose tag still has to get the rating (spec „Favorite și stele”). */
    val ratingPending: List<ro.cristiancasapu.karaoke.library.PendingWrites.Entry> = emptyList(),
    /** #54: songs whose credits wait to be written into the file (see [CreditsQueue]). */
    val creditsPending: List<ro.cristiancasapu.karaoke.library.PendingWrites.Entry> = emptyList(),
    /** #41: a song's own step (path -> −4…+4), set from the player; first over [transposeGeneral]. */
    val transpose: Map<String, Int> = emptyMap(),
    /** #41: the step every song plays at unless it has its own. */
    val transposeGeneral: Int = 0,
) {
    companion object {
        const val FONT_MIN = 18
        const val FONT_MAX = 64
        const val FONT_DEFAULT = 32
        const val FONT_STEP = 4
        const val LYRICS_SHARE_MIN = 50
        const val LYRICS_SHARE_MAX = 80
        const val LYRICS_SHARE_DEFAULT = 60
    }
}

/** "Spațiul versurilor": 50..80 %, in steps of 5. */
fun lyricsShareClamp(v: Int): Int = ((v + 2) / 5 * 5).coerceIn(Prefs.LYRICS_SHARE_MIN, Prefs.LYRICS_SHARE_MAX)

class Settings(
    private val context: Context,
    private val defaults: ServerDefaults = ServerDefaults(BuildConfig.DEFAULT_API_URL, BuildConfig.DEFAULT_API_TOKEN),
) {
    private object K {
        val token = stringPreferencesKey("token_enc")
        val sort = stringPreferencesKey("sort")
        val font = intPreferencesKey("font_sp")
        val karaoke = booleanPreferencesKey("karaoke")
        val autoPlay = booleanPreferencesKey("auto_play")
        val root = stringPreferencesKey("music_root")
        val roots = stringPreferencesKey("music_roots")
        val lastDir = stringPreferencesKey("last_dir")
        val hiddenButtons = stringSetPreferencesKey("hidden_buttons")
        val edited = stringSetPreferencesKey("edited_txt")
        val chooseLyrics = stringSetPreferencesKey("choose_lyrics")
        val kinds = stringSetPreferencesKey("kind_marks")
        val transpose = stringSetPreferencesKey("transpose")
        val transposeGeneral = androidx.datastore.preferences.core.intPreferencesKey("transpose_general")
        val playMode = stringPreferencesKey("play_mode")
        val about = booleanPreferencesKey("about_shown")
        val autoUpdate = booleanPreferencesKey("auto_update")
        val autoCleanup = booleanPreferencesKey("auto_cleanup")
        val lastCheck = longPreferencesKey("last_update_check")
        val uiSize = stringPreferencesKey("ui_size")
        val lyricsShare = intPreferencesKey("lyrics_share")
        val ratings = stringSetPreferencesKey("rating_marks")
        val ratingPending = stringSetPreferencesKey("rating_pending")
        val creditsPending = stringSetPreferencesKey("credits_pending")
    }

    val prefs: Flow<Prefs> = context.store.data.map { p -> read(p) }

    private fun read(p: Preferences) = Prefs(
        apiUrl = defaults.url,
        hasToken = p[K.token] != null || defaults.token(null) != null,
        premiumKey = p[K.token] != null,
        sort = p[K.sort]?.let { runCatching { Sort.valueOf(it) }.getOrNull() } ?: Sort.AZ,
        fontSp = (p[K.font] ?: Prefs.FONT_DEFAULT).coerceIn(Prefs.FONT_MIN, Prefs.FONT_MAX),
        karaoke = p[K.karaoke] ?: false,
        autoPlay = p[K.autoPlay] ?: false,
        musicRoot = p[K.root],
        musicRoots = p[K.roots]?.split("\n")?.filter { it.isNotBlank() } ?: listOfNotNull(p[K.root]),
        lastDir = p[K.lastDir],
        hiddenButtons = ro.cristiancasapu.karaoke.player.PlayerButton.decode(p[K.hiddenButtons].orEmpty()),
        editedTxt = p[K.edited].orEmpty(),
        chooseLyrics = p[K.chooseLyrics].orEmpty(),
        kindMarks = KindMarks.decode(p[K.kinds].orEmpty()),
        transpose = Transpose.decode(p[K.transpose].orEmpty()),
        transposeGeneral = Transpose.clamp(p[K.transposeGeneral] ?: 0),
        playMode = PlayMode.parse(p[K.playMode]),
        aboutShown = p[K.about] ?: false,
        autoUpdate = p[K.autoUpdate] ?: true,
        autoCleanup = p[K.autoCleanup] ?: true,
        lastUpdateCheck = p[K.lastCheck] ?: 0,
        uiSize = ro.cristiancasapu.karaoke.ui.theme.UiStep.parse(p[K.uiSize]),
        lyricsShare = lyricsShareClamp(p[K.lyricsShare] ?: Prefs.LYRICS_SHARE_DEFAULT),
        ratings = ro.cristiancasapu.karaoke.library.RatingMarks.decode(p[K.ratings].orEmpty()),
        ratingPending = ro.cristiancasapu.karaoke.library.PendingWrites.decode(p[K.ratingPending].orEmpty()),
        creditsPending = ro.cristiancasapu.karaoke.library.PendingWrites.decode(p[K.creditsPending].orEmpty()),
    )

    suspend fun current(): Prefs = prefs.first()

    suspend fun setToken(v: String) = context.store.edit { it[K.token] = TokenVault.encrypt(v.trim()) }
    suspend fun token(): String? =
        defaults.token(context.store.data.first()[K.token]?.let { runCatching { TokenVault.decrypt(it) }.getOrNull() })
    suspend fun setSort(v: Sort) = context.store.edit { it[K.sort] = v.name }
    suspend fun setFont(v: Int) = context.store.edit { it[K.font] = v.coerceIn(Prefs.FONT_MIN, Prefs.FONT_MAX) }
    suspend fun setKaraoke(v: Boolean) = context.store.edit { it[K.karaoke] = v }
    suspend fun setAutoPlay(v: Boolean) = context.store.edit { it[K.autoPlay] = v }

    /** The player's buttons (2026-12-09): each tap starts from what is stored, so two quick taps count twice. */
    suspend fun toggleAutoPlay() = context.store.edit { it[K.autoPlay] = !(it[K.autoPlay] ?: false) }
    suspend fun nextPlayMode() = context.store.edit { it[K.playMode] = PlayMode.parse(it[K.playMode]).following().name }
    suspend fun setMusicRoot(v: String) = addMusicRoot(v)
    suspend fun addMusicRoot(v: String) = context.store.edit {
        val cur = it[K.roots]?.split("\n")?.filter { r -> r.isNotBlank() } ?: listOfNotNull(it[K.root])
        it[K.roots] = (cur + v).distinct().joinToString("\n")
    }
    /**
     * The folders ticked on the first start, after the stored ones (2026-12-09). Never replaces them: a folder out
     * for now (a card not mounted yet) keeps its place (review 2026-12-09).
     */
    suspend fun addMusicRoots(paths: List<String>) = context.store.edit {
        val cur = it[K.roots]?.split("\n")?.filter { r -> r.isNotBlank() } ?: listOfNotNull(it[K.root])
        it[K.roots] = (cur + paths).distinct().joinToString("\n")
    }

    suspend fun setLastDir(path: String?) = context.store.edit { if (path == null) it.remove(K.lastDir) else it[K.lastDir] = path }

    suspend fun setButtonShown(b: ro.cristiancasapu.karaoke.player.PlayerButton, shown: Boolean) = context.store.edit {
        val cur = it[K.hiddenButtons].orEmpty()
        it[K.hiddenButtons] = if (shown) cur - b.name else cur + b.name
    }

    suspend fun removeMusicRoot(v: String) = context.store.edit {
        val cur = it[K.roots]?.split("\n")?.filter { r -> r.isNotBlank() } ?: listOfNotNull(it[K.root])
        it[K.roots] = (cur - v).joinToString("\n")
        if (it[K.root] == v) it.remove(K.root)
    }
    suspend fun markEdited(path: String, edited: Boolean) = context.store.edit {
        val cur = it[K.edited].orEmpty()
        it[K.edited] = if (edited) cur + path else cur - path
    }
    suspend fun remapEdited(moves: Map<String, String>) = context.store.edit {
        it[K.edited] = EditedMarks.remap(it[K.edited].orEmpty(), moves)
    }
    suspend fun markChoose(path: String, on: Boolean) = context.store.edit {
        val cur = it[K.chooseLyrics].orEmpty()
        val next = ChooseMarks.set(cur, path, on)
        if (next != cur) it[K.chooseLyrics] = next
    }
    suspend fun remapChoose(moves: Map<String, String>) = context.store.edit {
        it[K.chooseLyrics] = ChooseMarks.remap(it[K.chooseLyrics].orEmpty(), moves)
    }
    suspend fun creditsQueue(path: String, stamp: Pair<Long, Long>) = context.store.edit {
        it[K.creditsPending] = CreditsQueue.add(it[K.creditsPending].orEmpty(), path, stamp)
    }
    suspend fun creditsDone(path: String) = context.store.edit {
        val cur = it[K.creditsPending].orEmpty()
        val next = CreditsQueue.done(cur, path)
        if (next != cur) it[K.creditsPending] = next
    }
    suspend fun creditsRetry(path: String, stamp: Pair<Long, Long>?) = context.store.edit {
        it[K.creditsPending] = CreditsQueue.retry(it[K.creditsPending].orEmpty(), path, stamp)
    }
    suspend fun remapCredits(moves: Map<String, String>) = context.store.edit {
        it[K.creditsPending] = CreditsQueue.remap(it[K.creditsPending].orEmpty(), moves)
    }
    suspend fun forgetChoose(paths: Collection<String>) = context.store.edit {
        it[K.chooseLyrics] = ChooseMarks.without(it[K.chooseLyrics].orEmpty(), paths)
    }
    suspend fun setKinds(paths: List<String>, kind: Kind) = context.store.edit {
        it[K.kinds] = KindMarks.encode(KindMarks.decode(it[K.kinds].orEmpty()) + paths.associateWith { kind })
    }
    suspend fun remapKinds(moves: Map<String, String>) = context.store.edit {
        it[K.kinds] = KindMarks.remap(it[K.kinds].orEmpty(), moves)
    }
    /** A song's own step; null, or the general step, removes it (the song follows the general step again). */
    suspend fun setTranspose(path: String, n: Int?) = context.store.edit {
        val general = it[K.transposeGeneral] ?: 0
        val m = Transpose.decode(it[K.transpose].orEmpty()) - path
        it[K.transpose] = Transpose.encode(if (n == null || Transpose.clamp(n) == general) m else m + (path to Transpose.clamp(n)))
    }
    /** #41: one step for [path] inside the store's own edit, so quick taps add up. */
    suspend fun shiftTranspose(path: String, delta: Int) = context.store.edit {
        it[K.transpose] = Transpose.encode(Transpose.shift(Transpose.decode(it[K.transpose].orEmpty()), it[K.transposeGeneral] ?: 0, path, delta))
    }
    suspend fun setTransposeGeneral(n: Int) = context.store.edit {
        it[K.transposeGeneral] = Transpose.clamp(n)
        it[K.transpose] = Transpose.encode(Transpose.withGeneral(Transpose.decode(it[K.transpose].orEmpty()), n))
    }
    suspend fun remapTranspose(moves: Map<String, String>) = context.store.edit {
        it[K.transpose] = Transpose.remap(it[K.transpose].orEmpty(), moves)
    }
    suspend fun setPlayMode(m: PlayMode) = context.store.edit { it[K.playMode] = m.name }
    suspend fun setAboutShown() = context.store.edit { it[K.about] = true }
    suspend fun setAutoUpdate(v: Boolean) = context.store.edit { it[K.autoUpdate] = v }
    suspend fun setAutoCleanup(v: Boolean) = context.store.edit { it[K.autoCleanup] = v }
    suspend fun setLastUpdateCheck(v: Long) = context.store.edit { it[K.lastCheck] = v }
    suspend fun setUiSize(v: ro.cristiancasapu.karaoke.ui.theme.UiStep) = context.store.edit { it[K.uiSize] = v.name }
    suspend fun setLyricsShare(v: Int) = context.store.edit { it[K.lyricsShare] = lyricsShareClamp(v) }

    private suspend fun ratingEdit(change: (RatingEdits.State) -> RatingEdits.State) = context.store.edit {
        val next = change(RatingEdits.State(it[K.ratings].orEmpty(), it[K.ratingPending].orEmpty()))
        it[K.ratings] = next.ratings
        it[K.ratingPending] = next.pending
    }
    suspend fun setRating(paths: List<String>, stars: Int?, stamp: (String) -> Pair<Long, Long>) = ratingEdit { RatingEdits.set(it, paths, stars, stamp) }
    suspend fun remapRatings(moves: Map<String, String>) {
        ratingEdit { RatingEdits.remap(it, moves) }
        // A renamed file was read already: reading it again would bring back a rating the user removed.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ro.cristiancasapu.karaoke.library.tags.RatingSeen.of(context.filesDir).moved(moves)
            ro.cristiancasapu.karaoke.library.AddedDates.of(context.filesDir).moved(moves)
            // #57: where the lyrics came from, and what waits to be sent, follow the song.
            ro.cristiancasapu.karaoke.lyrics.LyricsOrigins.of(context.filesDir).moved(moves)
            ro.cristiancasapu.karaoke.contrib.Outbox.of(context.filesDir).moved(moves)
        }
    }
    suspend fun pendingDone(path: String) = ratingEdit { RatingEdits.done(it, path) }
    suspend fun pendingWritten(path: String, stars: Int?, stamp: Pair<Long, Long>?) = ratingEdit { RatingEdits.written(it, path, stars, stamp) }
    suspend fun pendingRetry(path: String, stamp: Pair<Long, Long>?) = ratingEdit { RatingEdits.retry(it, path, stamp) }
    suspend fun adoptRatings(found: Map<String, Int>) = ratingEdit { RatingEdits.adopt(it, found) }
    suspend fun pruneRatings() = ratingEdit { RatingEdits.prune(it, { p -> java.io.File(p).let { it.isFile || ro.cristiancasapu.karaoke.library.Trash.inSystemTrash(it) } }, { d -> java.io.File(d).isDirectory }) }
}

/** The API token is stored encrypted with an AES-GCM key that never leaves the Android Keystore. */
object TokenVault {
    private const val ALIAS = "karaoke_token"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(enc: String): String {
        val raw = Base64.decode(enc, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
        return String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }
}
