package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.lyrics.ApiVersion
import ro.cristiancasapu.karaoke.lyrics.LyricsRepository
import ro.cristiancasapu.karaoke.lyrics.Stanzas
import ro.cristiancasapu.karaoke.meta.CreditRules

private fun sourceLabel(s: String) = when (s) {
    "lrclib" -> "LRCLIB"
    "versuri_org" -> "versuri.org"
    "versmuzica" -> "versmuzica.com"
    "versuri_ro" -> "versuri.ro"
    "ytmusic" -> "YouTube Music"
    "genius" -> "Genius"
    else -> s
}

/** #57: lyrics another user wrote have no site to name. */
@Composable
private fun sourceText(s: String) = if (s == "user") stringResource(R.string.version_from_user) else sourceLabel(s)

/**
 * The window "Alege versurile" (#54, D-0007): a card for each version found, with its title, who sings it, who wrote
 * the verses and the first few of them; a tap shows that version whole, and from there it is saved for the song.
 * Nothing is saved until the owner says so. Back from a whole version returns to the list; from the list it closes.
 */
@Composable
fun VersionsWindow(versions: List<ApiVersion>, replacesEdited: Boolean, onChoose: (ApiVersion) -> Unit, onDismiss: () -> Unit) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = versions.firstOrNull { it.id == openId }
    Dialog(
        onDismissRequest = { if (open != null) openId = null else onDismiss() },
        // A stray touch beside the window must not lose the list: it closes with "Renunță" or Back.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        // The whole screen, bars and cutout included, so nothing pushes the window off it (owner's phone, 2026-12-09).
        val window = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect { window?.let(WholeScreenWindow::apply) }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // A phone, upright or sideways, gives the window the whole screen: the verses need the room.
            val full = maxWidth < 600.dp || maxHeight < 480.dp
            Surface(
                modifier = (if (full) Modifier.fillMaxSize() else Modifier.widthIn(max = 720.dp).fillMaxWidth().fillMaxHeight(0.9f)).testTag("versions_window"),
                shape = if (full) RectangleShape else RoundedCornerShape(28.dp),
                // Plain surface and opaque cards: the colours ThemeContrastTest measures, with nothing mixed in.
                color = MaterialTheme.colorScheme.surface,
            ) {
                Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    VersionsContent(versions, open, replacesEdited, onOpen = { openId = it?.id }, onChoose = onChoose, onDismiss = onDismiss)
                }
            }
        }
    }
}

/** What the window holds; apart from the dialog so it can be drawn and looked at by itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VersionsContent(
    versions: List<ApiVersion>, open: ApiVersion?, replacesEdited: Boolean,
    onOpen: (ApiVersion?) -> Unit, onChoose: (ApiVersion) -> Unit, onDismiss: () -> Unit,
) {
    var pending by remember { mutableStateOf<ApiVersion?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (open == null) VersionCards(versions, onOpen) else WholeVersion(open)
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (open == null) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) }
            } else {
                OutlinedButton(onClick = { onOpen(null) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.versions_back)) }
                Button(
                    onClick = { if (replacesEdited) pending = open else onChoose(open) },
                    modifier = Modifier.heightIn(min = TOUCH).testTag("save-version"),
                ) { Text(stringResource(R.string.version_save)) }
            }
        }
    }
    pending?.let { v ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.refresh_edited_title)) },
            text = { Text(stringResource(R.string.refresh_edited_body)) },
            confirmButton = { TextButton({ pending = null; onChoose(v) }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton({ pending = null }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.keep)) } },
        )
    }
}

@Composable
private fun heading(v: ApiVersion): String =
    listOfNotNull(v.title?.takeIf { it.isNotBlank() }, v.artist?.takeIf { it.isNotBlank() } ?: stringResource(R.string.version_unknown_artist)).joinToString(" – ")

/** Who wrote the verses, when the version says so for sure; a name the AI guessed is not shown here (D-0010). */
@Composable
private fun lyricistLine(v: ApiVersion): String? {
    val c = CreditRules.ofLyrics(v.lyrics)
    return c.lyricist.takeIf { it.isNotEmpty() && CreditRules.sure(c.source) }?.let { stringResource(R.string.version_lyricist, it.joinToString(", ")) }
}

@Composable
private fun VersionCards(list: List<ApiVersion>, onOpen: (ApiVersion) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("versions"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.versions_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(if (list.size == 1) R.string.versions_hint_one else R.string.versions_hint), style = MaterialTheme.typography.bodyLarge)
            }
        }
        items(list, key = { it.id }) { v ->
            Surface(
                onClick = { onOpen(v) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Long names continue on the next row: two versions often differ only at the end of the title.
                    Text(heading(v), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    lyricistLine(v)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    val tags = listOfNotNull(
                        stringResource(R.string.version_synced).takeIf { v.lyrics.synced },
                        stringResource(R.string.version_same_artist).takeIf { v.same_artist },
                        sourceText(v.lyrics.source),
                        stringResource(R.string.version_corrected).takeIf { v.lyrics.revised_at != null },
                        stringResource(R.string.version_times_off).takeIf { v.lyrics.synced && v.timingFits == false },
                    )
                    Text(tags.joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val preview = remember(v) { preview(v) }
                    if (preview.isNotEmpty()) Text(preview, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** The first verses of a version: the server's preview, or the start of the lyrics when it sent none. */
private fun preview(v: ApiVersion): String {
    val own = v.preview.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val lines = own.ifEmpty {
        if (v.lyrics.synced && v.lyrics.lines.isNotEmpty()) v.lyrics.lines.map { it.text.trim() }.filter { it.isNotEmpty() }
        else Stanzas.verses(v.lyrics.text.orEmpty())
    }
    return lines.take(PREVIEW_LINES).joinToString("\n") { it.take(PREVIEW_CHARS) }
}

private const val PREVIEW_LINES = 4
private const val PREVIEW_CHARS = 200
private const val WHOLE_FONT_SP = 22

@Composable
private fun WholeVersion(v: ApiVersion) {
    val rows = remember(v) { LyricsRepository().toLyrics(v.lyrics)?.let { Stanzas.rows(it) }.orEmpty() }
    Column(Modifier.fillMaxSize()) {
        Text(heading(v), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
        lyricistLine(v)?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 8.dp)) }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().testTag("version_full"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            // The same rows as in the player, at a size that reads well in a window.
            items(rows.size) { i -> LyricRowItem(rows[i], WHOLE_FONT_SP) }
        }
    }
}
