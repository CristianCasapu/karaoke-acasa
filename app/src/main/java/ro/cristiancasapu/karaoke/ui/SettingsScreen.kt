package ro.cristiancasapu.karaoke.ui

import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import ro.cristiancasapu.karaoke.settings.lyricsShareClamp
import ro.cristiancasapu.karaoke.ui.theme.UiStep
import ro.cristiancasapu.karaoke.player.PlayMode

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.Spacer

import androidx.compose.ui.semantics.Role

import androidx.compose.material3.RadioButton

import androidx.compose.foundation.selection.selectableGroup

import androidx.compose.foundation.selection.selectable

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.testTag
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.FoundFolder
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import ro.cristiancasapu.karaoke.settings.Prefs

/** The themes of Settings (owner, 2026-12-09), in this order. */
enum class SettingsSection(@androidx.annotation.StringRes val title: Int) {
    LIBRARY(R.string.settings_section_library),
    PLAYBACK(R.string.settings_playback_title),
    LOOK(R.string.aspect_title),
    SERVER(R.string.settings_section_server),
    UPDATES(R.string.settings_section_updates),
}

/** What "Salvează" did with a premium key: [saved] only when the server accepted it (owner, 2026-12-09). */
data class KeySaveUi(val saved: Boolean, val message: String)

/** Setări → Biblioteca: the chosen folders with their songs, the folders found and not chosen yet. */
data class FoldersUi(
    val chosen: List<FoundFolder> = emptyList(),
    val found: List<FoundFolder> = emptyList(),
    val onAdd: (File) -> Unit = {},
    val onRescan: () -> Unit = {},
)

