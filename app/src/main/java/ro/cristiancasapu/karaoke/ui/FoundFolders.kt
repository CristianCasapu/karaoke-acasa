package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.FoundFolder
import java.io.File

/** One found folder: its name, its path and its songs; the whole row ticks it (≥ 56 dp). */
@Composable
fun FoundFolderRow(f: FoundFolder, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = TOUCH).toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .testTag("found-" + f.dir.path),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        FolderLabel(f, Modifier.weight(1f))
    }
}

/** The folder's name, then its path and songs, for the found lists and Setări → Biblioteca. */
@Composable
fun FolderLabel(f: FoundFolder, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(f.dir.name, style = MaterialTheme.typography.titleMedium)
        Text(
            // A count of -1: not known (Settings opened before the library was read).
            if (f.songs < 0) f.dir.path else f.dir.path + " · " + pluralStringResource(R.plurals.songs, f.songs, f.songs),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The first start (owner, 2026-12-09): "Am găsit muzică în:" with every folder found ticked; "Continuă" with at
 * least one; "Alt dosar…" opens the folder picker.
 */
@Composable
fun FirstRunFolders(found: List<FoundFolder>, onContinue: (List<File>) -> Unit, onOther: () -> Unit) {
    var checked by remember(found) { mutableStateOf(found.map { it.dir }.toSet()) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.found_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                found.forEach { f -> FoundFolderRow(f, f.dir in checked) { checked = if (f.dir in checked) checked - f.dir else checked + f.dir } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { onContinue(found.map { it.dir }.filter { it in checked }) },
                    enabled = checked.isNotEmpty(), modifier = Modifier.heightIn(min = TOUCH),
                ) { Text(stringResource(R.string.found_continue), style = MaterialTheme.typography.titleLarge) }
                OutlinedButton(onClick = onOther, modifier = Modifier.heightIn(min = TOUCH)) {
                    Text(stringResource(R.string.found_other), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
