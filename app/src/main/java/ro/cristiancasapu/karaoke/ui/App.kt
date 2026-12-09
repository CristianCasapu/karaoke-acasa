package ro.cristiancasapu.karaoke.ui

import ro.cristiancasapu.karaoke.lyrics.NewSave
import kotlinx.coroutines.delay
import ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen
import ro.cristiancasapu.karaoke.ui.cleanup.ChooseTitleScreen
import ro.cristiancasapu.karaoke.ui.activity.Done
import ro.cristiancasapu.karaoke.ui.activity.line
import ro.cristiancasapu.karaoke.ui.activity.ActivityPanel
import ro.cristiancasapu.karaoke.ui.activity.ActivityFrame
import ro.cristiancasapu.karaoke.ui.activity.ActivityCenter
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Roots
import java.io.File

sealed interface Screen {
    data object Library : Screen
    data object Player : Screen
    /** A snapshot taken when "Editează" is tapped: song changes do not touch the editor. */
    data class Editor(val path: String, val lyrics: ro.cristiancasapu.karaoke.lyrics.Lyrics, val back: Screen = Player) : Screen {
        companion object {
            /** "Scrie versurile": the editor with nothing in it, for a song without lyrics. */
            /** Nothing to start from: the text is being written, not edited. */
            fun fresh(l: ro.cristiancasapu.karaoke.lyrics.Lyrics) = !l.synced && l.text.isBlank()
            fun empty(path: String, back: Screen) = Editor(path, ro.cristiancasapu.karaoke.lyrics.Lyrics(false, emptyList(), ""), back)
        }
    }
    data object Settings : Screen
    data object About : Screen
    data object Negative : Screen
    /** "Organizare librărie" (spec 5.4), from the library's ⋮. */
    data object Organize : Screen
}

fun hasStorageAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

@Composable
fun App(vm: AppViewModel, extraSettings: @Composable () -> Unit = {}, extraAbout: @Composable () -> Unit = {}) {
    val step = vm.prefs.collectAsState().value?.uiSize ?: ro.cristiancasapu.karaoke.ui.theme.UiStep.SMALL
    androidx.compose.runtime.CompositionLocalProvider(
        ro.cristiancasapu.karaoke.ui.theme.LocalUiSize provides ro.cristiancasapu.karaoke.ui.theme.UiSize.of(step),
    ) { AppContent(vm, extraSettings, extraAbout) }
}

