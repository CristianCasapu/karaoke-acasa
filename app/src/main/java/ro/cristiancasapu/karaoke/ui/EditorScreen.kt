package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.lyrics.Edits
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.ReplaceAll

private val LETTERS = listOf("ă", "â", "î", "ș", "ț", "Ă", "Â", "Î", "Ș", "Ț")

/** Quick lyrics editor: .txt as one text, .lrc line by line (times stay), replace-all and a row of Romanian letters. */
/** Lyrics that a search brought while the owner wrote his own: he says which ones stay (review 2026-12-08). */
@Composable
fun WrittenMeanwhileDialog(onMine: () -> Unit, onFound: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.written_meanwhile_title)) },
        text = { Text(stringResource(R.string.written_meanwhile_body)) },
        confirmButton = { TextButton(onMine, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.written_keep_mine)) } },
        dismissButton = { TextButton(onFound, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.written_keep_found)) } },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    original: Lyrics,
    fontSp: Int,
    onSave: (Lyrics) -> Unit,
    onClose: () -> Unit,
    keyboardOpen: Boolean = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0,
) {
    val fields = remember {
        mutableStateListOf<TextFieldValue>().apply {
            if (original.synced) addAll(original.lines.map { TextFieldValue(it.text) }) else add(TextFieldValue(Edits.editableText(original)))
        }
    }
    // "Scrie versurile": nothing to start from, the owner writes or pastes the whole text.
    val fresh = !original.synced && original.text.isBlank()
    var focused by remember { mutableIntStateOf(0) }
    var lineFocused by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    var whole by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf<String?>(null) }
    var askDiscard by remember { mutableStateOf(false) }
    val initial = remember { fields.map { it.text } }
    val dirty = fields.map { it.text } != initial
    val ctx = LocalContext.current

    fun close() = if (dirty) askDiscard = true else onClose()
    BackHandler { close() }

    fun insert(s: String) {
        val i = focused.coerceIn(0, fields.lastIndex)
        val v = fields[i]
        val text = v.text.replaceRange(v.selection.min, v.selection.max, s)
        fields[i] = TextFieldValue(text, TextRange(v.selection.min + s.length))
    }

    ScreenColumn(
        title = stringResource(if (fresh) R.string.lyrics_write else R.string.editor_title),
        onBack = { close() },
        scroll = false,
        bottom = {
            OutlinedButton(onClick = { close() }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) }
            Button(
                onClick = {
                    val texts = fields.map { it.text }
                    onSave(if (original.synced) Edits.applyLines(original, texts) else Edits.applyText(original, texts.single()))
                },
                // A new text of only spaces and empty rows is not lyrics.
                enabled = dirty && (!fresh || fields.any { it.text.isNotBlank() }),
                modifier = Modifier.heightIn(min = TOUCH),
            ) { Text(stringResource(R.string.save)) }
        },
    ) {
        // With the keyboard up while a verse is edited, find/replace and the hint step aside so the verses have room.
        val compact = keyboardOpen && lineFocused
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!compact && !fresh) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(find, { find = it }, label = { Text(stringResource(R.string.find)) }, singleLine = true, modifier = Modifier.aboveKeyboard().weight(1f).onFocusChanged { if (it.isFocused) lineFocused = false })
                OutlinedTextField(repl, { repl = it }, label = { Text(stringResource(R.string.replace_with)) }, singleLine = true, modifier = Modifier.aboveKeyboard().weight(1f).onFocusChanged { if (it.isFocused) lineFocused = false })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.weight(1f).heightIn(min = TOUCH).toggleable(whole, role = Role.Checkbox, onValueChange = { whole = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(whole, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.whole_words))
                }
                FilledTonalButton(
                    onClick = {
                        var n = 0
                        for (i in fields.indices) {
                            val r = ReplaceAll.apply(fields[i].text, find, repl, whole)
                            n += r.count
                            if (r.count > 0) fields[i] = TextFieldValue(r.text)
                        }
                        info = ctx.resources.getQuantityString(R.plurals.replaced_n, n, n)
                    },
                    enabled = find.isNotEmpty(),
                    modifier = Modifier.heightIn(min = TOUCH),
                ) { Text(stringResource(R.string.replace_all)) }
            }
            info?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
          }
            // On a narrow phone the letters go on a second line instead of being squeezed under 56 dp.
            // 3 dp gaps: 10 x 56 dp + 9 x 3 dp = 587 dp, inside the 592 dp tablet column (Ț used to wrap alone).
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LETTERS.forEach { l ->
                    FilledTonalButton(onClick = { insert(l) }, modifier = Modifier.heightIn(min = TOUCH).width(TOUCH)) {
                        Text(l, fontSize = 24.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            if (original.synced) {
                if (!compact) Text(stringResource(R.string.editor_lrc_hint), style = MaterialTheme.typography.bodyLarge)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(original.lines) { i, _ ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = fields[i],
                                onValueChange = { fields[i] = it.copy(text = it.text.replace("\n", " ")) },
                                textStyle = MaterialTheme.typography.titleLarge.copy(fontSize = fontSp.coerceAtLeast(24).sp, lineHeight = (fontSp.coerceAtLeast(24) * 1.25f).sp),
                                modifier = Modifier.aboveKeyboard().weight(1f).onFocusChanged { if (it.isFocused) { focused = i; lineFocused = true } },
                            )
                        }
                    }
                }
            } else {
                if (fresh && !compact) Text(stringResource(R.string.editor_write_hint), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = fields[0],
                    onValueChange = { fields[0] = it },
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontSize = fontSp.coerceAtLeast(24).sp, lineHeight = (fontSp.coerceAtLeast(24) * 1.25f).sp),
                    modifier = Modifier.aboveKeyboard().weight(1f).fillMaxWidth().testTag("editor-text").onFocusChanged { if (it.isFocused) { focused = 0; lineFocused = true } },
                )
            }
        }
    }
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton({ askDiscard = false; onClose() }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.discard)) } },
            dismissButton = { TextButton({ askDiscard = false }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.keep_editing)) } },
        )
    }
}
