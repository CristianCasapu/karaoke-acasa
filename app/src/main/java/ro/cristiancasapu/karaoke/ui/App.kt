package ro.cristiancasapu.karaoke.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ro.cristiancasapu.karaoke.R
import java.io.File

private sealed interface Screen {
    data object Library : Screen
    data object Player : Screen
    data object Editor : Screen
    data object Settings : Screen
    data object About : Screen
}

fun hasStorageAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

@Composable
fun App(vm: AppViewModel, extraSettings: @Composable () -> Unit = {}, extraAbout: @Composable () -> Unit = {}) {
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
        vm.scan()
    }
    val lib = vm.library.collectAsState().value
    var choosingRoot by remember { mutableStateOf(false) }
    if (lib is Library.Scanning) {
        Centered { CircularProgressIndicator(); Text(stringResource(R.string.scanning), style = MaterialTheme.typography.headlineSmall) }
        return
    }
    lib as Library.Ready
    val root = prefs.musicRoot?.let(::File)?.takeIf { it.isDirectory }
    if (root == null || choosingRoot) {
        RootChooser(lib, vm.volumeRoots(), onPick = { vm.setRoot(it); choosingRoot = false }, onRescan = { vm.scan() })
        return
    }

    var screen by remember { mutableStateOf<Screen>(Screen.Library) }
    var refresh by remember { mutableIntStateOf(0) }
    val now by vm.player.state.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    LaunchedEffect(now.path) { vm.loadLyrics(now.path) }

    when (screen) {
        Screen.Library -> Column(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) { UpdateBanner(vm) }
            LibraryScreen(
            root = root, sort = prefs.sort, entriesOf = vm::entries, nowPlaying = now,
            onPlay = { q, i -> vm.player.play(q, i); screen = Screen.Player },
            onOpenPlayer = { screen = Screen.Player }, onToggle = { vm.player.toggle() },
            onSort = { vm.setSort(it) },
            onCreateFolder = vm::createFolder, onMove = vm::move, onRename = vm::rename,
            onSettings = { screen = Screen.Settings }, onAbout = { screen = Screen.About },
            refreshKey = refresh,
            )
        }
        Screen.Player -> {
            BackHandler { screen = Screen.Library }
            PlayerScreen(
                now, vm.player, lyrics, prefs.fontSp, prefs.karaoke,
                onBack = { screen = Screen.Library },
                onFontChange = { vm.setFont(it) }, onKaraokeChange = { vm.setKaraoke(it) },
                onSearchAgain = { vm.loadLyrics(now.path, force = true) },
                onEdit = { screen = Screen.Editor },
            )
        }
        Screen.Editor -> {
            val shown = lyrics as? LyricsUi.Shown
            val path = now.path
            if (shown == null || path == null) {
                screen = Screen.Player
            } else {
                EditorScreen(shown.lyrics, onSave = { vm.saveEdited(path, it); screen = Screen.Player }, onClose = { screen = Screen.Player })
            }
        }
        Screen.Settings -> SettingsScreen(
            prefs, onBack = { screen = Screen.Library },
            onSaveServer = { u, t -> vm.saveServer(u, t) }, onCheck = vm::checkConnection,
            onFont = { vm.setFont(it) }, onChangeRoot = { choosingRoot = true; screen = Screen.Library },
            extra = extraSettings,
        )
        Screen.About -> AboutScreen(firstTime = false, onClose = { screen = Screen.Library }, extra = extraAbout)
    }
    LaunchedEffect(lib) { refresh++ }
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

/** First start (or "Schimbă"): confirm the guessed music folder or pick a folder that holds music. */
@Composable
private fun RootChooser(lib: Library.Ready, volumes: Set<File>, onPick: (File) -> Unit, onRescan: () -> Unit) {
    var other by remember { mutableStateOf(false) }
    val suggested = lib.suggestedRoot
    if (lib.tracks.isEmpty()) {
        Centered {
            Text(stringResource(R.string.root_none), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Button(onClick = onRescan, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.scan_again)) }
        }
        return
    }
    if (other || suggested == null) {
        val start = volumes.firstOrNull { v -> lib.tracks.any { it.file.path.startsWith(v.path + "/") } } ?: volumes.first()
        Surface(Modifier.fillMaxSize()) {
            FolderPicker(start, 0, onDismiss = { other = false }, onPick = onPick, confirmText = false)
        }
        return
    }
    val count = lib.tracks.count { it.file.path.startsWith(suggested.path + "/") }
    Centered {
        Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Text(stringResource(R.string.root_found, suggested.path, count), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = { onPick(suggested) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.root_use), style = MaterialTheme.typography.titleLarge) }
            OutlinedButton(onClick = { other = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.root_other), style = MaterialTheme.typography.titleLarge) }
        }
    }
}
