package ro.cristiancasapu.karaoke.ui

import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.AnimatedVisibility
import ro.cristiancasapu.karaoke.lyrics.ApiVersion
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material.icons.automirrored.filled.List

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.LocalPalette

sealed interface LyricsUi {
    data object Loading : LyricsUi
    data object NoServer : LyricsUi
    data class Message(val text: String) : LyricsUi
    data class Shown(val lyrics: Lyrics, val edited: Boolean) : LyricsUi
    /** Several versions were found (owner, 2026-12-06): previewed, one is saved. [back] is shown on "Renunță". */
    data class Versions(val versions: List<ApiVersion>, val back: LyricsUi?) : LyricsUi
    /** Nothing found, not even by the AI: the best artist and title we have, to search by hand. */
    data class Suggest(val guess: TitleGuess) : LyricsUi
}

/** The lyrics buttons go away after this long without a touch, so the verses have the screen; a touch brings them back. */
const val LYRICS_CONTROLS_HIDE_MS = 6_000L

/** Right side of the player: all verses, one per line, scrolled by hand; karaoke mode is optional. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricsPanel(
    state: LyricsUi,
    fontSp: Int,
    karaoke: Boolean,
    currentIndex: Int,
    onFontChange: (Int) -> Unit,
    onKaraokeChange: (Boolean) -> Unit,
    onSearchAgain: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    manualGuess: () -> TitleGuess = { TitleGuess(null, "") },
    onManualSearch: (String?, String) -> Unit = { _, _ -> },
    versions: VersionActions = VersionActions(),
) {
    var preview by remember { mutableStateOf<ApiVersion?>(null) }
    var pendingChoice by remember { mutableStateOf<ApiVersion?>(null) }
    val replacesEdited = ((state as? LyricsUi.Versions)?.back as? LyricsUi.Shown)?.edited == true
    var confirmRefresh by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf<TitleGuess?>(null) }
    var pendingManual by remember { mutableStateOf<TitleGuess?>(null) }
    val edited = (state as? LyricsUi.Shown)?.edited == true
    // The buttons step aside while the verses are read and come back on any touch. Only over shown lyrics: when the
    // lyrics were not found, or a list or a dialog is open, the buttons are the way on.
    var touches by remember { mutableIntStateOf(0) }
    var controlsUp by remember { mutableStateOf(true) }
    val dialogOpen = preview != null || pendingChoice != null || confirmRefresh || manual != null || pendingManual != null
    val canHide = state is LyricsUi.Shown && !dialogOpen
    LaunchedEffect(touches, canHide) {
        controlsUp = true
        if (canHide) {
            delay(LYRICS_CONTROLS_HIDE_MS)
            controlsUp = false
        }
    }
    BoxWithConstraints(
        modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    // Initial pass: see the touch without taking it from the button or the verses under it.
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (e.type == PointerEventType.Press) touches++
                }
            }
        },
    ) {
    val short = maxHeight < 440.dp
    Column(Modifier.fillMaxSize()) {
        // Text size and karaoke only matter while lyrics are shown; the versions list needs the room.
        AnimatedVisibility(controlsUp && state !is LyricsUi.Versions && state !is LyricsUi.Suggest) { Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalIconButton(
                onClick = { onFontChange((fontSp - Prefs.FONT_STEP).coerceAtLeast(Prefs.FONT_MIN)) },
                enabled = fontSp > Prefs.FONT_MIN,
                modifier = Modifier.size(56.dp),
            ) { Icon(Icons.Filled.TextDecrease, stringResource(R.string.text_smaller), Modifier.size(32.dp)) }
            FilledTonalIconButton(
                onClick = { onFontChange((fontSp + Prefs.FONT_STEP).coerceAtMost(Prefs.FONT_MAX)) },
                enabled = fontSp < Prefs.FONT_MAX,
                modifier = Modifier.size(56.dp),
            ) { Icon(Icons.Filled.TextIncrease, stringResource(R.string.text_bigger), Modifier.size(32.dp)) }
            Spacer(Modifier.weight(1f))
            if (state is LyricsUi.Shown && state.lyrics.synced) {
                Text(stringResource(R.string.karaoke_mode), style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = karaoke,
                    onCheckedChange = onKaraokeChange,
                    modifier = Modifier.testTag("karaoke").semantics { contentDescription = "karaoke" },
                )
            }
        } }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                LyricsUi.Loading -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.lyrics_loading), style = MaterialTheme.typography.titleLarge)
                }
                LyricsUi.NoServer -> Info(stringResource(R.string.lyrics_no_server))
                is LyricsUi.Message -> Info(state.text)
                is LyricsUi.Shown -> Verses(state.lyrics, fontSp, karaoke && state.lyrics.synced, currentIndex, onFontChange)
                is LyricsUi.Versions -> VersionsList(state.versions) { preview = it }
                is LyricsUi.Suggest -> Suggestion(
                    state.guess,
                    onSearch = { versions.search(state.guess) },
                    onFix = { manual = state.guess },
                )
            }
        }
        if (state is LyricsUi.Shown && state.lyrics.diacriticsRestored) {
            Text(
                stringResource(R.string.diacritics_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        // Wrap to a second line on narrow screens instead of squeezing a button into a tall sliver; on a short
        // panel (phone held sideways) one line that scrolls sideways, so the lyrics keep their room.
        val actions: @Composable () -> Unit = {
            if (state is LyricsUi.Versions) {
                OutlinedButton(onClick = versions.close, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.cancel))
                }
            }
            if (state !is LyricsUi.Loading && state !is LyricsUi.Versions && state !is LyricsUi.Suggest) {
                OutlinedButton(
                    onClick = { if (edited) confirmRefresh = true else onSearchAgain() },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_search_again))
                }
            }
            if (state is LyricsUi.Shown) {
                OutlinedButton(onClick = { versions.search(null) }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Icon(Icons.AutoMirrored.Filled.List, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_other_versions))
                }
            }
            if (state !is LyricsUi.Loading && state !is LyricsUi.Suggest) {
                OutlinedButton(onClick = { manual = manualGuess() }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_search_manual))
                }
            }
            if (state is LyricsUi.Shown) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Edit, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_edit))
                }
            }
        }
        AnimatedVisibility(controlsUp) {
            if (short) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { actions() }
            } else {
                FlowRow(
                    Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { actions() }
            }
        }
    }
    }
    if (confirmRefresh) {
        AlertDialog(
            onDismissRequest = { confirmRefresh = false },
            title = { Text(stringResource(R.string.refresh_edited_title)) },
            text = { Text(stringResource(R.string.refresh_edited_body)) },
            confirmButton = { TextButton({ confirmRefresh = false; onSearchAgain() }) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton({ confirmRefresh = false }) { Text(stringResource(R.string.keep)) } },
        )
    }
    manual?.let { g ->
        ManualSearchDialog(g, onDismiss = { manual = null }) { found ->
            manual = null
            onManualSearch(found.artist, found.title) // nothing is replaced until a version is chosen
        }
    }
    preview?.let { v ->
        VersionDialog(v, onDismiss = { preview = null }) {
            preview = null
            if (replacesEdited) pendingChoice = v else versions.choose(v)
        }
    }
    pendingChoice?.let { v ->
        AlertDialog(
            onDismissRequest = { pendingChoice = null },
            title = { Text(stringResource(R.string.refresh_edited_title)) },
            text = { Text(stringResource(R.string.refresh_edited_body)) },
            confirmButton = { TextButton({ pendingChoice = null; versions.choose(v) }, Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton({ pendingChoice = null }, Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.keep)) } },
        )
    }
    pendingManual?.let { g ->
        AlertDialog(
            onDismissRequest = { pendingManual = null },
            title = { Text(stringResource(R.string.refresh_edited_title)) },
            text = { Text(stringResource(R.string.refresh_edited_body)) },
            confirmButton = { TextButton({ pendingManual = null; onManualSearch(g.artist, g.title) }, Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton({ pendingManual = null }, Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.keep)) } },
        )
    }
}

/** What the versions list can do; the view model provides it. [search] with null uses the song's own guess. */
data class VersionActions(
    val search: (TitleGuess?) -> Unit = {},
    val choose: (ApiVersion) -> Unit = {},
    val close: () -> Unit = {},
)

