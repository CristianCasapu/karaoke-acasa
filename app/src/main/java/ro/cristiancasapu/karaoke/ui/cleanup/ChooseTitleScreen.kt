package ro.cristiancasapu.karaoke.ui.cleanup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.cleanup.ReportLine
import ro.cristiancasapu.karaoke.ui.TOUCH

/**
 * "Ascultă și alege" (owner, 2026-12-07): an unsure file, the readings found for it, a big play button. The owner
 * listens, taps the right reading (or types it) and saves; the file is renamed and keeps that name.
 */
@Composable
fun ChooseTitleScreen(line: ReportLine, playing: Boolean, onPlay: () -> Unit, onSave: (String, String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val first = line.choices.firstOrNull()
    var picked by rememberSaveable { mutableStateOf(0) }
    var artist by rememberSaveable { mutableStateOf(first?.artist.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(first?.title.orEmpty()) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(TOUCH)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), Modifier.size(30.dp))
                }
                Text(stringResource(R.string.choose_title), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledIconButton(onClick = onPlay, modifier = Modifier.size(72.dp)) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            stringResource(if (playing) R.string.choose_pause else R.string.choose_play),
                            Modifier.size(44.dp),
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(line.to ?: line.from, fontSize = 20.sp)
                        Text(stringResource(R.string.choose_was, line.from), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (line.choices.isNotEmpty()) Text(stringResource(R.string.choose_pick), fontSize = 20.sp)
                line.choices.forEachIndexed { i, c ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TOUCH)
                            .selectable(selected = picked == i, role = Role.RadioButton) { picked = i; artist = c.artist; title = c.title },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = picked == i, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text("${c.artist} – ${c.title}", fontSize = 20.sp)
                    }
                }
                Text(stringResource(R.string.choose_type), fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    artist, { artist = it; picked = -1 }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.choose_artist)) }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                OutlinedTextField(
                    title, { title = it; picked = -1 }, Modifier.fillMaxWidth().testTag("choose_title"),
                    label = { Text(stringResource(R.string.choose_song)) }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            // Always in sight, also on a phone held sideways.
            Button(
                onClick = { onSave(artist.trim(), title.trim()) },
                enabled = artist.isNotBlank() && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = TOUCH),
            ) { Text(stringResource(R.string.choose_save), fontSize = 20.sp) }
        }
    }
}
