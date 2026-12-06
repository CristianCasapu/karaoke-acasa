package ro.cristiancasapu.karaoke.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Folder
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Roots
import java.io.File
import ro.cristiancasapu.karaoke.negative.NegError
import ro.cristiancasapu.karaoke.negative.NegStage

/** "Creează negativ": paste or receive a YouTube / YouTube Music link, follow the stages, then sing. */
@Composable
fun NegativeScreen(
    initialLink: String,
    stage: NegStage?,
    hasServer: Boolean,
    dest: File,
    roots: List<File>,
    onStart: (String, File) -> Unit,
    onPlay: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var link by remember(initialLink) { mutableStateOf(initialLink) }
    var folder by remember(dest) { mutableStateOf(dest) }
    var picking by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val running = stage is NegStage.Downloading || stage is NegStage.Separating || stage == NegStage.Saving
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up)) }
                Text(stringResource(R.string.create_negative), style = MaterialTheme.typography.headlineMedium)
            }
            Column(Modifier.widthIn(max = 900.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(stringResource(R.string.negative_explain), style = MaterialTheme.typography.titleLarge)
                if (!hasServer) Text(stringResource(R.string.lyrics_no_server), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        link, { link = it },
                        label = { Text(stringResource(R.string.negative_link)) },
                        singleLine = true,
                        enabled = !running,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.aboveKeyboard().weight(1f),
                    )
                    OutlinedButton(
                        onClick = { clipboard.getText()?.text?.let { link = it } },
                        enabled = !running,
                        modifier = Modifier.heightIn(min = TOUCH),
                    ) { Text(stringResource(R.string.negative_paste), style = MaterialTheme.typography.titleMedium) }
                }
                // Where to save it: the folder open in the library, unless changed here.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.neg_save_in, folder.name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false))
                    OutlinedButton(onClick = { picking = true }, enabled = !running, modifier = Modifier.heightIn(min = TOUCH)) {
                        Text(stringResource(R.string.neg_change_folder), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Button(
                    onClick = { onStart(link, folder) },
                    enabled = !running && hasServer && link.isNotBlank(),
                    modifier = Modifier.heightIn(min = 64.dp),
                ) { Text(stringResource(R.string.negative_start), style = MaterialTheme.typography.titleLarge) }

                when (stage) {
                    null -> {}
                    is NegStage.Downloading -> Progress(stringResource(R.string.neg_downloading, stage.percent), stage.percent)
                    is NegStage.Separating -> {
                        Progress(stringResource(R.string.neg_separating, stage.percent), stage.percent)
                        Text(stringResource(R.string.neg_wait), style = MaterialTheme.typography.titleMedium)
                    }
                    NegStage.Saving -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.neg_saving), style = MaterialTheme.typography.titleLarge)
                    }
                    is NegStage.Done -> {
                        Text(stringResource(R.string.neg_done), style = MaterialTheme.typography.titleLarge)
                        Text(stage.file.nameWithoutExtension, style = MaterialTheme.typography.headlineSmall)
                        Button(onClick = onPlay, modifier = Modifier.heightIn(min = 64.dp)) {
                            Text(stringResource(R.string.neg_play), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    is NegStage.Failed -> Text(
                        when (stage.error) {
                            NegError.BAD_LINK -> stringResource(R.string.neg_bad_link)
                            NegError.OFFLINE -> stringResource(R.string.lyrics_offline)
                            NegError.UNAUTHORIZED -> stringResource(R.string.lyrics_unauthorized)
                            NegError.SERVER -> stringResource(R.string.neg_server, stage.message.orEmpty())
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
    if (picking) {
        FolderPicker(
            root = if (roots.size > 1) Roots.HOME else roots.firstOrNull() ?: folder, count = 0, roots = roots,
            confirmText = false, pickLabel = R.string.neg_save_here,
            onDismiss = { picking = false }, onPick = { folder = it; picking = false },
        )
    }
}

@Composable
private fun Progress(text: String, percent: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp))
    }
}