private fun sourceLabel(s: String) = when (s) {
    "lrclib" -> "LRCLIB"
    "versuri_org" -> "versuri.org"
    "versmuzica" -> "versmuzica.com"
    "versuri_ro" -> "versuri.ro"
    "ytmusic" -> "YouTube Music"
    else -> s
}

@Composable
private fun VersionsList(list: List<ApiVersion>, onOpen: (ApiVersion) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("versions").padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(8.dp)) {
                Text(
                    stringResource(R.string.versions_found, list.size),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.versions_hint), style = MaterialTheme.typography.bodyLarge)
            }
        }
        items(list, key = { it.id }) { v ->
            Surface(
                onClick = { onOpen(v) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        v.artist ?: stringResource(R.string.version_unknown_artist),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    val tags = listOfNotNull(
                        sourceLabel(v.lyrics.source),
                        stringResource(R.string.version_synced).takeIf { v.lyrics.synced },
                        stringResource(R.string.version_same_artist).takeIf { v.same_artist },
                    )
                    Text(tags.joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(v.preview, style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun VersionDialog(v: ApiVersion, onDismiss: () -> Unit, onSave: () -> Unit) {
    val text = if (v.lyrics.synced && v.lyrics.lines.isNotEmpty()) v.lyrics.lines.joinToString("\n") { it.text } else v.lyrics.text.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(listOfNotNull(v.artist, v.title).joinToString(" – ").ifEmpty { sourceLabel(v.lyrics.source) })
        },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, modifier = Modifier.heightIn(min = 56.dp).testTag("save-version")) {
                Text(stringResource(R.string.version_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.back)) } },
    )
}

@Composable
private fun Suggestion(guess: TitleGuess, onSearch: () -> Unit, onFix: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.suggest_title), style = MaterialTheme.typography.headlineSmall)
        if (guess.title.isNotBlank()) {
            Text(stringResource(R.string.suggest_maybe), style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(guess.artist, guess.title).joinToString(" – "),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onSearch, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Search, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.suggest_search), style = MaterialTheme.typography.titleMedium)
            }
        }
        OutlinedButton(onClick = onFix, modifier = Modifier.heightIn(min = 56.dp)) {
            Icon(Icons.Filled.Edit, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.suggest_fix), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** "Caută manual": the owner corrects the artist and the title, then the server is asked again. */
@Composable
private fun ManualSearchDialog(start: TitleGuess, onDismiss: () -> Unit, onSearch: (TitleGuess) -> Unit) {
    var artist by remember { mutableStateOf(start.artist.orEmpty()) }
    var title by remember { mutableStateOf(start.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lyrics_search_manual)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.lyrics_manual_hint), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    artist, { artist = it }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
                    label = { Text(stringResource(R.string.artist)) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    title, { title = it }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
                    label = { Text(stringResource(R.string.song_title)) }, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSearch(TitleGuess(artist.trim().ifEmpty { null }, title.trim())) },
                enabled = title.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.search)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Info(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Verses(lyrics: Lyrics, fontSp: Int, karaoke: Boolean, currentIndex: Int, onFontChange: (Int) -> Unit) {
    val lines = if (lyrics.synced) lyrics.lines.map { it.text } else lyrics.text.split("\n")
    val list = rememberLazyListState()
    val palette = LocalPalette.current
    val font by rememberUpdatedState(fontSp)
    var zoom by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(karaoke, currentIndex) {
        if (karaoke && currentIndex >= 0) list.animateScrollToItem((currentIndex - 2).coerceAtLeast(0))
    }
    LazyColumn(
        state = list,
        modifier = Modifier
            .fillMaxSize()
            .testTag("verses")
            .pointerInput(Unit) {
                detectTransformGestures { _, _, z, _ ->
                    zoom *= z
                    if (zoom > 1.15f) {
                        onFontChange((font + Prefs.FONT_STEP).coerceAtMost(Prefs.FONT_MAX)); zoom = 1f
                    } else if (zoom < 0.87f) {
                        onFontChange((font - Prefs.FONT_STEP).coerceAtLeast(Prefs.FONT_MIN)); zoom = 1f
                    }
                }
            },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        itemsIndexed(lines) { i, line ->
            if (line.isBlank()) {
                Spacer(Modifier.height((fontSp * 0.6f).dp))
            } else {
                val current = karaoke && i == currentIndex
                val dim = karaoke && currentIndex >= 0 && !current
                val underline = Color(palette.karaokeLineBg)
                OneLine(
                    text = line,
                    fontSp = if (current) (fontSp * 1.15f).toInt() else fontSp,
                    // Other lines are dimmed, but stay above 7:1 on the dark stage (ThemeContrastTest).
                    color = when {
                        current -> Color(palette.karaokeLine)
                        dim -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    bold = current,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .then(
                            if (current) Modifier.drawBehind {
                                val h = 5.dp.toPx()
                                drawRoundRect(underline, topLeft = Offset(0f, size.height - h), size = Size(size.width * 0.6f, h), cornerRadius = CornerRadius(h / 2))
                            } else Modifier,
                        )
                        .padding(bottom = if (current) 10.dp else 0.dp),
                )
            }
        }
    }
}

/** One verse on one line: shrinks down to 70% when too long, then ends with "…". */
@Composable
private fun OneLine(text: String, fontSp: Int, color: Color, bold: Boolean, modifier: Modifier) {
    var scale by remember(text, fontSp) { mutableFloatStateOf(1f) }
    Text(
        text = text,
        color = color,
        fontSize = (fontSp * scale).sp,
        lineHeight = (fontSp * scale * 1.25f).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { r -> if (r.hasVisualOverflow && scale > 0.71f) scale -= 0.05f },
        modifier = modifier,
    )
}