@Composable
fun SettingsScreen(
    prefs: Prefs,
    onBack: () -> Unit,
    /** "Verifică legătura" with the built-in server and the key typed (empty: the saved or built-in one). */
    onCheck: suspend (String) -> String,
    onFont: (Int) -> Unit,
    onAddRoot: () -> Unit,
    onRemoveRoot: (String) -> Unit,
    extra: @Composable () -> Unit = {},
    onPlayMode: (PlayMode) -> Unit = {},
    onUiSize: (ro.cristiancasapu.karaoke.ui.theme.UiStep) -> Unit = {},
    onLyricsShare: (Int) -> Unit = {},
    /** #41: the step every song plays at unless the player gave it its own. */
    onTransposeGeneral: (Int) -> Unit = {},
    /** Owner, 2026-12-08: the karaoke switch (the same one as in the song's menu) and auto-play. */
    onKaraoke: (Boolean) -> Unit = {},
    onAutoPlay: (Boolean) -> Unit = {},
    /** The theme to open: Redare from the player, Biblioteca from the library (owner, 2026-12-09). */
    start: SettingsSection? = null,
    folders: FoldersUi = FoldersUi(),
    /** Checks a premium API key, then saves it if good (owner, 2026-12-09); the address is built in and not shown. */
    onSaveKey: suspend (String) -> KeySaveUi = { KeySaveUi(false, "") },
    /** Shows or hides one of the player's buttons (owner, 2026-12-09). */
    onButton: (ro.cristiancasapu.karaoke.player.PlayerButton, Boolean) -> Unit = { _, _ -> },
) {
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var open by rememberSaveable(start) { mutableStateOf(start) }
    val body: @Composable ColumnScope.(SettingsSection) -> Unit = { section ->
        when (section) {
            SettingsSection.LIBRARY -> LibraryFolders(prefs, folders, onAddRoot, onRemoveRoot)
            SettingsSection.LOOK -> {
                Text(stringResource(R.string.ui_size_title), style = MaterialTheme.typography.titleMedium)
                Column(Modifier.selectableGroup()) {
                    listOf(
                        UiStep.SMALL to R.string.ui_size_small,
                        UiStep.MEDIUM to R.string.ui_size_medium,
                        UiStep.LARGE to R.string.ui_size_large,
                        UiStep.XLARGE to R.string.ui_size_xlarge,
                    ).forEach { (step, label) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = TOUCH)
                                .selectable(selected = prefs.uiSize == step, onClick = { onUiSize(step) }, role = Role.RadioButton),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = prefs.uiSize == step, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                var share by remember(prefs.lyricsShare) { mutableStateOf(prefs.lyricsShare.toFloat()) }
                Text(stringResource(R.string.lyrics_share, share.toInt()), style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = share,
                    onValueChange = { share = lyricsShareClamp(it.toInt()).toFloat() },
                    onValueChangeFinished = { onLyricsShare(share.toInt()) },
                    valueRange = Prefs.LYRICS_SHARE_MIN.toFloat()..Prefs.LYRICS_SHARE_MAX.toFloat(),
                    steps = (Prefs.LYRICS_SHARE_MAX - Prefs.LYRICS_SHARE_MIN) / 5 - 1,
                )
                // Spec 5.1: when the player's buttons need more room on this screen, say what the lyrics really get.
                val conf = androidx.compose.ui.platform.LocalConfiguration.current
                val btn = maxOf(TOUCH, ro.cristiancasapu.karaoke.ui.theme.LocalUiSize.current.button)
                val now = (playerShare(share.toInt(), btn, conf.screenWidthDp.dp, conf.screenHeightDp.dp,
                    hasVolume = ro.cristiancasapu.karaoke.player.PlayerButton.VOLUME !in prefs.hiddenButtons, hidden = prefs.hiddenButtons) * 100).toInt()
                if (now < share.toInt()) {
                    Text(stringResource(R.string.lyrics_share_now, now), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.text_size, prefs.fontSp), style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = prefs.fontSp.toFloat(),
                    onValueChange = { onFont(it.toInt()) },
                    valueRange = Prefs.FONT_MIN.toFloat()..Prefs.FONT_MAX.toFloat(),
                    steps = (Prefs.FONT_MAX - Prefs.FONT_MIN) / Prefs.FONT_STEP - 1,
                )
                Text(stringResource(R.string.text_preview), fontSize = prefs.fontSp.sp, lineHeight = (prefs.fontSp * 1.25f).sp)
            }
            SettingsSection.PLAYBACK -> {
                SwitchRow("set-karaoke", R.string.settings_karaoke, R.string.settings_karaoke_hint, prefs.karaoke, onKaraoke)
                SwitchRow("set-autoplay", R.string.settings_autoplay, R.string.settings_autoplay_hint, prefs.autoPlay, onAutoPlay)
                HorizontalDivider()
                SectionTitle(stringResource(R.string.play_mode_title))
                Column(Modifier.selectableGroup()) {
                    listOf(
                        PlayMode.NEXT to R.string.play_mode_next,
                        PlayMode.REPEAT_ONE to R.string.play_mode_repeat,
                        PlayMode.SHUFFLE to R.string.play_mode_shuffle,
                        PlayMode.CURRENT_ONLY to R.string.play_mode_current,
                    ).forEach { (m, label) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = TOUCH)
                                .selectable(selected = prefs.playMode == m, onClick = { onPlayMode(m) }, role = Role.RadioButton),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = prefs.playMode == m, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                HorizontalDivider()
                SectionTitle(stringResource(R.string.transpose_general_title))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val g = prefs.transposeGeneral
                    TouchIconButton(
                        Icons.Filled.Remove, stringResource(R.string.transpose_general_lower),
                        { onTransposeGeneral(g - 1) }, enabled = g > ro.cristiancasapu.karaoke.settings.Transpose.MIN,
                    )
                    SteadyLabel(
                        stringResource(R.string.transpose_general, transposeLabel(g)),
                        stringResource(R.string.transpose_general, transposeLabel(0)), Modifier.padding(horizontal = 12.dp),
                    )
                    TouchIconButton(
                        Icons.Filled.Add, stringResource(R.string.transpose_general_higher),
                        { onTransposeGeneral(g + 1) }, enabled = g < ro.cristiancasapu.karaoke.settings.Transpose.MAX,
                    )
                }
                Text(stringResource(R.string.transpose_general_hint), style = MaterialTheme.typography.bodyLarge)
                HorizontalDivider()
                PlayerButtonsChoice(prefs.hiddenButtons, onButton)
            }
            SettingsSection.SERVER -> {
                SectionTitle(stringResource(R.string.settings_server_title))
                OutlinedTextField(
                    token, { token = it },
                    label = { Text(stringResource(R.string.api_token)) },
                    supportingText = { Text(stringResource(if (prefs.premiumKey) R.string.api_token_set else R.string.api_token_hint)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.aboveKeyboard().fillMaxWidth().testTag("api-key"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            checking = true
                            scope.launch { val r = onSaveKey(token); result = r.message; if (r.saved) token = ""; checking = false }
                        },
                        enabled = token.isNotBlank() && !checking, modifier = Modifier.heightIn(min = TOUCH),
                    ) {
                        Text(stringResource(R.string.save))
                    }
                    OutlinedButton(
                        onClick = { checking = true; scope.launch { result = onCheck(token); checking = false } },
                        enabled = !checking, modifier = Modifier.heightIn(min = TOUCH),
                    ) { Text(stringResource(R.string.check_server)) }
                }
                result?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            }
            SettingsSection.UPDATES -> extra()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Like the library: two panes when the screen is wide and tall enough, else the list, then one theme.
        val wide = maxWidth >= 720.dp && maxHeight >= 480.dp
        if (wide) {
            BackHandler(onBack = onBack)
            val shown = open ?: SettingsSection.LIBRARY
            ScreenColumn(
                title = stringResource(R.string.settings), onBack = onBack, scroll = false,
                contentMaxWidth = SETTINGS_LIST_WIDTH + SCREEN_MAX_WIDTH + 24.dp, contentTag = "settings-panes",
            ) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.width(SETTINGS_LIST_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        SettingsSection.entries.forEach { s -> SectionRow(s, s == shown) { open = s } }
                    }
                    Column(
                        Modifier.weight(1f).widthIn(max = SCREEN_MAX_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState())
                            .testTag("screen-content"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { body(shown) }
                }
            }
        } else {
            val back = { if (open != null) open = null else onBack() }
            BackHandler(onBack = back)
            val cur = open
            ScreenColumn(title = stringResource(cur?.title ?: R.string.settings), onBack = back) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (cur == null) SettingsSection.entries.forEach { s -> SectionRow(s, false) { open = s } } else body(cur)
                }
            }
        }
    }
}

private val SETTINGS_LIST_WIDTH = 280.dp

/** Settings open on Redare from the player, on Biblioteca from anywhere else (owner, 2026-12-09). */
fun settingsStartFor(from: Screen): SettingsSection = if (from == Screen.Player) SettingsSection.PLAYBACK else SettingsSection.LIBRARY

/** One theme in the list of Settings: the whole row opens it (≥ 56 dp); the open one is marked like the library's current folder. */
@Composable
private fun SectionRow(s: SettingsSection, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = TOUCH)
            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(s.title), style = MaterialTheme.typography.titleLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Setări → Biblioteca (owner, 2026-12-09): the chosen folders, each with its songs and "Scoate" while another one
 * stays (the files are not touched); the folders found and not chosen, with "Adaugă"; any other folder by hand.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryFolders(prefs: Prefs, folders: FoldersUi, onAddRoot: () -> Unit, onRemoveRoot: (String) -> Unit) {
    val chosen = folders.chosen.ifEmpty { prefs.musicRoots.map { FoundFolder(File(it), -1) } }
    SectionTitle(stringResource(R.string.music_folders))
    chosen.forEach { f ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FolderLabel(f, Modifier.weight(1f))
            if (chosen.size > 1) {
                OutlinedButton(onClick = { onRemoveRoot(f.dir.path) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.remove_folder)) }
            }
        }
    }
    val dirs = chosen.map { it.dir }.toSet()
    val more = folders.found.filter { it.dir !in dirs }
    if (more.isNotEmpty()) {
        HorizontalDivider()
        SectionTitle(stringResource(R.string.found_on_device))
        more.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FolderLabel(f, Modifier.weight(1f))
                OutlinedButton(onClick = { folders.onAdd(f.dir) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.found_add)) }
            }
        }
    }
    HorizontalDivider()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onAddRoot, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.add_folder)) }
        OutlinedButton(onClick = folders.onRescan, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.scan_again)) }
    }
}

