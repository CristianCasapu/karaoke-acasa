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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.lyrics.LyricRow
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.StanzaKind
import ro.cristiancasapu.karaoke.lyrics.Stanzas
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.LocalPalette

sealed interface LyricsUi {
    data object Loading : LyricsUi
    data object NoServer : LyricsUi
    data class Message(val text: String) : LyricsUi
    data class Shown(val lyrics: Lyrics, val edited: Boolean) : LyricsUi
    /**
     * Versions to choose from (#54): the window is on screen while [open]; [back] are the lyrics the song already
     * has, shown again on "Renunță". Without them the closed state keeps the versions, to open the window again.
     */
    data class Versions(val versions: List<ApiVersion>, val back: LyricsUi?, val open: Boolean = true) : LyricsUi
    /** Nothing found, not even by the AI: the best artist and title we have, to search by hand. */
    data class Suggest(val guess: TitleGuess) : LyricsUi
}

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
    dialogs: LyricsDialogs = rememberLyricsDialogs(),
    /** "Scrie versurile" (owner, 2026-12-08): opens the empty editor; null for a song without a file. */
    onWrite: (() -> Unit)? = null,
    /** #58: the search as the server tells it, shown while the panel is loading; null: the plain spinner. */
    work: ro.cristiancasapu.karaoke.progress.LiveWork? = null,
) {
    val choosing = state as? LyricsUi.Versions
    // Under the window stay the lyrics the song already has; without any, what was found waits here (#54).
    val under = choosing?.back ?: state
    var pendingManual by remember { mutableStateOf<TitleGuess?>(null) }
    val actions = lyricsActions(state, dialogs, onSearchAgain, onEdit, manualGuess, versions, onWrite)
    // Shown lyrics have the whole area: their actions, the text size and karaoke are in the player's ⋮ (spec 5.3).
    // When there are no lyrics to read, the buttons that lead on stay here, where the owner is looking.
    BoxWithConstraints(modifier.fillMaxSize()) {
    val short = maxHeight < 440.dp
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (under) {
                LyricsUi.Loading -> if (work != null) {
                    LiveProgress(work, Modifier.align(Alignment.Center).fillMaxWidth(0.8f))
                } else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.lyrics_loading), style = MaterialTheme.typography.titleLarge)
                }
                LyricsUi.NoServer -> Info(stringResource(R.string.lyrics_no_server))
                is LyricsUi.Message -> Info(under.text)
                is LyricsUi.Shown -> Verses(under.lyrics, fontSp, karaoke && under.lyrics.synced, currentIndex, onFontChange)
                is LyricsUi.Versions -> Waiting(under.versions.size, versions.reopen)
                is LyricsUi.Suggest -> Suggestion(
                    under.guess,
                    onSearch = { versions.search(under.guess) },
                    onFix = { dialogs.manual = under.guess },
                    onWrite = actions.write,
                )
            }
        }
        if (under is LyricsUi.Shown && under.lyrics.diacriticsRestored) {
            Text(
                stringResource(R.string.diacritics_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        // Wrap to a second line on narrow screens instead of squeezing a button into a tall sliver; on a short
        // panel (phone held sideways) one line that scrolls sideways, so the text keeps its room.
        val buttons: @Composable () -> Unit = {
            actions.searchAgain?.let { a ->
                OutlinedButton(onClick = a, modifier = Modifier.heightIn(min = TOUCH)) {
                    Icon(Icons.Filled.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_search_again))
                }
            }
            actions.manual?.let { a ->
                OutlinedButton(onClick = a, modifier = Modifier.heightIn(min = TOUCH)) {
                    Icon(Icons.Filled.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_search_manual))
                }
            }
            actions.write?.let { a -> WriteButton(a) }
        }
        if (under !is LyricsUi.Shown && under !is LyricsUi.Loading && under !is LyricsUi.Suggest) {
            if (short) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { buttons() }
            } else {
                FlowRow(
                    Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { buttons() }
            }
        }
    }
    }
    if (dialogs.confirmRefresh) {
        AlertDialog(
            onDismissRequest = { dialogs.confirmRefresh = false },
            title = { Text(stringResource(R.string.refresh_edited_title)) },
            text = { Text(stringResource(R.string.refresh_edited_body)) },
            confirmButton = { TextButton({ dialogs.confirmRefresh = false; onSearchAgain() }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton({ dialogs.confirmRefresh = false }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.keep)) } },
        )
    }
    dialogs.manual?.let { g ->
        ManualSearchDialog(g, onDismiss = { dialogs.manual = null }) { found ->
            dialogs.manual = null
            onManualSearch(found.artist, found.title) // nothing is replaced until a version is chosen
        }
    }
    if (choosing != null && choosing.open) {
        VersionsWindow(
            choosing.versions,
            replacesEdited = (choosing.back as? LyricsUi.Shown)?.edited == true,
            onChoose = versions.choose,
            onDismiss = versions.close,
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

/**
 * What the versions can do; the view model provides it. [search] with null uses the song's own guess; [close] is
 * "Renunță" in the window, [reopen] brings the window back with the versions already found.
 */
data class VersionActions(
    val search: (TitleGuess?) -> Unit = {},
    val choose: (ApiVersion) -> Unit = {},
    val close: () -> Unit = {},
    val reopen: () -> Unit = {},
)

/** Versions were found and the window was closed without a choice: they wait here, one tap away. */
@Composable
private fun Waiting(count: Int, onReopen: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(pluralStringResource(R.plurals.versions_waiting, count, count), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Button(onClick = onReopen, modifier = Modifier.heightIn(min = TOUCH)) {
            Icon(Icons.AutoMirrored.Filled.List, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.versions_reopen, count))
        }
    }
}

@Composable
private fun WriteButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = TOUCH)) {
        Icon(Icons.Filled.Edit, null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.lyrics_write), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Suggestion(guess: TitleGuess, onSearch: () -> Unit, onFix: () -> Unit, onWrite: (() -> Unit)? = null) {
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
        }
        // These names were already searched (#47): correcting them is the way on; searching again comes second.
        Button(onClick = onFix, modifier = Modifier.heightIn(min = 56.dp)) {
            Icon(Icons.Filled.Edit, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.suggest_fix), style = MaterialTheme.typography.titleMedium)
        }
        if (guess.title.isNotBlank()) {
            OutlinedButton(onClick = onSearch, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.suggest_search), style = MaterialTheme.typography.titleMedium)
            }
        }
        // The last way on: when the names are right and nobody has the lyrics, the owner writes them.
        onWrite?.let { WriteButton(it) }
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
    // The rows on screen (#54): the verses, the gaps between stanzas and a label above each chorus. Karaoke counts
    // verses, so the row of the verse being sung is looked up, never assumed.
    val rows = remember(lyrics) { Stanzas.rows(lyrics) }
    val list = rememberLazyListState()
    val font by rememberUpdatedState(fontSp)
    var zoom by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(karaoke, currentIndex, rows) {
        val row = if (karaoke && currentIndex >= 0) Stanzas.rowOf(rows, currentIndex) else -1
        if (row >= 0) list.animateScrollToItem((row - 2).coerceAtLeast(0))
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
        items(rows.size) { i ->
            val row = rows[i]
            val current = karaoke && row is LyricRow.Verse && row.index == currentIndex
            LyricRowItem(row, fontSp, current = current, dim = karaoke && currentIndex >= 0 && !current)
        }
    }
}

