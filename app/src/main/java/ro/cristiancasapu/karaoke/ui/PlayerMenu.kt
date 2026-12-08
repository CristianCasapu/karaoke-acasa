package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import ro.cristiancasapu.karaoke.settings.Prefs

/** What can be done with the lyrics now; null when it does not apply to what is on screen. */
data class LyricsActions(
    val searchAgain: (() -> Unit)? = null,
    val otherVersions: (() -> Unit)? = null,
    val manual: (() -> Unit)? = null,
    val edit: (() -> Unit)? = null,
    /** Owner, 2026-12-08: "Scrie versurile", for a song whose lyrics are not there and cannot be found. */
    val write: (() -> Unit)? = null,
)

/** The dialogs the lyrics actions open: shared by the ⋮ menu and the buttons of the "not found" states. */
class LyricsDialogs {
    var manual by mutableStateOf<TitleGuess?>(null)
    var confirmRefresh by mutableStateOf(false)
}

@Composable
fun rememberLyricsDialogs(): LyricsDialogs = remember { LyricsDialogs() }

/** The lyrics actions that apply to [state]; searching again over edited lyrics asks first (spec 2026-12-06). */
fun lyricsActions(
    state: LyricsUi,
    dialogs: LyricsDialogs,
    onSearchAgain: () -> Unit,
    onEdit: () -> Unit,
    manualGuess: () -> TitleGuess,
    versions: VersionActions,
    /** Opens the empty editor; null when the song has no file to write the lyrics next to. */
    onWrite: (() -> Unit)? = null,
): LyricsActions {
    val shown = state as? LyricsUi.Shown
    val busy = state is LyricsUi.Loading || state is LyricsUi.Suggest
    return LyricsActions(
        searchAgain = if (busy || state is LyricsUi.Versions) null else {
            { if (shown?.edited == true) dialogs.confirmRefresh = true else onSearchAgain() }
        },
        otherVersions = shown?.let { { versions.search(null) } },
        manual = if (busy) null else { { dialogs.manual = manualGuess() } },
        edit = shown?.let { onEdit },
        // Not while a search runs, and not over versions that wait to be chosen.
        write = onWrite.takeIf { shown == null && state !is LyricsUi.Loading && state !is LyricsUi.Versions },
    )
}

/** #41: what the player's ⋮ needs for the key row. */
data class TransposeUi(val now: Int, val own: Boolean, val general: Int, val onSet: (Int) -> Unit, val onReset: () -> Unit)