/**
 * Setări → Redare → "Butoanele playerului" (owner, 2026-12-09): each button shown or hidden, in the player's order;
 * Play, the seek bar, back and ⋮ always stay.
 */
@Composable
private fun PlayerButtonsChoice(hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton>, onButton: (ro.cristiancasapu.karaoke.player.PlayerButton, Boolean) -> Unit) {
    SectionTitle(stringResource(R.string.buttons_title))
    ro.cristiancasapu.karaoke.player.PlayerButton.entries.forEach { b ->
        val shown = b !in hidden
        Row(
            Modifier.fillMaxWidth().heightIn(min = TOUCH)
                .toggleable(shown, role = Role.Checkbox, onValueChange = { onButton(b, it) }).testTag("btn-" + b.name),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Checkbox(checked = shown, onCheckedChange = null)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(b.label()), style = MaterialTheme.typography.titleMedium)
        }
    }
    Text(stringResource(R.string.buttons_always), style = MaterialTheme.typography.bodyLarge)
}

private fun ro.cristiancasapu.karaoke.player.PlayerButton.label(): Int = when (this) {
    ro.cristiancasapu.karaoke.player.PlayerButton.PREVIOUS -> R.string.previous
    ro.cristiancasapu.karaoke.player.PlayerButton.RESTART -> R.string.restart
    ro.cristiancasapu.karaoke.player.PlayerButton.BACK10 -> R.string.back10
    ro.cristiancasapu.karaoke.player.PlayerButton.FWD10 -> R.string.fwd10
    ro.cristiancasapu.karaoke.player.PlayerButton.NEXT -> R.string.next
    ro.cristiancasapu.karaoke.player.PlayerButton.AUTOPLAY -> R.string.button_autoplay
    ro.cristiancasapu.karaoke.player.PlayerButton.END_MODE -> R.string.button_end_mode
    ro.cristiancasapu.karaoke.player.PlayerButton.VOLUME -> R.string.button_volume
    ro.cristiancasapu.karaoke.player.PlayerButton.RATING -> R.string.button_rating
}

/** One switch of Settings: the whole row is the touch target; the hint says what "off" means. */
@Composable
private fun SwitchRow(tag: String, label: Int, hint: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = TOUCH).toggleable(checked, role = Role.Switch, onValueChange = onChange).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(hint), style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
