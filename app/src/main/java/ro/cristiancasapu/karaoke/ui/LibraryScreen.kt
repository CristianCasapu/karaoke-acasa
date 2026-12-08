package ro.cristiancasapu.karaoke.ui

import ro.cristiancasapu.karaoke.ui.activity.line
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.ExperimentalLayoutApi



import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.filled.Favorite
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
    /** Changes when lyrics were saved while the list is on screen: the rows look for their lyrics again. */
    lyricsKey: Int = 0,
    onNegative: () -> Unit = {},
    onAddFolder: () -> Unit = {},
    onDirChange: (File) -> Unit = {},
    filter: KindFilter = KindFilter.ALL,
    onFilter: (KindFilter) -> Unit = {},
    marks: Map<String, Kind> = emptyMap(),
    onSetKind: (List<Track>, Kind) -> Unit = { _, _ -> },
    onOrganize: () -> Unit = {},
    onStop: () -> Unit = {},
    running: List<ro.cristiancasapu.karaoke.ui.activity.Task> = emptyList(),
    onActivity: () -> Unit = {},
    ratings: Map<String, Int> = emptyMap(),
    /** #54, D-0009: the songs whose lyrics wait for a choice ("alege versurile"), by path. */
    chooseLyrics: Set<String> = emptySet(),
    onRate: (List<Track>, Int?) -> Unit = { _, _ -> },
    /** The folder shown last (back from the player, the settings): reopened if it is still one of the music folders. */
    startDir: File? = null,
    /** #44/#45 (owner, 2026-12-07): to the trash (Android's, or the "Coș" folder), never away for good. */
    onDelete: (List<Track>) -> Unit = {},
    /** #45: the details and the lyrics of every selected song, one after the other. */
    onFindAll: (List<Track>) -> Unit = {},
    /** #44: the lyrics of one song, searched again without opening the player. */
    onLyricsAgain: (Track) -> Unit = {},
    /** Owner, 2026-12-08: the karaoke switch and the two "Trimite…" rows of a song's menu. */
    karaoke: Boolean = false,
    onKaraoke: (Boolean) -> Unit = {},
    onShareLyrics: (Track) -> Unit = {},
    onShareAudio: (Track) -> Unit = {},
    /** "Scrie versurile", on a song with no lyrics next to it. */
    onWriteLyrics: (Track) -> Unit = {},
    /** #49: "Caută informațiile" from a song's Detalii. */
    onSearchInfo: (Track, ro.cristiancasapu.karaoke.lyrics.TitleGuess) -> Unit = { _, _ -> },
    /** #44 "Detalii": what the server found about the song (album, year), if anything. */
    infoOf: (String) -> ro.cristiancasapu.karaoke.meta.SongInfo? = { null },
    /** #54 "Detalii": who wrote the song (the file's own tag first), asked when the window opens. */
    creditsOf: suspend (String) -> ro.cristiancasapu.karaoke.meta.ShownCredits? = { null },
) {
    // Opens where it was, else on the first music folder, so songs are visible right away (the tree shows the others).
    val startRoot = startDir?.let { s -> roots.firstOrNull { s == it || s.path.startsWith(it.path + File.separator) } }
    // A folder deleted or emptied since (or a „Muzică favorită” with no ratings left) is not reopened (plan reparații B5).
    // A folder still on disk, or favourites still in the ratings, are: the list may be empty only for now (the library
    // still loading, or the filter showing the other kind) (final review #15).
    val start = remember(startDir) {
        startDir?.takeIf { it == Roots.FAVORITES || startRoot != null }?.takeIf {
            it in roots || entriesOf(it, sort, "").isNotEmpty() ||
                (if (it == Roots.FAVORITES) ratings.values.any { s -> s >= ro.cristiancasapu.karaoke.library.Stars.FAVORITE_MIN } else it.isDirectory)
        }
    }
    var dir by remember(root) { mutableStateOf(start ?: if (root == Roots.HOME) roots.firstOrNull() ?: root else root) }
    var expanded by remember(root) { mutableStateOf((listOfNotNull(startRoot) + roots.take(1)).toSet()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<Track>()) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Track?>(null) }
    var moving by remember { mutableStateOf(false) }
    var rating by remember { mutableStateOf(false) }
    // A song's own ⋮ acts on that song only, without entering the selection (#44).
    var single by remember { mutableStateOf<Track?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<Track?>(null) }
    val chosen = single?.let { listOf(it) } ?: selected.toList()
    var message by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(dir) { onDirChange(dir) }
    // A selection made under another filter could include songs that are no longer shown.
    LaunchedEffect(filter) { selected = emptySet() }
    val searching = query.isNotBlank()
    val entries = remember(dir, sort, query, refreshKey, tick, filter, marks, ratings) {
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


    val ui = LocalUiSize.current
    var searchOpen by remember { mutableStateOf(false) }
    val showSearch = searchOpen || searching

    val SearchField: @Composable (Modifier) -> Unit = { m ->
        val focus = remember { FocusRequester() }
        LaunchedEffect(searchOpen) { if (searchOpen && !searching) runCatching { focus.requestFocus() } }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_all), style = MaterialTheme.typography.titleMedium, maxLines = 1) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                TouchIconButton(Icons.Filled.Clear, stringResource(R.string.cancel), { query = ""; searchOpen = false })
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            textStyle = MaterialTheme.typography.titleMedium,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = m.heightIn(min = TOUCH).focusRequester(focus).aboveKeyboard(),
        )
    }
    // "Arată" (the kind filter) and "Ordonează" (the sort) share one button: the list keeps the room of a chip row.
    val ShowSortButton: @Composable () -> Unit = {
        Box {
            TouchIconButton(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.show_and_sort), { sortMenu = true })
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                MenuHeader(stringResource(R.string.show_title))
                listOf(
                    KindFilter.ALL to R.string.filter_all,
                    KindFilter.SONGS to R.string.filter_songs,
                    KindFilter.NEGATIVES to R.string.filter_negatives,
                ).forEach { (f, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label), style = MaterialTheme.typography.titleMedium) },
                        onClick = { onFilter(f); sortMenu = false },
                        leadingIcon = { if (f == filter) Icon(Icons.Filled.CheckCircle, null) },
                        modifier = Modifier.heightIn(min = TOUCH),
                    )
                }
                HorizontalDivider()
                MenuHeader(stringResource(R.string.sort_title))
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
    val activityLabel = running.firstOrNull()?.let { stringResource(R.string.activity_menu) + " · " + it.line() }
    val MoreMenu: @Composable (Boolean, Boolean) -> Unit = { activityHere, filterHere ->
        Box {
            TouchIconButton(Icons.Filled.MoreVert, stringResource(R.string.menu), { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (activityHere && activityLabel != null) {
                    DropdownMenuItem({ Text(activityLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }, { menu = false; onActivity() }, leadingIcon = { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }, modifier = Modifier.heightIn(min = TOUCH))
                    HorizontalDivider()
                }
                if (filterHere && filter != KindFilter.ALL) {
                    val now = stringResource(if (filter == KindFilter.SONGS) R.string.filter_songs else R.string.filter_negatives)
                    DropdownMenuItem({ Text(stringResource(R.string.filter_show_all, now)) }, { menu = false; onFilter(KindFilter.ALL) }, leadingIcon = { Icon(Icons.Filled.Clear, null) }, modifier = Modifier.heightIn(min = TOUCH))
                    HorizontalDivider()
                }
                DropdownMenuItem({ Text(stringResource(R.string.create_negative)) }, { menu = false; onNegative() }, leadingIcon = { Icon(Icons.Filled.MicOff, null) }, modifier = Modifier.heightIn(min = TOUCH))
                DropdownMenuItem({ Text(stringResource(R.string.organize_title)) }, { menu = false; onOrganize() }, leadingIcon = { Icon(Icons.Filled.AutoFixHigh, null) }, modifier = Modifier.heightIn(min = TOUCH))
                if (dir != Roots.HOME && dir != Roots.FAVORITES) DropdownMenuItem({ Text(stringResource(R.string.new_folder)) }, { menu = false; newFolder = true }, leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) }, modifier = Modifier.heightIn(min = TOUCH))
                DropdownMenuItem({ Text(stringResource(R.string.settings)) }, { menu = false; onSettings() }, leadingIcon = { Icon(Icons.Filled.Settings, null) }, modifier = Modifier.heightIn(min = TOUCH))
                DropdownMenuItem({ Text(stringResource(R.string.about)) }, { menu = false; onAbout() }, leadingIcon = { Icon(Icons.Filled.Info, null) }, modifier = Modifier.heightIn(min = TOUCH))
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // The keyboard does not count when choosing the layout (visual test 2026-12-07): with it open the window is
        // under 480 dp high, the tablet layout flipped to the phone one while typing and the results disappeared.
        // It only shortens the column below, so the list ends above the keyboard.
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))) {
            // The folder navigator needs both width and height: a phone held sideways is wide but too short for it.
            val wide = maxWidth >= 720.dp && maxHeight >= 480.dp
            // Sideways the window is short: what plays sits in the top row, not in a second bar.
            val sideways = maxWidth > maxHeight
            val pad = if (maxWidth >= 600.dp) 24.dp else 16.dp
            val playingNow = nowPlaying.path != null
            // The top row never squeezes its buttons under 56 dp (final review #2): what does not fit after the title,
            // search, show/sort and ⋮ moves out, in this order: the activity spinner and the filter tag into ⋮,
            // the now-playing pill down to the bottom bar.
            val btnW = maxOf(TOUCH, ui.button) + 4.dp
            val back = !wide && dir != root
            var room = maxWidth - (pad - 8.dp) * 2 - TOP_ROW_TITLE_MIN - btnW * (3 + if (back) 1 else 0)
            val activityInMenu = activityLabel != null && room < btnW
            if (activityLabel != null && !activityInMenu) room -= btnW
            val tagW = filterTagWidth(filter)
            val filterInMenu = filter != KindFilter.ALL && room < tagW
            if (filter != KindFilter.ALL && !filterInMenu) room -= tagW
            val pillOnTop = sideways && playingNow && room >= NOW_PILL_MIN
            Column(Modifier.fillMaxSize().imePadding()) {
                // ---- selecting: the actions wrap onto more rows, all in sight (emulator 2026-12-07: a sideways
                // scroll hid them on a phone, and took the ✕ away with it) ----
                if (selecting) {
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.fillMaxWidth().testTag("top-row").heightIn(min = TOUCH).padding(horizontal = pad - 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TouchIconButton(Icons.Filled.Clear, stringResource(R.string.cancel), { selected = emptySet() })
                        Text(pluralStringResource(R.plurals.selected, selected.size, selected.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp))
                        if (selected.size < songs.size) {
                            FilledTonalButton(onClick = { selected = songs.toSet() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.select_all), fontSize = ui.label) }
                        }
                        FilledTonalButton(onClick = { moving = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.move_to), fontSize = ui.label) }
                        FilledTonalButton(onClick = { rating = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.stars_menu), fontSize = ui.label) }
                        val allNeg = selected.all { Kinds.of(it, marks) == Kind.NEGATIVE }
                        FilledTonalButton(
                            onClick = { onSetKind(selected.toList(), if (allNeg) Kind.SONG else Kind.NEGATIVE); selected = emptySet() },
                            modifier = Modifier.heightIn(min = TOUCH),
                        ) { Text(stringResource(if (allNeg) R.string.mark_song else R.string.mark_negative), fontSize = ui.label) }
                        if (selected.size == 1) {
                            FilledTonalButton(onClick = { renaming = selected.first() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.rename), fontSize = ui.label) }
                        }
                        FilledTonalButton(onClick = { deleting = true }, enabled = selected.none { it.file.path == nowPlaying.path }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.delete_menu), fontSize = ui.label) }
                        FilledTonalButton(onClick = { onFindAll(selected.toList()); selected = emptySet() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.find_all), fontSize = ui.label) }
                    }
                } else {
                // ---- one row on top: where you are, then search, show/sort, menu (spec 5.2) ----
                Row(
                    Modifier.fillMaxWidth().testTag("top-row").heightIn(min = TOUCH).padding(horizontal = pad - 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    run {
                        if (showSearch) {
                            SearchField(Modifier.weight(1f))
                        } else {
                            if (!wide && dir != root) TouchIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), { dir = Roots.up(dir, roots) })
                            Text(
                                when {
                                    dir == Roots.FAVORITES -> stringResource(R.string.favorites_folder)
                                    dir == Roots.HOME || dir == root -> stringResource(R.string.library_title)
                                    wide -> NavTree.crumbs(dir, roots).joinToString("  ›  ") { it.name }
                                    else -> dir.name
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                            if (filter != KindFilter.ALL && !filterInMenu) FilterTag(filter) { onFilter(KindFilter.ALL) }
                            TouchIconButton(Icons.Filled.Search, stringResource(R.string.search), { searchOpen = true })
                        }
                        if (activityLabel != null && !activityInMenu) ActivityIndicator(activityLabel, onActivity)
                        ShowSortButton()
                        if (pillOnTop) NowPill(nowPlaying, onOpenPlayer, onToggle, onStop, Modifier.widthIn(max = 300.dp))
                        MoreMenu(activityInMenu, filterInMenu)
                    }
                }
                }

                Row(
                    Modifier.weight(1f).fillMaxWidth().testTag("library-list").padding(horizontal = pad),
                    horizontalArrangement = Arrangement.spacedBy(ui.gap),
                ) {
                    // ---- left: folder tree (tablet) ----
                    if (wide) {
                        val top = remember(roots, refreshKey, tick, filter, marks, ratings) { entriesOf(Roots.HOME, Sort.AZ, "").filterIsInstance<Entry.Folder>() }
                        val nodes = remember(top, expanded, refreshKey, tick, filter, marks, ratings) {
                            NavTree.visible(top, expanded) { d -> entriesOf(d, Sort.AZ, "").filterIsInstance<Entry.Folder>().filter { it.dir != Roots.FAVORITES } }
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.32f).fillMaxHeight().padding(bottom = 12.dp),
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
                                        Text(stringResource(R.string.add_folder), fontSize = ui.label)
                                    }
                                }
                            }
                        }
                    }

                    // ---- songs (and subfolders) of the open folder, or search results ----
                    if (entries.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(stringResource(if (searching) R.string.no_results else R.string.empty_folder), style = MaterialTheme.typography.titleLarge)
                        }
                    } else {
                        LazyColumn(
                            Modifier.weight(1f).fillMaxHeight(),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (searching) item {
                                Text(
                                    pluralStringResource(R.plurals.search_results, songs.size, songs.size),
                                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                                )
                            }
                            items(entries, key = { e -> if (e is Entry.Folder) "d:" + e.dir.path else "s:" + (e as Entry.Song).track.file.path }) { e ->
                                when (e) {
                                    is Entry.Folder -> FolderRow(e, enabled = !selecting) { open(e.dir) }
                                    is Entry.Song -> {
                                        val t = e.track
                                        val isSel = t in selected
                                        SongRow(
                                            t, isSel, playing = nowPlaying.path == t.file.path, sounding = nowPlaying.path == t.file.path && nowPlaying.playing,
                                            negative = Kinds.of(t, marks) == Kind.NEGATIVE,
                                            showFolder = searching || dir == Roots.FAVORITES,
                                            favorite = (ratings[t.file.path] ?: 0) >= ro.cristiancasapu.karaoke.library.Stars.FAVORITE_MIN,
                                            chooseLyrics = t.file.path in chooseLyrics, lyricsKey = lyricsKey,
                                            onClick = {
                                                if (selecting) selected = if (isSel) selected - t else selected + t
                                                else onPlay(songs, songs.indexOf(t))
                                            },
                                            onLongClick = { selected = selected + t },
                                            menu = if (selecting) null else { {
                                                val neg = Kinds.of(t, marks) == Kind.NEGATIVE
                                                SongMenuButton(t, neg, playing = nowPlaying.path == t.file.path, karaoke = karaoke, onKaraoke = onKaraoke) { a ->
                                                    when (a) {
                                                        SongAction.MOVE -> { single = t; moving = true }
                                                        SongAction.STARS -> { single = t; rating = true }
                                                        SongAction.KIND -> onSetKind(listOf(t), if (neg) Kind.SONG else Kind.NEGATIVE)
                                                        SongAction.RENAME -> renaming = t
                                                        SongAction.DELETE -> { single = t; deleting = true }
                                                        SongAction.SELECT -> selected = setOf(t)
                                                        SongAction.LYRICS -> onLyricsAgain(t)
                                                        SongAction.DETAILS -> details = t
                                                        SongAction.SHARE_LYRICS -> onShareLyrics(t)
                                                        SongAction.SHARE_AUDIO -> onShareAudio(t)
                                                        SongAction.WRITE_LYRICS -> onWriteLyrics(t)
                                                    }
                                                }
                                            } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // ---- what plays, docked at the bottom (upright): the list ends above it, nothing covers a row ----
                if (playingNow && !pillOnTop) NowBar(nowPlaying, onOpenPlayer, onToggle, onStop, pad)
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
    if (rating && chosen.isNotEmpty()) {
        val title = if (chosen.size == 1) starsTitle(chosen[0].label)
        else pluralStringResource(R.plurals.stars_title_many, chosen.size, chosen.size)
        // The current rating only when all the chosen songs share it.
        val initial = chosen.map { ratings[it.file.path] }.distinct().singleOrNull()
        StarsDialog(title, initial, onSave = { s -> onRate(chosen, s); selected = emptySet(); single = null; rating = false }, onDismiss = { rating = false; single = null })
    }
    if (moving) {
        // The same numbers as the library shows (emulator 2026-12-07: a disk count disagreed with them).
        val countOf: (File) -> Int? = { d ->
            val parent = if (d in roots) root else d.parentFile
            parent?.let { p -> entriesOf(p, sort, "").filterIsInstance<Entry.Folder>().firstOrNull { it.dir == d }?.trackCount }
        }
        FolderPicker(root, chosen.size, roots = roots, countOf = countOf, onCreateFolder = onCreateFolder, onDismiss = { moving = false; single = null }, onPick = { dest ->
            moving = false
            message = onMove(chosen, dest)
            selected = emptySet()
            single = null
            tick++
        })
    }
    if (deleting && chosen.isNotEmpty()) {
        val doomed = chosen
        TrashConfirmDialog(doomed.size, onDismiss = { deleting = false; single = null }) { onDelete(doomed); selected = emptySet(); tick++ }
    }
    details?.let { t ->
        var credits by remember(t.file.path) { mutableStateOf<ro.cristiancasapu.karaoke.meta.ShownCredits?>(null) }
        androidx.compose.runtime.LaunchedEffect(t.file.path) { credits = creditsOf(t.file.path) }
        SongDetailsDialog(t, infoOf(t.file.path), onDismiss = { details = null }, onSearchInfo = { g -> onSearchInfo(t, g) }, credits = credits)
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

/** A folder's name; the virtual „Muzică favorită” has its own. */
@Composable
private fun folderLabel(dir: File, label: String): String =
    if (dir == Roots.FAVORITES) stringResource(R.string.favorites_folder) else label

@Composable
private fun TreeRow(n: NavTree.Node, current: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val bg = if (current) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val ui = LocalUiSize.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).heightIn(min = ui.row)
            .clickable(onClick = onOpen).padding(start = (12 + 20 * n.depth).dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when { n.dir == Roots.FAVORITES -> Icons.Filled.Favorite; n.expanded -> Icons.Filled.FolderOpen; else -> Icons.Filled.Folder },
            null, Modifier.size(ui.icon), tint = if (current) fg else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(folderLabel(n.dir, n.label), fontSize = ui.listTitle, lineHeight = ui.listTitle * 1.25f, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.songs, n.count, n.count), fontSize = ui.label, lineHeight = ui.label * 1.3f, color = fg)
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
    val ui = LocalUiSize.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).heightIn(min = ui.row).clickable(enabled = enabled, onClick = onOpen).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(ui.button).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(if (e.dir == Roots.FAVORITES) Icons.Filled.Favorite else Icons.Filled.Folder, null, Modifier.size(ui.icon), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(folderLabel(e.dir, e.label), fontSize = ui.listTitle, lineHeight = ui.listTitle * 1.25f, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.songs, e.trackCount, e.trackCount), fontSize = ui.label, lineHeight = ui.label * 1.3f, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRow(t: Track, selected: Boolean, playing: Boolean, sounding: Boolean, negative: Boolean, showFolder: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, favorite: Boolean = false, chooseLyrics: Boolean = false, lyricsKey: Int = 0, menu: (@Composable () -> Unit)? = null) {
    val palette = LocalPalette.current
    val ui = LocalUiSize.current
    val hasLyrics = remember(t.file, lyricsKey) {
        val base = t.file.nameWithoutExtension
        File(t.file.parentFile, "$base.lrc").exists() || File(t.file.parentFile, "$base.txt").exists()
    }
    // The marks and the time: beside the title on a tablet, under it on a phone (emulator 2026-12-07: with ⋮ the
    // title shrank to a few letters).
    val extras: @Composable (Dp) -> Unit = { badgePad ->
        if (favorite) {
            Icon(Icons.Filled.Favorite, stringResource(R.string.favorite_mark), Modifier.size(ui.label.value.dp + 8.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
        }
        if (negative) {
            Text(
                stringResource(R.string.negative_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = badgePad),
            )
            Spacer(Modifier.width(8.dp))
        }
        if (hasLyrics) {
            Text(
                stringResource(R.string.lyrics_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = badgePad),
            )
            Spacer(Modifier.width(16.dp))
        } else if (chooseLyrics) {
            // #54: several versions were found and none was sure: the song waits for the owner's choice.
            Text(
                stringResource(R.string.lyrics_choose_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = badgePad),
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(formatTime(t.durationMs), fontSize = ui.label, lineHeight = ui.label * 1.3f, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth < 560.dp
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                .heightIn(min = ui.row)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                t.file, Modifier.size(ui.button), 14.dp, ui.icon, maxPx = 168,
                // Visual test 2026-12-07: the waveform means "sounding now"; a paused or ended song keeps only its coloured title.
                overlay = when { selected -> Icons.Filled.CheckCircle; sounding -> Icons.Filled.GraphicEq; else -> null },
                overlayLabel = if (!selected && sounding) stringResource(R.string.now_sounding) else null,
                accent = Color(palette.accent),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.label,
                    fontSize = ui.listTitle, lineHeight = ui.listTitle * 1.25f, fontWeight = FontWeight.SemiBold,
                    color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                // On a phone the title keeps the whole width; the marks and the time share the artist's line.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        listOfNotNull(t.artist ?: stringResource(R.string.unknown_artist), if (showFolder) t.file.parentFile?.name else null).joinToString("  ·  "),
                        fontSize = ui.label, lineHeight = ui.label * 1.3f, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (narrow) { Spacer(Modifier.width(8.dp)); extras(2.dp) }
                }
            }
            if (!narrow) extras(6.dp)
            if (menu != null) menu() else Spacer(Modifier.width(8.dp))
        }
    }
}

/** "Se redă acum", docked at the bottom on an upright screen: cover, title and artist open the player; play/pause; Stop. */
@Composable
private fun NowBar(now: NowPlaying, onOpen: () -> Unit, onToggle: () -> Unit, onStop: () -> Unit, pad: Dp) {
    val ui = LocalUiSize.current
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().testTag("now-bar")) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ui.row).padding(start = pad - 4.dp, end = pad - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).heightIn(min = TOUCH).clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverArt(now.path?.let { File(it) }, Modifier.size(ui.button), 12.dp, ui.icon, maxPx = 168)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(now.title, fontSize = ui.listTitle, lineHeight = ui.listTitle * 1.25f, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    now.artist?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
            PlayStop(now, onToggle, onStop)
        }
    }
}

/** Sideways: what plays, as a pill in the top row. */
@Composable
private fun NowPill(now: NowPlaying, onOpen: () -> Unit, onToggle: () -> Unit, onStop: () -> Unit, modifier: Modifier) {
    val ui = LocalUiSize.current
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier.testTag("now-bar")) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Row(Modifier.weight(1f, fill = false).heightIn(min = TOUCH).clip(RoundedCornerShape(24.dp)).clickable(onClick = onOpen).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverArt(now.path?.let { File(it) }, Modifier.size(40.dp), 10.dp, ui.icon, maxPx = 120)
                Spacer(Modifier.width(8.dp))
                Text(now.title, fontSize = ui.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PlayStop(now, onToggle, onStop)
        }
    }
}

@Composable
private fun PlayStop(now: NowPlaying, onToggle: () -> Unit, onStop: () -> Unit) {
    TouchIconButton(
        if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
        stringResource(if (now.playing) R.string.pause else R.string.play), onToggle, filled = true,
    )
    TouchIconButton(Icons.Filled.Stop, stringResource(R.string.stop), onStop)
}

/** What the top row keeps for the title, the filter tag and the now-playing pill before moving them out. */
private val TOP_ROW_TITLE_MIN = 72.dp
private val NOW_PILL_MIN = 240.dp

/** The width [FilterTag] takes: its text measured, plus its paddings, the ✕ and the row's spacing. */
@Composable
private fun filterTagWidth(filter: KindFilter): Dp {
    if (filter == KindFilter.ALL) return 0.dp
    val label = stringResource(if (filter == KindFilter.SONGS) R.string.filter_songs else R.string.filter_negatives)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val px = measurer.measure(label, MaterialTheme.typography.labelLarge, maxLines = 1).size.width
    return with(androidx.compose.ui.platform.LocalDensity.current) { px.toDp() } + 4.dp + 12.dp + 8.dp + 4.dp + 18.dp + 4.dp + 4.dp
}

/** The active kind filter, in the top row: tapping it shows everything again (no extra row, spec 8.3). */
@Composable
private fun FilterTag(filter: KindFilter, onClear: () -> Unit) {
    val label = stringResource(if (filter == KindFilter.SONGS) R.string.filter_songs else R.string.filter_negatives)
    val clear = stringResource(R.string.filter_clear)
    Row(
        Modifier.testTag("filter-chip").heightIn(min = TOUCH).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClear)
            .semantics(mergeDescendants = true) { contentDescription = "$label, $clear" }.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.Clear, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

/** A spinner in the top row while something runs (spec 5.5); a touch opens the activity panel. */
@Composable
private fun ActivityIndicator(label: String, onOpen: () -> Unit) {
    val ui = LocalUiSize.current
    Box(
        Modifier.size(TOUCH).clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(Modifier.size(ui.icon), strokeWidth = 3.dp)
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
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
    /** The library's own count for a folder (its subfolders included); null: counted on disk (folders not in it). */
    countOf: (File) -> Int? = { null },
    /** #45: when given, "Dosar nou" creates a folder where the picker is and picks it (null: done, else the error). */
    onCreateFolder: ((File, String) -> String?)? = null,
) {
    var at by remember { mutableStateOf(root) }
    var naming by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val subdirs = remember(at) {
        if (at == Roots.HOME) roots else at.listFiles { f -> f.isDirectory && !f.isHidden }.orEmpty().sortedBy { it.name.lowercase() }
    }
    // Plan reparații D3: the songs right in each folder, so a folder of music never looks empty. Counted off the UI
    // thread (final review #6); the numbers appear when ready. The extension is checked before the disk is asked.
    fun songsIn(d: File) = d.listFiles { f -> ro.cristiancasapu.karaoke.library.AudioFiles.allowed(f) && f.isFile }?.size ?: 0
    var here by remember(at) { mutableStateOf(0) }
    var counts by remember(subdirs) { mutableStateOf(emptyMap<File, Int>()) }
    LaunchedEffect(at, subdirs) {
        // The library's numbers on the main thread (its listings are cached there); only the disk is asked off it.
        val libHere = if (at == Roots.HOME) 0 else countOf(at)
        val lib = subdirs.associateWith(countOf)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            (libHere ?: songsIn(at)) to lib.mapValues { (d, n) -> n ?: songsIn(d) }
        }.let { (h, c) -> here = h; counts = c }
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
                if (onCreateFolder != null && at != Roots.HOME) {
                    item {
                        OutlinedButton(onClick = { naming = true }, modifier = Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                            Icon(Icons.Filled.CreateNewFolder, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.new_folder))
                        }
                    }
                }
                if (here > 0) {
                    item {
                        Text(
                            stringResource(R.string.picker_here, pluralStringResource(R.plurals.songs, here, here)),
                            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                items(subdirs) { d ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TOUCH).clickable { at = d }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = MaterialTheme.typography.titleMedium)
                            val n = counts[d] ?: 0
                            if (n > 0) Text(pluralStringResource(R.plurals.songs, n, n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = at != Roots.HOME, onClick = { if (confirmText) confirm = true else onPick(at) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(if (confirmText) R.string.move_here else pickLabel)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
    )
    if (naming && onCreateFolder != null) {
        NameDialog(stringResource(R.string.new_folder), stringResource(R.string.folder_name), "", { naming = false }) { name ->
            onCreateFolder(at, name.trim()).also { err ->
                if (err == null) {
                    at = File(at, name.trim())
                    if (confirmText) confirm = true else onPick(at)
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(pluralStringResource(R.plurals.move_confirm, count, count, at.name)) },
            confirmButton = { TextButton(onClick = { confirm = false; onPick(at) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.move_here)) } },
            dismissButton = { TextButton(onClick = { confirm = false }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
