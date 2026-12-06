package ro.cristiancasapu.karaoke.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    root: File,
    roots: List<File>,
    sort: Sort,
    entriesOf: (File, Sort, String) -> List<Entry>,
    nowPlaying: NowPlaying,
    onPlay: (List<Track>, Int) -> Unit,
    onOpenPlayer: () -> Unit,
    onToggle: () -> Unit,
    onSort: (Sort) -> Unit,
    onCreateFolder: (File, String) -> String?,
    onMove: (List<Track>, File) -> String?,
    onRename: (Track, String) -> String?,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    refreshKey: Int,
    onNegative: () -> Unit = {},
) {
    var dir by remember(root) { mutableStateOf(root) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Track>()) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Track?>(null) }
    var moving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }

    val entries = remember(dir, sort, query, refreshKey, tick) { entriesOf(dir, sort, query) }
    val songs = entries.filterIsInstance<Entry.Song>().map { it.track }
    val selecting = selected.isNotEmpty()

    BackHandler(enabled = selecting || searching || dir != root) {
        when {
            selecting -> selected = emptySet()
            searching -> { searching = false; query = "" }
            else -> dir = Roots.up(dir, roots)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    when {
                        selecting -> Text(stringResource(R.string.selected, selected.size))
                        searching -> OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            modifier = Modifier.aboveKeyboard().fillMaxWidth(),
                        )
                        else -> Text(if (dir == root) stringResource(R.string.library_title) else dir.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    if (selecting || searching || dir != root) {
                        IconButton(onClick = {
                            when {
                                selecting -> selected = emptySet()
                                searching -> { searching = false; query = "" }
                                else -> dir = Roots.up(dir, roots)
                            }
                        }, modifier = Modifier.size(TOUCH)) {
                            Icon(if (selecting || searching) Icons.Filled.Clear else Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up))
                        }
                    }
                },
                actions = {
                    if (selecting) {
                        TextButton(onClick = { moving = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.move_to)) }
                        if (selected.size == 1) {
                            TextButton(onClick = { renaming = selected.first() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.rename)) }
                        }
                    } else {
                        if (!searching) {
                            TextButton(onClick = onNegative, modifier = Modifier.heightIn(min = TOUCH)) {
                                Icon(Icons.Filled.MicOff, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.create_negative), style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(onClick = { searching = true }, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.Search, stringResource(R.string.search_hint)) }
                        }
                        Box {
                            IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.sort)) }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                listOf(Sort.AZ to R.string.sort_az, Sort.ZA to R.string.sort_za, Sort.NEWEST to R.string.sort_newest, Sort.OLDEST to R.string.sort_oldest)
                                    .forEach { (s, label) ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(label), style = MaterialTheme.typography.titleMedium) },
                                            onClick = { onSort(s); sortMenu = false },
                                            leadingIcon = { if (s == sort) Icon(Icons.Filled.CheckCircle, null) },
                                            modifier = Modifier.heightIn(min = TOUCH),
                                        )
                                    }
                            }
                        }
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.MoreVert, stringResource(R.string.menu)) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (dir != Roots.HOME) DropdownMenuItem({ Text(stringResource(R.string.new_folder)) }, { menu = false; newFolder = true }, leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) }, modifier = Modifier.heightIn(min = TOUCH))
                                DropdownMenuItem({ Text(stringResource(R.string.settings)) }, { menu = false; onSettings() }, leadingIcon = { Icon(Icons.Filled.Settings, null) }, modifier = Modifier.heightIn(min = TOUCH))
                                DropdownMenuItem({ Text(stringResource(R.string.about)) }, { menu = false; onAbout() }, leadingIcon = { Icon(Icons.Filled.Info, null) }, modifier = Modifier.heightIn(min = TOUCH))
                            }
                        }
                    }
                },
            )
        },
        bottomBar = { if (nowPlaying.path != null) MiniPlayer(nowPlaying, onOpenPlayer, onToggle) },
    ) { pad ->
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text(stringResource(if (query.isBlank()) R.string.empty_folder else R.string.no_results), style = MaterialTheme.typography.headlineSmall)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                items(entries, key = { e -> if (e is Entry.Folder) "d:" + e.dir.path else "s:" + (e as Entry.Song).track.file.path }) { e ->
                    when (e) {
                        is Entry.Folder -> Row(
                            Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(enabled = !selecting) { dir = e.dir; query = ""; searching = false }.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Folder, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.folder_count, e.trackCount), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        is Entry.Song -> {
                            val t = e.track
                            val isSel = t in selected
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 72.dp)
                                    .combinedClickable(
                                        onClick = {
                                            if (selecting) selected = if (isSel) selected - t else selected + t
                                            else onPlay(songs, songs.indexOf(t))
                                        },
                                        onLongClick = { selected = selected + t },
                                    )
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(if (isSel) Icons.Filled.CheckCircle else Icons.Filled.MusicNote, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(t.artist, formatTime(t.durationMs)).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (newFolder) {
        NameDialog(stringResource(R.string.new_folder), stringResource(R.string.folder_name), "", { newFolder = false }) { name ->
            onCreateFolder(dir, name).also { if (it == null) tick++ }
        }
    }
    renaming?.let { t ->
        NameDialog(stringResource(R.string.rename), stringResource(R.string.new_name), t.file.nameWithoutExtension, { renaming = null }) { name ->
            onRename(t, name).also { if (it == null) { selected = emptySet(); tick++ } }
        }
    }
    if (moving) {
        FolderPicker(root, selected.size, roots = roots, onDismiss = { moving = false }, onPick = { dest ->
            moving = false
            message = onMove(selected.toList(), dest)
            selected = emptySet()
            tick++
        })
    }
    message?.let { MessageDialog(it) { message = null } }
}

@Composable
private fun MiniPlayer(now: NowPlaying, onOpen: () -> Unit, onToggle: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .heightIn(min = 72.dp).clickable(onClick = onOpen).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(now.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                now.artist?.let { Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 1) }
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(64.dp)) {
                Icon(
                    if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (now.playing) R.string.pause else R.string.play),
                    Modifier.size(48.dp),
                )
            }
        }
    }
}

/** Choose where to move: browse the folders under the music root, then "Mută aici" (with confirmation). */
@Composable
fun FolderPicker(
    root: File,
    count: Int,
    onDismiss: () -> Unit,
    onPick: (File) -> Unit,
    confirmText: Boolean = true,
    roots: List<File> = emptyList(),
) {
    var at by remember { mutableStateOf(root) }
    var confirm by remember { mutableStateOf(false) }
    val subdirs = remember(at) {
        if (at == Roots.HOME) roots else at.listFiles { f -> f.isDirectory && !f.isHidden }.orEmpty().sortedBy { it.name.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (at == root) stringResource(R.string.library_title) else at.name) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (at != root) {
                    item {
                        OutlinedButton(onClick = { at = if (roots.isNotEmpty()) Roots.up(at, roots) else at.parentFile ?: root }, modifier = Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.up))
                        }
                    }
                }
                items(subdirs) { d ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TOUCH).clickable { at = d }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(d.name, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = at != Roots.HOME, onClick = { if (confirmText) confirm = true else onPick(at) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(if (confirmText) R.string.move_here else R.string.root_use)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.move_confirm, count, at.name)) },
            confirmButton = { TextButton(onClick = { confirm = false; onPick(at) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.move_here)) } },
            dismissButton = { TextButton(onClick = { confirm = false }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