/** The player's ⋮ (spec 5.3): text size, karaoke, the lyrics actions, Settings and Stop, so nothing covers the verses. */
@Composable
fun PlayerMenu(
    fontSp: Int,
    onFontChange: (Int) -> Unit,
    karaoke: Boolean,
    synced: Boolean,
    onKaraokeChange: (Boolean) -> Unit,
    lyricsActions: LyricsActions,
    onSettings: () -> Unit,
    onStop: () -> Unit,
    activity: String? = null,
    onActivity: () -> Unit = {},
    onStars: (() -> Unit)? = null,
    /** #41: the step the song plays at now, whether it is its own, the general one, and the actions. */
    transpose: Int = 0,
    transposeOwn: Boolean = false,
    transposeGeneral: Int = 0,
    onTranspose: ((Int) -> Unit)? = null,
    onTransposeReset: () -> Unit = {},
    /** Owner, 2026-12-08: send the lyrics (as text) and the audio file of the song; null when there is nothing to send. */
    onShareLyrics: (() -> Unit)? = null,
    onShareAudio: (() -> Unit)? = null,
    shareAudioLabel: Int = R.string.share_song,
    /** #57: opens the reasons window; null when there is nothing to report. [reported]: these lyrics already were. */
    onReport: (() -> Unit)? = null,
    reported: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TouchIconButton(Icons.Filled.MoreVert, stringResource(R.string.menu), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // What runs in the background: here instead of a band over the verses.
            activity?.let { a ->
                DropdownMenuItem(
                    { Text(a, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, { open = false; onActivity() },
                    leadingIcon = { androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
                    modifier = Modifier.heightIn(min = TOUCH),
                )
                HorizontalDivider()
            }
            // Text size: the menu stays open, so the owner sees the verses grow behind it and taps again.
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TouchIconButton(
                    Icons.Filled.TextDecrease, stringResource(R.string.text_smaller),
                    { onFontChange((fontSp - Prefs.FONT_STEP).coerceAtLeast(Prefs.FONT_MIN)) }, enabled = fontSp > Prefs.FONT_MIN,
                )
                Text("$fontSp", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
                TouchIconButton(
                    Icons.Filled.TextIncrease, stringResource(R.string.text_bigger),
                    { onFontChange((fontSp + Prefs.FONT_STEP).coerceAtMost(Prefs.FONT_MAX)) }, enabled = fontSp < Prefs.FONT_MAX,
                )
            }
            // The key: the menu stays open, so the owner hears the song move and taps again.
            onTranspose?.let { set ->
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TouchIconButton(
                        Icons.Filled.Remove, stringResource(R.string.transpose_lower),
                        { set(transpose - 1) }, enabled = transpose > ro.cristiancasapu.karaoke.settings.Transpose.MIN,
                    )
                    SteadyLabel(
                        stringResource(R.string.transpose_label, transposeLabel(transpose)),
                        stringResource(R.string.transpose_label, transposeLabel(0)), Modifier.padding(horizontal = 8.dp),
                    )
                    TouchIconButton(
                        Icons.Filled.Add, stringResource(R.string.transpose_higher),
                        { set(transpose + 1) }, enabled = transpose < ro.cristiancasapu.karaoke.settings.Transpose.MAX,
                    )
                }
                DropdownMenuItem(
                    {
                        Text(
                            if (transposeGeneral == 0) stringResource(R.string.transpose_reset_original)
                            else stringResource(R.string.transpose_reset_general, transposeLabel(transposeGeneral)),
                        )
                    },
                    { open = false; onTransposeReset() },
                    enabled = transposeOwn, leadingIcon = { Icon(Icons.Filled.Refresh, null) }, modifier = Modifier.heightIn(min = TOUCH),
                )
            }
            if (synced) {
                Row(
                    Modifier.heightIn(min = TOUCH).toggleable(karaoke, role = Role.Switch, onValueChange = onKaraokeChange)
                        .testTag("karaoke").padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.karaoke_mode), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = karaoke, onCheckedChange = null)
                }
            }
            HorizontalDivider()
            val item: @Composable (Int, androidx.compose.ui.graphics.vector.ImageVector, (() -> Unit)?) -> Unit = { label, icon, action ->
                action?.let { a ->
                    DropdownMenuItem(
                        { Text(stringResource(label)) }, { open = false; a() },
                        leadingIcon = { Icon(icon, null) }, modifier = Modifier.heightIn(min = TOUCH),
                    )
                }
            }
            item(R.string.lyrics_search_again, Icons.Filled.Refresh, lyricsActions.searchAgain)
            item(R.string.lyrics_other_versions, Icons.AutoMirrored.Filled.List, lyricsActions.otherVersions)
            item(R.string.lyrics_search_manual, Icons.Filled.Search, lyricsActions.manual)
            item(R.string.lyrics_edit, Icons.Filled.Edit, lyricsActions.edit)
            item(R.string.lyrics_write, Icons.Filled.Edit, lyricsActions.write)
            if (reported && onReport != null) {
                DropdownMenuItem(
                    { Text(stringResource(R.string.lyrics_reported)) }, {}, enabled = false,
                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Flag, null) }, modifier = Modifier.heightIn(min = TOUCH),
                )
            } else {
                item(R.string.lyrics_report, Icons.Filled.Flag, onReport)
            }
            item(R.string.share_lyrics, Icons.Filled.Share, onShareLyrics)
            item(shareAudioLabel, Icons.Filled.Share, onShareAudio)
            HorizontalDivider()
            item(R.string.stars_menu, Icons.Filled.Star, onStars)
            item(R.string.settings, Icons.Filled.Settings, onSettings)
            item(R.string.stop_playback, Icons.Filled.Stop, onStop)
        }
    }
}

/** A step as the owner reads it: "Original", "+2", "−2" (a real minus sign, wider than a hyphen). */
@Composable
fun transposeLabel(n: Int): String = when {
    n == 0 -> stringResource(R.string.transpose_original)
    n > 0 -> "+$n"
    else -> "\u2212${-n}"
}

/**
 * [text] as wide as [widest] (drawn unseen under it), so the buttons beside it stay under the finger when the
 * step changes (emulator 2026-12-07).
 */
@Composable
fun SteadyLabel(text: String, widest: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(widest, style = MaterialTheme.typography.titleMedium, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