@Composable
private fun AppContent(vm: AppViewModel, extraSettings: @Composable () -> Unit, extraAbout: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val prefs = vm.prefs.collectAsState().value ?: return
    var access by remember { mutableStateOf(hasStorageAccess(ctx)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) access = hasStorageAccess(ctx) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { access = hasStorageAccess(ctx) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    if (!prefs.aboutShown) {
        AboutScreen(firstTime = true, onClose = { vm.setAboutShown() })
        return
    }
    if (!access) {
        Centered {
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.perm_explain), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val i = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName))
                    runCatching { ctx.startActivity(i) }.onFailure { ctx.startActivity(Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                } else {
                    legacy.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
                }
            }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.perm_button), style = MaterialTheme.typography.titleLarge) }
        }
        return
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.scanOnce()
    }
    val lib = vm.library.collectAsState().value
    var choosingRoot by remember { mutableStateOf(false) }
    if (lib is Library.Scanning) {
        Centered { CircularProgressIndicator(); Text(stringResource(R.string.scanning), style = MaterialTheme.typography.headlineSmall) }
        return
    }
    lib as Library.Ready
    val roots = Roots.normalize(prefs.musicRoots).filter { it.isDirectory }
    var earlySettings by remember { mutableStateOf(false) }
    if (roots.isEmpty() && earlySettings) {
        // Reached from the "no music" screen: Settings work before any folder is chosen (bug 2026-12-07).
        SettingsScreen(
            prefs, onBack = { earlySettings = false },
            onPlayMode = { vm.setPlayMode(it) },
            onKaraoke = { vm.setKaraoke(it) }, onAutoPlay = { vm.setAutoPlay(it) },
            onSaveServer = { u, t -> vm.saveServer(u, t) }, onCheck = vm::checkConnection,
            onFont = { vm.setFont(it) }, onAddRoot = { earlySettings = false; choosingRoot = true },
            onRemoveRoot = { vm.removeRoot(it) },
            onUiSize = { vm.setUiSize(it) }, onLyricsShare = { vm.setLyricsShare(it) },
            onTransposeGeneral = { vm.setTransposeGeneral(it) },
            extra = { extraSettings() },
            onButton = vm::setButtonShown,
            folders = FoldersUi(found = remember(lib) { vm.foundFolders() }, onAdd = { earlySettings = false; vm.setRoot(it) }, onRescan = { vm.rescan() }),
        )
        return
    }
    if (roots.isEmpty() || choosingRoot) {
        RootChooser(
            lib, vm.volumeRoots(), adding = roots.isNotEmpty(), found = remember(lib) { vm.foundFolders() },
            onPick = { vm.setRoot(it); choosingRoot = false }, onPickMany = { vm.setRoots(it); choosingRoot = false },
            onRescan = { vm.rescan() },
            onCancel = { choosingRoot = false },
            onSettings = { earlySettings = true },
        )
        return
    }
    val root = if (roots.size > 1) Roots.HOME else roots.first()

    val screen by vm.screen.collectAsState()
    val notice by vm.notice.collectAsState()
    var refresh by remember { mutableIntStateOf(0) }
    var kindFilter by remember { mutableStateOf(ro.cristiancasapu.karaoke.library.KindFilter.ALL) }
    val playing by vm.player.state.collectAsState()
    // #49: names corrected while the song plays show at once.
    val now = playing.named(lib.tracks.firstOrNull { it.file.path == playing.path })
    val lyrics by vm.lyrics.collectAsState()
    val meta by vm.meta.collectAsState()
    LaunchedEffect(now.path) { vm.loadLyrics(now.path) }
    val running by ActivityCenter.running.collectAsState()
    val recent by ActivityCenter.recent.collectAsState()
    var toast by remember { mutableStateOf<Done?>(null) }
    var panel by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ActivityCenter.finished.collect { toast = it } }
    LaunchedEffect(toast) { if (toast != null) { delay(6_000); toast = null } }

    ActivityFrame(running, toast, onOpen = { panel = true }, onAction = vm::onDoneAction, onDismiss = { toast = null }, showBar = screen != Screen.Library && screen != Screen.Player, toastAtTop = screen == Screen.Player) {
    when (screen) {
        Screen.Library -> Column(Modifier.fillMaxSize()) {
            // Top and sides only (visual test 2026-12-07): with the keyboard's height as bottom padding this empty
            // banner grew to the keyboard's height and pushed the library, search results included, under it.
            Column(Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(
                androidx.compose.foundation.layout.WindowInsetsSides.Top + androidx.compose.foundation.layout.WindowInsetsSides.Horizontal,
            ))) { UpdateBanner(vm) }
            LibraryScreen(
            root = root, roots = roots, sort = prefs.sort, entriesOf = { d, so, q -> vm.entries(d, so, q, roots, kindFilter, prefs.kindMarks, prefs.ratings) }, nowPlaying = now,
            filter = kindFilter, onFilter = { kindFilter = it }, marks = prefs.kindMarks, onSetKind = vm::setKind,
            ratings = prefs.ratings,
            chooseLyrics = prefs.chooseLyrics,
            onRate = { ts, s -> vm.rate(ts.map { it.file.path }, s) },
            onPlay = { q, i -> vm.player.play(q, i); vm.screen.value = Screen.Player },
            onOpenPlayer = { vm.screen.value = Screen.Player }, onToggle = { vm.player.toggle() },
            onSort = { vm.setSort(it) },
            onCreateFolder = vm::createFolder, onMove = vm::move, onRename = vm::rename,
            onSettings = { vm.openSettings(Screen.Library) }, onAbout = { vm.screen.value = Screen.About },
            onNegative = { vm.screen.value = Screen.Negative },
            onOrganize = { vm.screen.value = Screen.Organize },
            onStop = vm::stopPlayback,
            running = running, onActivity = { panel = true },
            onAddFolder = { choosingRoot = true },
            onDirChange = vm::rememberDir,
            // Until the library is opened in this run, it reopens where it was at the last one (owner, 2026-12-09).
            startDir = vm.libraryDir.collectAsState().value ?: remember(roots) { ro.cristiancasapu.karaoke.library.LastDir.resolve(prefs.lastDir, roots) },
            onDelete = vm::trash, onFindAll = { vm.findAll(it) }, onLyricsAgain = vm::lyricsAgain, onSearchInfo = { t, g -> vm.searchInfo(t.file.path, g) },
            karaoke = prefs.karaoke, onKaraoke = { vm.setKaraoke(it) },
            onShareLyrics = { vm.shareLyrics(it.file.path) },
            onWriteLyrics = { vm.screen.value = Screen.Editor.empty(it.file.path, Screen.Library) },
            onShareAudio = { t -> vm.shareAudio(t.file.path, ro.cristiancasapu.karaoke.library.Kinds.of(t, prefs.kindMarks) == ro.cristiancasapu.karaoke.library.Kind.NEGATIVE) },
            infoOf = { meta[it] },
            creditsOf = { vm.shownCredits(it) },
            refreshKey = refresh, lyricsKey = vm.lyricsSaved.collectAsState().value,
            )
        }
        Screen.Player -> {
            BackHandler { vm.screen.value = Screen.Library }
            val local = now.path?.takeUnless { ro.cristiancasapu.karaoke.player.ExternalAudio.isLink(it) }
            val negativeNow = lib.tracks.firstOrNull { it.file.path == local }
                ?.let { ro.cristiancasapu.karaoke.library.Kinds.of(it, prefs.kindMarks) == ro.cristiancasapu.karaoke.library.Kind.NEGATIVE } ?: false
            PlayerScreen(
                now, vm.player, lyrics, prefs.fontSp, prefs.karaoke,
                onBack = { vm.screen.value = Screen.Library },
                onFontChange = { vm.setFont(it) }, onKaraokeChange = { vm.setKaraoke(it) },
                // A song from a link has no file of its own: nothing to send.
                onShareLyrics = local?.let { p -> { vm.shareLyrics(p) } },
                onShareAudio = local?.let { p -> { vm.shareAudio(p, negativeNow) } },
                negative = negativeNow,
                lyricsWork = vm.lyricsWork.collectAsState().value,
                playback = PlaybackUi(prefs.autoPlay, prefs.playMode, onAutoPlay = vm::toggleAutoPlay, onMode = vm::nextPlayMode),
                hidden = prefs.hiddenButtons,
                onWriteLyrics = local?.let { p -> { vm.screen.value = Screen.Editor.empty(p, Screen.Player) } },
                // #57: any lyrics of a song on the device can be reported, except the ones the user wrote himself.
                report = vm.lyricsOrigin.collectAsState().value.let { o ->
                    local?.takeIf { o?.written != true }?.let { p -> ReportUi(o?.reported == true) { reason -> vm.reportLyrics(p, reason) } }
                },
                transpose = if (now.path == null) null else TransposeUi(
                    vm.transposeNow.collectAsState().value, vm.transposeOwn.collectAsState().value, prefs.transposeGeneral,
                    onSet = { n -> vm.transposeBy(n - vm.transposeNow.value) }, onReset = vm::transposeReset,
                ),
                onSearchAgain = { vm.loadLyrics(now.path, force = true) },
                onSettings = { vm.openSettings(Screen.Player) },
                manualGuess = { vm.lyricsGuess(now.path) },
                onManualSearch = { a, t -> vm.searchVersions(now.path, ro.cristiancasapu.karaoke.lyrics.TitleGuess(a, t)) },
                info = now.path?.let { meta[it] },
                volume = vm.volume.collectAsState().value,
                onVolume = vm::setVolume,
                lyricsShare = prefs.lyricsShare,
                onStop = { vm.stopPlayback(); vm.screen.value = Screen.Library },
                activity = running.firstOrNull()?.let { androidx.compose.ui.res.stringResource(R.string.activity_menu) + " · " + it.line() },
                onActivity = { panel = true },
                // A song from a link has no file: nothing to rate.
                stars = now.path?.let { prefs.ratings[it] },
                onRate = now.path?.takeUnless { ro.cristiancasapu.karaoke.player.ExternalAudio.isLink(it) }?.let { p -> { s: Int? -> vm.rate(listOf(p), s) } },
                versions = VersionActions(
                    search = { g -> vm.searchVersions(now.path, g) },
                    choose = { v -> vm.chooseVersion(now.path, v) },
                    close = { vm.closeVersions() },
                    reopen = { vm.reopenVersions() },
                ),
                onEdit = {
                    val shown = lyrics as? LyricsUi.Shown
                    val p = now.path
                    if (shown != null && p != null) vm.screen.value = Screen.Editor(p, shown.lyrics)
                },
            )
        }
        is Screen.Editor -> {
            val ed = screen as Screen.Editor
            val scope = rememberCoroutineScope()
            var saveError by remember { mutableStateOf<String?>(null) }
            var foundMeanwhile by remember { mutableStateOf<ro.cristiancasapu.karaoke.lyrics.Lyrics?>(null) }
            val saveFailed = stringResource(R.string.save_failed)
            EditorScreen(
                ed.lyrics, prefs.fontSp,
                onSave = { edited ->
                    scope.launch {
                        if (Screen.Editor.fresh(ed.lyrics)) when (vm.saveWritten(ed.path, edited, replace = false)) {
                            NewSave.SAVED -> vm.screen.value = ed.back
                            NewSave.FOUND -> foundMeanwhile = edited
                            NewSave.FAILED -> saveError = saveFailed
                        } else {
                            saveError = vm.saveEdited(ed.path, edited)
                            if (saveError == null) vm.screen.value = ed.back
                        }
                    }
                },
                onClose = { vm.screen.value = ed.back },
            )
            foundMeanwhile?.let { mine ->
                WrittenMeanwhileDialog(
                    onMine = {
                        foundMeanwhile = null
                        scope.launch {
                            if (vm.saveWritten(ed.path, mine, replace = true) == NewSave.SAVED) vm.screen.value = ed.back else saveError = saveFailed
                        }
                    },
                    onFound = { foundMeanwhile = null; vm.showFound(ed.path); vm.screen.value = ed.back },
                    onDismiss = { foundMeanwhile = null },
                )
            }
            saveError?.let { MessageDialog(it) { saveError = null } }
        }
        Screen.Settings -> SettingsScreen(
            prefs, onBack = { vm.screen.value = vm.settingsReturn },
            onPlayMode = { vm.setPlayMode(it) },
            onKaraoke = { vm.setKaraoke(it) }, onAutoPlay = { vm.setAutoPlay(it) },
            onSaveServer = { u, t -> vm.saveServer(u, t) }, onCheck = vm::checkConnection,
            onFont = { vm.setFont(it) }, onAddRoot = { choosingRoot = true; vm.screen.value = Screen.Library },
            onRemoveRoot = { vm.removeRoot(it) },
            onUiSize = { vm.setUiSize(it) }, onLyricsShare = { vm.setLyricsShare(it) },
            onTransposeGeneral = { vm.setTransposeGeneral(it) },
            extra = { extraSettings() },
            onButton = vm::setButtonShown,
            start = settingsStartFor(vm.settingsReturn),
            folders = FoldersUi(
                chosen = remember(lib, prefs.musicRoots) {
                    prefs.musicRoots.map { r -> File(r).let { d -> ro.cristiancasapu.karaoke.library.FoundFolder(d, lib.tracks.count { Roots.inside(it.file, d) }) } }
                },
                found = remember(lib) { vm.foundFolders() }, onAdd = { vm.setRoot(it) }, onRescan = { vm.rescan() },
            ),
        )
        Screen.Organize -> {
            BackHandler { vm.screen.value = Screen.Library }
            val batches by vm.batches.collectAsState()
            val toClean by vm.toClean.collectAsState()
            val cleaning by vm.cleanup.collectAsState()
            LaunchedEffect(Unit) { vm.loadBatches() }
            ro.cristiancasapu.karaoke.ui.cleanup.OrganizeScreen(
                toClean = toClean, running = cleaning.running, auto = prefs.autoCleanup, onAuto = vm::setAutoCleanup,
                onStart = { vm.startCleanup() }, batches = batches,
                onReport = { vm.onDoneAction(ro.cristiancasapu.karaoke.ui.activity.DoneAction.Report(it)) },
                onUndo = vm::undoCleanup, onBack = { vm.screen.value = Screen.Library },
                progress = cleaning.done to cleaning.total,
            )
        }
        Screen.Negative -> {
            val stage by vm.negative.collectAsState()
            val shared by vm.sharedLink.collectAsState()
            NegativeScreen(
                initialLink = shared, stage = stage, hasServer = vm.hasServer(prefs),
                dest = vm.libraryDir.collectAsState().value?.takeIf { it != Roots.HOME && it.isDirectory } ?: roots.first(),
                roots = roots,
                onStart = { link, dir -> vm.startNegative(link, dir) }, onPlay = { vm.playNegative() },
                onBack = { vm.screen.value = Screen.Library },
                work = vm.negativeWork.collectAsState().value,
            )
        }
        Screen.About -> AboutScreen(firstTime = false, onClose = { vm.screen.value = Screen.Library }, extra = extraAbout)
    }
    }
    val report by vm.reportOpen.collectAsState()
    val choosing by vm.choosing.collectAsState()
    report?.let { (id, r) ->
        Surface(Modifier.fillMaxSize()) {
            CleanupReportScreen(r, onUndo = { vm.undoCleanup(id) }, onBack = { vm.reportOpen.value = null }, onChoose = { vm.choosing.value = it })
        }
        choosing?.let { i -> r.lines.getOrNull(i) }?.let { line ->
            val now by vm.player.state.collectAsState()
            ChooseTitleScreen(
                line, playing = now.playing && now.path == line.path, onPlay = vm::previewChoice,
                onSave = { a, t -> vm.saveChoice(a, t) }, onBack = vm::closeChoice,
            )
        }
    }
    if (panel) ActivityPanel(running, recent, onStopCleanup = vm::stopCleanup, onAction = vm::onDoneAction, onClose = { panel = false })
    LaunchedEffect(lib) { refresh++ }
    notice?.let { MessageDialog(it) { vm.clearNotice() } }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) { Column(Modifier.widthIn(max = 720.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) { content() } }
    }
}