/** How far in the chorus stands, and how wide the bar beside it is. */
private val CHORUS_INDENT = 12.dp
private val CHORUS_BAR = 4.dp

/** A chorus row: the bar on the left, over the whole height of the row, so the rows of one chorus join into a block. */
@Composable
private fun Modifier.chorusBar(): Modifier {
    val bar = MaterialTheme.colorScheme.primary
    return drawBehind { drawRect(bar, size = Size(CHORUS_BAR.toPx(), size.height)) }.padding(start = CHORUS_INDENT)
}

/**
 * One row of lyrics (#54), the same in the player and in the window "Alege versurile": a verse, the gap between two
 * stanzas, or the label above a chorus. Lyrics without a known structure have only verses and gaps, as before.
 */
@Composable
internal fun LyricRowItem(row: LyricRow, fontSp: Int, current: Boolean = false, dim: Boolean = false) {
    when (row) {
        LyricRow.Gap -> Spacer(Modifier.height((fontSp * 0.6f).dp))
        is LyricRow.Label -> if (row.kind == StanzaKind.CHORUS) {
            // Smaller than the verses, but never under the smallest size lyrics can have.
            val size = (fontSp * 0.6f).coerceAtLeast(Prefs.FONT_MIN.toFloat())
            Text(
                stringResource(R.string.stanza_chorus),
                fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().chorusBar().padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        is LyricRow.Verse -> {
            val palette = LocalPalette.current
            val underline = Color(palette.karaokeLineBg)
            OneLine(
                text = row.text,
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
                    .then(if (row.chorus) Modifier.chorusBar() else Modifier)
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

/**
 * One verse: a long one continues on the next row at the same size, never cut with "…" nor shrunk
 * (owner, 2026-12-07: on a phone the end of the verse was lost).
 */
@Composable
private fun OneLine(text: String, fontSp: Int, color: Color, bold: Boolean, modifier: Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = fontSp.sp,
        lineHeight = (fontSp * 1.25f).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier,
    )
}
