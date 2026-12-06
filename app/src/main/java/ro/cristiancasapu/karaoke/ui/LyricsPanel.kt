package ro.cristiancasapu.karaoke.ui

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
) {
    var confirmRefresh by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf<TitleGuess?>(null) }
    var pendingManual by remember { mutableStateOf<TitleGuess?>(null) }
    val edited = (state as? LyricsUi.Shown)?.edited == true
    Column(modifier.fillMaxSize()) {
        Row(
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
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                LyricsUi.Loading -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.lyrics_loading), style = MaterialTheme.typography.titleLarge)
                }
                LyricsUi.NoServer -> Info(stringResource(R.string.lyrics_no_server))
                is LyricsUi.Message -> Info(state.text)
                is LyricsUi.Shown -> Verses(state.lyrics, fontSp, karaoke && state.lyrics.synced, currentIndex, onFontChange)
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
        // Wrap to a second line on narrow screens instead of squeezing a button into a tall sliver.
        FlowRow(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state !is LyricsUi.Loading) {
                OutlinedButton(
                    onClick = { if (edited) confirmRefresh = true else onSearchAgain() },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lyrics_search_again))
                }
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
            if (edited) pendingManual = found else onManualSearch(found.artist, found.title)
        }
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