/** No music found on the device: never a dead end (bug 2026-12-07). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun EmptyLibrary(onRescan: () -> Unit, onPickFolder: () -> Unit, onSettings: () -> Unit) {
    Centered {
        Text(stringResource(R.string.root_none), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(onClick = onRescan, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.scan_again), style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(onClick = onPickFolder, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.root_pick), style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(onClick = onSettings, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** First start (or "Schimbă"): confirm the guessed music folder or pick a folder that holds music. */
@Composable
private fun RootChooser(
    lib: Library.Ready,
    volumes: Set<File>,
    adding: Boolean,
    found: List<ro.cristiancasapu.karaoke.library.FoundFolder>,
    onPick: (File) -> Unit,
    onPickMany: (List<File>) -> Unit,
    onRescan: () -> Unit,
    onCancel: () -> Unit,
    onSettings: () -> Unit = {},
) {
    var other by remember { mutableStateOf(adding) }
    if (lib.tracks.isEmpty() && !other) {
        EmptyLibrary(onRescan = onRescan, onPickFolder = { other = true }, onSettings = onSettings)
        return
    }
    // Songs only in folders never proposed (Download, an app's folder): the picker, not "found music" in an empty one.
    if (other || !ro.cristiancasapu.karaoke.library.LibraryFolders.anyMusic(found)) {
        val start = volumes.firstOrNull { v -> lib.tracks.any { it.file.path.startsWith(v.path + "/") } } ?: volumes.first()
        Surface(Modifier.fillMaxSize()) {
            FolderPicker(start, 0, onDismiss = { if (adding) onCancel() else other = false }, onPick = onPick, confirmText = false)
        }
        return
    }
    // Owner, 2026-12-09: every folder found, ticked; "Alt dosar…" opens the picker.
    FirstRunFolders(found, onContinue = onPickMany, onOther = { other = true })
}
