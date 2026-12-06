package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.ExperimentalLayoutApi


import androidx.compose.material3.ExtendedFloatingActionButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import ro.cristiancasapu.karaoke.library.NavTree
import ro.cristiancasapu.karaoke.ui.theme.LocalPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.KindFilter
import ro.cristiancasapu.karaoke.library.Kinds
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
    onAddFolder: () -> Unit = {},
    onDirChange: (File) -> Unit = {},
    filter: KindFilter = KindFilter.ALL,
    onFilter: (KindFilter) -> Unit = {},
    marks: Map<String, Kind> = emptyMap(),
    onSetKind: (List<Track>, Kind) -> Unit = { _, _ -> },
) {
    // Opens on the first music folder, so songs are visible right away (the tree shows the others).
    var dir by remember(root) { mutableStateOf(if (root == Roots.HOME) roots.firstOrNull() ?: root else root) }
    var expanded by remember(root) { mutableStateOf(roots.take(1).toSet()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<Track>()) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Track?>(null) }
    var moving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(dir) { onDirChange(dir) }
    // A selection made under another filter could include songs that are no longer shown.
    LaunchedEffect(filter) { selected = emptySet() }
    val searching = query.isNotBlank()
    val entries = remember(dir, sort, query, refreshKey, tick, filter, marks) {
        if (searching) entriesOf(Roots.HOME, sort, query) else entriesOf(dir, sort, "")
    }
    val songs = entries.filterIsInstance<Entry.Song>().map { it.track }
    val selecting = selected.isNotEmpty()
    val open: (File) -> Unit = { d -> dir = d; query = ""; expanded = expanded + NavTree.pathTo(d, roots) + d }

    BackHandler(enabled = selecting || searching || dir != root) {
        when {
            selecting -> selected = emptySet()
            searching -> query = ""
            else -> dir = Roots.up(dir, roots)
        }
    }


    // Pieces shared by the wide (tablet) and the compact (phone) top bar.
    val SearchField: @Composable (Modifier) -> Unit = { m ->
OutlinedTextField(
    value = query,
    onValueChange = { query = it },
    placeholder = { Text(stringResource(R.string.search_all), style = MaterialTheme.typography.titleMedium) },
    leadingIcon = { Icon(Icons.Filled.Search, null) },
    trailingIcon = {
        if (searching) IconButton(onClick = { query = "" }, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.Clear, stringResource(R.string.cancel)) }
    },
    singleLine = true,
    shape = RoundedCornerShape(28.dp),
    textStyle = MaterialTheme.typography.titleMedium,
    colors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedBorderColor = Color.Transparent,
    ),
    modifier = m.heightIn(min = TOUCH).aboveKeyboard(),
)
    }
    val SortButton: @Composable (Boolean) -> Unit = { iconOnly ->
Box {
    if (iconOnly) {
        IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.Sort, stringResource(sortLabel(sort)), Modifier.size(28.dp)) }
    } else {
        TextButton(onClick = { sortMenu = true }, modifier = Modifier.heightIn(min = TOUCH)) {
            Icon(Icons.AutoMirrored.Filled.Sort, null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(sortLabel(sort)), style = MaterialTheme.typography.titleMedium)
        }
    }
    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
        listOf(Sort.AZ, Sort.ZA, Sort.NEWEST, Sort.OLDEST).forEach { s ->
            DropdownMenuItem(
                text = { Text(stringResource(sortLabel(s)), style = MaterialTheme.typography.titleMedium) },
                onClick = { onSort(s); sortMenu = false },
                leadingIcon = { if (s == sort) Icon(Icons.Filled.CheckCircle, null) },
                modifier = Modifier.heightIn(min = TOUCH),
            )
        }
    }
}
    }
    val MoreMenu: @Composable () -> Unit = {
Box {
    IconButton(onClick = { menu = true }, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.MoreVert, stringResource(R.string.menu)) }
    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
        if (dir != Roots.HOME) DropdownMenuItem({ Text(stringResource(R.string.new_folder)) }, { menu = false; newFolder = true }, leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) }, modifier = Modifier.heightIn(min = TOUCH))
        DropdownMenuItem({ Text(stringResource(R.string.about)) }, { menu = false; onAbout() }, leadingIcon = { Icon(Icons.Filled.Info, null) }, modifier = Modifier.heightIn(min = TOUCH))
    }
}
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            // The folder navigator needs both width and height: a phone held sideways is wide but too short for it.
            val wide = maxWidth >= 720.dp && maxHeight >= 480.dp
            val short = maxHeight < 480.dp
            Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 24.dp else 16.dp)) {
                // ---- phone: title with icons, then the search on its own line (design A, owner 2026-12-06) ----
                if (!wide && !selecting) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (dir != root && !searching) {
                            IconButton(onClick = { dir = Roots.up(dir, roots) }, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up)) }
                        }
                        Text(
                            stringResource(R.string.library_title),
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = if (short) Modifier.padding(end = 12.dp) else Modifier.weight(1f),
                        )
                        if (short) {
                            SearchField(Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = onNegative, modifier = Modifier.heightIn(min = TOUCH)) {
                                Icon(Icons.Filled.MicOff, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.create_negative), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        SortButton(true)
                        IconButton(onClick = onSettings, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.Settings, stringResource(R.string.settings), Modifier.size(30.dp)) }
                        MoreMenu()
                    }
                    if (!short) SearchField(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                } else {
                // ---- top bar: title, search, sort, "Creează negativ", menu ----
                Row(
                    // On a phone the selection actions scroll sideways instead of being squeezed.
                    Modifier.fillMaxWidth().then(if (!wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                        .padding(top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 8.dp),
                ) {
                    if (selecting) {
                        IconButton(onClick = { selected = emptySet() }, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.Clear, stringResource(R.string.cancel)) }
                        Text(stringResource(R.string.selected, selected.size), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(end = 8.dp))
                        FilledTonalButton(onClick = { moving = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.move_to), style = MaterialTheme.typography.titleMedium) }
                        val allNeg = selected.all { Kinds.of(it, marks) == Kind.NEGATIVE }
                        FilledTonalButton(
                            onClick = { onSetKind(selected.toList(), if (allNeg) Kind.SONG else Kind.NEGATIVE); selected = emptySet() },
                            modifier = Modifier.heightIn(min = TOUCH),
                        ) { Text(stringResource(if (allNeg) R.string.mark_song else R.string.mark_negative), style = MaterialTheme.typography.titleMedium) }
                        if (selected.size == 1) {
                            FilledTonalButton(onClick = { renaming = selected.first() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.rename), style = MaterialTheme.typography.titleMedium) }
                        }
                    } else {
                        if (!wide && dir != root && !searching) {
                            IconButton(onClick = { dir = Roots.up(dir, roots) }, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up)) }
                        }
                        Text(
                            stringResource(R.string.library_title),
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        SearchField(Modifier.weight(1f))
                        SortButton(false)
                        Button(onClick = onNegative, modifier = Modifier.heightIn(min = TOUCH)) {
                            Icon(Icons.Filled.MicOff, null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.create_negative), style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = onSettings, modifier = Modifier.size(TOUCH)) { Icon(Icons.Filled.Settings, stringResource(R.string.settings), Modifier.size(30.dp)) }
                        MoreMenu()
                    }
                }
                }

                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    // ---- left: folder tree ----
                    if (wide) {
                        val top = remember(roots, refreshKey, tick, filter, marks) { entriesOf(Roots.HOME, Sort.AZ, "").filterIsInstance<Entry.Folder>() }
                        val nodes = remember(top, expanded, refreshKey, tick, filter, marks) {
                            NavTree.visible(top, expanded) { d -> entriesOf(d, Sort.AZ, "").filterIsInstance<Entry.Folder>() }
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.32f).fillMaxHeight().padding(bottom = 16.dp),
                        ) {
                            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(nodes, key = { it.dir.path }) { n ->
                                    TreeRow(
                                        n, current = !searching && n.dir == dir,
                                        onOpen = { open(n.dir) },
                                        onToggle = { expanded = if (n.expanded) expanded - n.dir else expanded + n.dir },
                                    )
                                }
                                item {
                                    TextButton(onClick = onAddFolder, modifier = Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                                        Icon(Icons.Filled.Add, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.add_folder), style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                    }

                    // ---- right: songs (and subfolders) of the open folder, or search results ----
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Row(Modifier.padding(start = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                KindFilter.ALL to R.string.filter_all,
                                KindFilter.SONGS to R.string.filter_songs,
                                KindFilter.NEGATIVES to R.string.filter_negatives,
                            ).forEach { (f, label) ->
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { onFilter(f) },
                                    label = { Text(stringResource(label), style = MaterialTheme.typography.titleMedium) },
                                    leadingIcon = if (filter == f) ({ Icon(Icons.Filled.CheckCircle, null) }) else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.heightIn(min = TOUCH),
                                )
                            }
                        }
                        Text(
                            if (searching) stringResource(R.string.search_results, songs.size)
                            else if (dir == Roots.HOME) stringResource(R.string.library_title)
                            else NavTree.crumbs(dir, roots).joinToString("  ›  ") { it.name },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                        )
                        if (entries.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(if (searching) R.string.no_results else R.string.empty_folder), style = MaterialTheme.typography.headlineSmall)
                            }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = (if (nowPlaying.path != null) 112.dp else 16.dp) + (if (wide || short) 0.dp else 76.dp)),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(entries, key = { e -> if (e is Entry.Folder) "d:" + e.dir.path else "s:" + (e as Entry.Song).track.file.path }) { e ->
                                    when (e) {
                                        is Entry.Folder -> FolderRow(e, enabled = !selecting) { open(e.dir) }
                                        is Entry.Song -> {
                                            val t = e.track
                                            val isSel = t in selected
                                            SongRow(
                                                t, isSel, playing = nowPlaying.path == t.file.path,
                                                negative = Kinds.of(t, marks) == Kind.NEGATIVE,
                                                showFolder = searching,
                                                onClick = {
                                                    if (selecting) selected = if (isSel) selected - t else selected + t
                                                    else onPlay(songs, songs.indexOf(t))
                                                },
                                                onLongClick = { selected = selected + t },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!wide && !short && !selecting) {
                ExtendedFloatingActionButton(
                    onClick = onNegative,
                    icon = { Icon(Icons.Filled.MicOff, null) },
                    text = { Text(stringResource(R.string.create_negative), style = MaterialTheme.typography.titleMedium) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = if (nowPlaying.path != null) 112.dp else 16.dp).heightIn(min = 60.dp),
                )
            }
            if (nowPlaying.path != null) {
                MiniPlayer(nowPlaying, onOpenPlayer, onToggle, Modifier.align(Alignment.BottomCenter).padding(16.dp))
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
private fun sortLabel(s: Sort) = when (s) {
    Sort.AZ -> R.string.sort_az
    Sort.ZA -> R.string.sort_za
    Sort.NEWEST -> R.string.sort_newest
    Sort.OLDEST -> R.string.sort_oldest
}

@Composable
private fun TreeRow(n: NavTree.Node, current: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val bg = if (current) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).heightIn(min = 72.dp)
            .clickable(onClick = onOpen).padding(start = (12 + 20 * n.depth).dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (n.expanded) Icons.Filled.FolderOpen else Icons.Filled.Folder, null, Modifier.size(28.dp), tint = if (current) fg else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(n.label, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.songs, n.count, n.count), style = MaterialTheme.typography.bodyLarge, color = fg)
        }
        if (n.expandable) {
            IconButton(onClick = onToggle, modifier = Modifier.size(TOUCH)) {
                Icon(
                    if (n.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    stringResource(if (n.expanded) R.string.collapse else R.string.expand),
                    tint = fg,
                )
            }
        }
    }
}

@Composable
private fun FolderRow(e: Entry.Folder, enabled: Boolean, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).heightIn(min = 72.dp).clickable(enabled = enabled, onClick = onOpen).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Folder, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(e.label, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.songs, e.trackCount, e.trackCount), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRow(t: Track, selected: Boolean, playing: Boolean, negative: Boolean, showFolder: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val palette = LocalPalette.current
    val hasLyrics = remember(t.file) {
        val base = t.file.nameWithoutExtension
        File(t.file.parentFile, "$base.lrc").exists() || File(t.file.parentFile, "$base.txt").exists()
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .heightIn(min = 80.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF9A2554), Color(palette.accent)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when { selected -> Icons.Filled.CheckCircle; playing -> Icons.Filled.GraphicEq; else -> Icons.Filled.MusicNote },
                null, Modifier.size(30.dp), tint = Color.White,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(t.artist ?: stringResource(R.string.unknown_artist), if (showFolder) t.file.parentFile?.name else null).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (negative) {
            Text(
                stringResource(R.string.negative_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        if (hasLyrics) {
            Text(
                stringResource(R.string.lyrics_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(formatTime(t.durationMs), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun MiniPlayer(now: NowPlaying, onOpen: () -> Unit, onToggle: () -> Unit, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.widthIn(max = 720.dp).fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 80.dp).clickable(onClick = onOpen).padding(start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF9A2554), Color(0xFFFF6F4B)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.MusicNote, null, Modifier.size(30.dp), tint = Color.White) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(now.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                now.artist?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(64.dp)) {
                Icon(
                    if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (now.playing) R.string.pause else R.string.play),
                    Modifier.size(40.dp),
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
    pickLabel: Int = R.string.root_use,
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
        confirmButton = { TextButton(enabled = at != Roots.HOME, onClick = { if (confirmText) confirm = true else onPick(at) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(if (confirmText) R.string.move_here else pickLabel)) } },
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
