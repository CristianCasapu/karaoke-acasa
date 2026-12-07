package ro.cristiancasapu.karaoke.ui.cleanup

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.Button
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.cleanup.JournalSummary
import ro.cristiancasapu.karaoke.library.cleanup.LineStatus
import ro.cristiancasapu.karaoke.library.cleanup.Report
import ro.cristiancasapu.karaoke.library.cleanup.ReportLine
import ro.cristiancasapu.karaoke.library.cleanup.Reasons
import ro.cristiancasapu.karaoke.ui.TOUCH
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReportFilter(val label: Int) { ALL(R.string.report_all), UNSURE(R.string.report_unsure), UNCHANGED(R.string.report_unchanged), ERRORS(R.string.report_errors) }

private fun ReportFilter.keeps(l: ReportLine) = when (this) {
    ReportFilter.ALL -> true
    ReportFilter.UNSURE -> l.status == LineStatus.UNSURE
    ReportFilter.UNCHANGED -> l.status == LineStatus.UNCHANGED || l.status == LineStatus.DEFERRED
    ReportFilter.ERRORS -> l.error != null
}

private fun sourceLabel(s: String?): Int? = when (s) {
    "APP" -> R.string.source_app
    "TAGS" -> R.string.source_tags
    "FILE_NAME" -> R.string.source_name
    "RULES" -> R.string.source_rules
    "AI" -> R.string.source_ai
    "PROVIDER" -> R.string.source_provider
    else -> null
}

/** A batch's report (spec 5.9): old name → new name, where the identity came from, "nesigur", the error. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CleanupReportScreen(report: Report, onUndo: () -> Unit, onBack: () -> Unit, onChoose: (Int) -> Unit = {}) {
    BackHandler(onBack = onBack)
    var filter by remember { mutableStateOf(ReportFilter.ALL) }
    var asking by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(TOUCH)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), Modifier.size(30.dp))
                }
                Text(stringResource(R.string.report_title), style = MaterialTheme.typography.headlineSmall)
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                item {
                    Text(
                        stringResource(R.string.cleanup_summary, report.renamed, report.unsure, report.unchanged) +
                            (if (report.tagFailures > 0) stringResource(R.string.cleanup_summary_tags, report.tagFailures) else "") +
                            (if (report.deferred > 0) stringResource(R.string.cleanup_summary_deferred, report.deferred) else ""),
                        fontSize = 20.sp,
                    )
                    FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (f in ReportFilter.entries) {
                            FilterChip(
                                selected = filter == f, onClick = { filter = f },
                                label = { Text(stringResource(f.label), fontSize = 18.sp) },
                                modifier = Modifier.heightIn(min = TOUCH),
                            )
                        }
                    }
                    OutlinedButton(onClick = { asking = true }, modifier = Modifier.heightIn(min = TOUCH)) {
                        Text(stringResource(R.string.report_undo), fontSize = 18.sp)
                    }
                    HorizontalDivider(Modifier.padding(top = 8.dp))
                }
                items(report.lines.withIndex().filter { filter.keeps(it.value) }.toList()) { (i, l) -> Line(l) { onChoose(i) } }
            }
        }
    }
    if (asking) {
        UndoDialog(onYes = { asking = false; onUndo() }, onNo = { asking = false })
    }
}

/** The report keeps codes (it is saved); the screen shows the app's texts. Technical details go to the log only. */
private fun reasonText(code: String?): Int? = when (code) {
    null -> null
    Reasons.DEFERRED -> R.string.reason_deferred
    Reasons.NO_ARTIST -> R.string.reason_no_artist
    Reasons.UNREADABLE -> R.string.reason_unreadable
    Reasons.MISSING -> R.string.reason_missing
    Reasons.RENAME_FAILED -> R.string.reason_rename_failed
    Reasons.TAGS_FAILED -> R.string.reason_tags_failed
    else -> R.string.reason_error
}

@Composable
private fun Line(l: ReportLine, onChoose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(l.from, fontSize = 18.sp)
        l.to?.let { Text("→ $it", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary) }
        val bits = listOfNotNull(
            sourceLabel(l.source)?.let { stringResource(it) },
            if (l.status == LineStatus.UNSURE) stringResource(R.string.report_badge_unsure) else null,
            if (l.status == LineStatus.DEFERRED) stringResource(R.string.report_badge_deferred) else null,
            reasonText(l.reason)?.let { stringResource(it) },
        )
        if (bits.isNotEmpty()) {
            Text(bits.joinToString(" · "), fontSize = 16.sp,
                color = if (l.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (l.status == LineStatus.UNSURE && l.path != null) {
            OutlinedButton(onClick = onChoose, modifier = Modifier.heightIn(min = TOUCH)) {
                Text(stringResource(R.string.choose_open), fontSize = 18.sp)
            }
        }
    }
    HorizontalDivider()
}

@Composable
private fun UndoDialog(onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(stringResource(R.string.undo_title)) },
        text = { Text(stringResource(R.string.undo_explain), fontSize = 18.sp) },
        confirmButton = { TextButton(onClick = onYes, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.undo_yes), fontSize = 18.sp) } },
        dismissButton = { TextButton(onClick = onNo, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel), fontSize = 18.sp) } },
    )
}

object CleanupFormat {
    fun date(ms: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT).format(Date(ms))
}


/** "Organizare librărie" (spec 5.4), opened from the library's ⋮. */
@Composable
fun OrganizeScreen(
    toClean: Int,
    running: Boolean,
    auto: Boolean,
    onAuto: (Boolean) -> Unit,
    onStart: () -> Unit,
    batches: List<JournalSummary>,
    onReport: (String) -> Unit,
    onUndo: (String) -> Unit,
    onBack: () -> Unit,
) {
    var asking by remember { mutableStateOf<String?>(null) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ro.cristiancasapu.karaoke.ui.TouchIconButton(
                androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), onBack,
            )
            Text(stringResource(R.string.organize_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        }
        // The owner's worry (2026-12-07): only the chosen folders are touched, and every batch can be undone.
        Text(stringResource(R.string.organize_scope), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            running -> Text(stringResource(R.string.organize_running), style = MaterialTheme.typography.titleMedium)
            toClean > 0 -> Text(pluralStringResource(R.plurals.organize_count, toClean, toClean), style = MaterialTheme.typography.titleMedium)
            else -> Text(stringResource(R.string.organize_all_done), style = MaterialTheme.typography.titleMedium)
        }
        if (toClean > 0 || running) {
            Button(onClick = onStart, enabled = !running, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.organize_start)) }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = TOUCH).testTag("organize-auto")
                .toggleable(auto, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onAuto),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.cleanup_auto), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = auto, onCheckedChange = null)
        }
        if (batches.isNotEmpty()) {
            Text(stringResource(R.string.cleanup_undo_list), style = MaterialTheme.typography.titleMedium)
            for (b in batches) {
                Column {
                    Text(
                        stringResource(R.string.cleanup_batch_line, CleanupFormat.date(b.started), b.files,
                            stringResource(if (b.manual) R.string.cleanup_batch_manual else R.string.cleanup_batch_auto)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onReport(b.id) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.organize_report)) }
                        TextButton(onClick = { asking = b.id }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cleanup_undo_one)) }
                    }
                }
            }
        }
    }
    }
    asking?.let { id -> UndoDialog(onYes = { asking = null; onUndo(id) }, onNo = { asking = null }) }
}
