package ro.cristiancasapu.karaoke.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.ui.TOUCH

/** Everything running, with progress, and the last results; the cleanup can be stopped from here. */
@Composable
fun ActivityPanel(running: List<Task>, recent: List<Done>, onStopCleanup: () -> Unit, onAction: (DoneAction) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.activity_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (running.isEmpty()) Text(stringResource(R.string.activity_idle), fontSize = 18.sp)
                for (t in running) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(t.line(), fontSize = 18.sp)
                        if (t.total != null && t.total > 0 && t.done != null) {
                            LinearProgressIndicator(progress = { t.done.toFloat() / t.total }, modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        t.detail?.let { Text(it, fontSize = 16.sp) }
                        if (t.kind == TaskKind.CLEANUP) {
                            OutlinedButton(onClick = onStopCleanup, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cleanup_stop), fontSize = 18.sp) }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.activity_recent), style = MaterialTheme.typography.titleMedium)
                    for (d in recent) {
                        Text(d.message, fontSize = 18.sp, color = if (d.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        d.action?.let { a ->
                            TextButton(onClick = { onAction(a); onClose() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.activity_report), fontSize = 18.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.close), fontSize = 18.sp) } },
    )
}
