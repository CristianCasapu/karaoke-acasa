package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R

/** What the player needs for "Raportează versurile": whether these lyrics were reported, and where a reason goes. */
class ReportUi(val reported: Boolean, val onReason: (String) -> Unit)

/** The reasons offered (owner, 2026-12-09: a short list, no note); [code] is the server's name for it. */
enum class ReportReason(val code: String, val label: Int, val syncedOnly: Boolean = false) {
    WRONG_SONG("wrong_song", R.string.lyrics_report_wrong_song),
    WRONG_TEXT("wrong_text", R.string.lyrics_report_wrong_text),
    INCOMPLETE("incomplete", R.string.lyrics_report_incomplete),
    BAD_TIMING("bad_timing", R.string.lyrics_report_bad_timing, syncedOnly = true),
}

/** One tap on a reason sends the report and closes the window. */
@Composable
fun ReportDialog(synced: Boolean, onReason: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lyrics_report_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in ReportReason.entries) if (synced || !r.syncedOnly) {
                    FilledTonalButton({ onReason(r.code) }, Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                        Text(stringResource(r.label), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
    )
}
