package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import ro.cristiancasapu.karaoke.lyrics.LyricsRepository
import ro.cristiancasapu.karaoke.lyrics.Sidecar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.meta.SongInfo
import java.util.Locale

/** What the ⋮ of a song row offers (owner, 2026-12-07, #44). */
enum class SongAction { MOVE, STARS, KIND, RENAME, DELETE, SELECT, LYRICS, DETAILS, SHARE_LYRICS, SHARE_AUDIO, WRITE_LYRICS }

/** The ⋮ on a song row: the song's own actions, without the long press. Deleting the song that plays is off. */
@Composable
fun SongMenuButton(
    t: Track, negative: Boolean, playing: Boolean,
    /** The app's one karaoke switch, offered here when the song has timed lyrics (owner, 2026-12-08). */
    karaoke: Boolean = false, onKaraoke: ((Boolean) -> Unit)? = null,
    onAction: (SongAction) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TouchIconButton(Icons.Filled.MoreVert, stringResource(R.string.song_actions, t.label), { open = true })
        DropdownMenu(open, { open = false }) {
            // Read when the menu opens (its content exists only then): what the song has next to it.
            val timed = remember(t.file) { runCatching { Sidecar.lrc(t.file).isFile }.getOrDefault(false) }
            val hasLyrics = remember(t.file) { LyricsRepository().hasFile(t.file) }
            if (timed && onKaraoke != null) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = TOUCH).toggleable(karaoke, role = Role.Switch, onValueChange = onKaraoke)
                        .testTag("song-karaoke").padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.karaoke_mode), fontSize = MaterialTheme.typography.titleMedium.fontSize, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = karaoke, onCheckedChange = null)
                }
                HorizontalDivider()
            }
            val items = listOfNotNull(
                SongAction.MOVE to R.string.move_to,
                SongAction.STARS to R.string.stars_menu,
                SongAction.KIND to if (negative) R.string.mark_song else R.string.mark_negative,
                SongAction.RENAME to R.string.rename,
                SongAction.DELETE to R.string.delete_menu,
                SongAction.SELECT to R.string.select_one,
                SongAction.LYRICS to R.string.lyrics_again,
                // With lyrics next to it the song sends them; without, the owner can write them (2026-12-08).
                if (hasLyrics) SongAction.SHARE_LYRICS to R.string.share_lyrics else SongAction.WRITE_LYRICS to R.string.lyrics_write,
                SongAction.SHARE_AUDIO to if (negative) R.string.share_negative else R.string.share_song,
                SongAction.DETAILS to R.string.details,
            )
            for ((a, label) in items) {
                DropdownMenuItem(
                    { Text(stringResource(label), fontSize = MaterialTheme.typography.titleMedium.fontSize) },
                    { open = false; onAction(a) },
                    enabled = !(a == SongAction.DELETE && playing),
                    modifier = Modifier.heightIn(min = TOUCH),
                )
            }
        }
    }
}

/** Size in MB with one decimal, the Romanian way ("1,5 MB"); under 0,1 MB in whole KB. */
internal fun sizeLabel(bytes: Long): String =
    if (bytes < 104_858) "${(bytes + 512) / 1024} KB"
    else String.format(Locale.forLanguageTag("ro"), "%.1f MB", bytes / 1_048_576.0)

/** "Detalii": read-only facts about one song; the album and the year only when the server found them. */
@Composable
fun SongDetailsDialog(
    t: Track, info: SongInfo?, onDismiss: () -> Unit, onSearchInfo: ((ro.cristiancasapu.karaoke.lyrics.TitleGuess) -> Unit)? = null,
    /** #54: who wrote the song; a name the AI guessed is marked "(probabil)" (D-0010). */
    credits: ro.cristiancasapu.karaoke.meta.ShownCredits? = null,
) {
    var searching by remember { mutableStateOf(false) }
    if (searching && onSearchInfo != null) {
        InfoSearchDialog(ro.cristiancasapu.karaoke.lyrics.TitleGuess(t.artist, t.title ?: t.label), onDismiss = { searching = false }) { g ->
            searching = false; onDismiss(); onSearchInfo(g)
        }
        return
    }
    val lines = buildList {
        add(stringResource(R.string.details_duration, formatTime(t.durationMs)))
        add(stringResource(R.string.details_folder, t.file.parentFile?.name ?: ""))
        if (t.file.isFile) add(stringResource(R.string.details_size, sizeLabel(t.file.length())))
        add(stringResource(R.string.details_format, t.file.extension.uppercase(Locale.ROOT)))
        info?.album?.let { add(stringResource(R.string.details_album, it)) }
        info?.year?.let { add(stringResource(R.string.details_year, it)) }
        if (credits != null) {
            val guessed = stringResource(R.string.details_guessed)
            fun marked(v: String, guess: Boolean) = if (guess) String.format(guessed, v) else v
            credits.lyricist?.let { add(stringResource(R.string.details_lyricist, marked(it, credits.lyricistGuessed))) }
            credits.composer?.let { add(stringResource(R.string.details_composer, marked(it, credits.composerGuessed))) }
            credits.originalArtist?.let { add(stringResource(R.string.details_original_artist, it)) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.label) },
        // Long credits scroll inside the window: the buttons stay in reach.
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { lines.forEach { Text(it, style = MaterialTheme.typography.titleMedium) } } },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.close)) } },
        // #49: album, year and cover by the names the owner gives.
        dismissButton = onSearchInfo?.let { { TextButton(onClick = { searching = true }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.info_search)) } } },
    )
}

/** #49: the artist and the title, filled in and correctable; "Caută" asks the server for the details. */
@Composable
private fun InfoSearchDialog(start: ro.cristiancasapu.karaoke.lyrics.TitleGuess, onDismiss: () -> Unit, onSearch: (ro.cristiancasapu.karaoke.lyrics.TitleGuess) -> Unit) {
    var artist by remember { mutableStateOf(start.artist.orEmpty()) }
    var title by remember { mutableStateOf(start.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.info_search)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.OutlinedTextField(artist, { artist = it }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
                    label = { Text(stringResource(R.string.info_artist)) }, modifier = Modifier.fillMaxWidth())
                androidx.compose.material3.OutlinedTextField(title, { title = it }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
                    label = { Text(stringResource(R.string.info_title)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSearch(ro.cristiancasapu.karaoke.lyrics.TitleGuess(artist.trim().ifEmpty { null }, title.trim())) },
                enabled = title.isNotBlank(), modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.info_search_go)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The app's own question before Android's: songs go to the trash, never away for good (D-0005). */
@Composable
fun TrashConfirmDialog(count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(pluralStringResource(R.plurals.trash_confirm, count, count), style = MaterialTheme.typography.titleMedium) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.trash_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
    )
}
