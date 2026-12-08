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
import ro.cristiancasapu.karaoke.settings.Prefs

@Composable
fun SettingsScreen(
    prefs: Prefs,
    onBack: () -> Unit,
    onSaveServer: (String, String) -> Unit,
    onCheck: suspend (String, String) -> String,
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
) {
    BackHandler(onBack = onBack)
    var url by remember { mutableStateOf(prefs.apiUrl) }
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ScreenColumn(title = stringResource(R.string.settings), onBack = onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ---- Aspect: first, so a crowded screen can be fixed from the top of Settings ----
            SectionTitle(stringResource(R.string.aspect_title))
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
            val now = (playerShare(share.toInt(), btn, conf.screenWidthDp.dp, conf.screenHeightDp.dp) * 100).toInt()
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
            HorizontalDivider()
            SectionTitle(stringResource(R.string.settings_server_title))
            OutlinedTextField(
                url, { url = it },
                label = { Text(stringResource(R.string.api_url)) },
                placeholder = { Text(stringResource(R.string.api_url_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.aboveKeyboard().fillMaxWidth(),
            )
            OutlinedTextField(
                token, { token = it },
                label = { Text(stringResource(R.string.api_token)) },
                supportingText = { if (prefs.hasToken) Text(stringResource(R.string.api_token_set)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.aboveKeyboard().fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onSaveServer(url, token); token = "" }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.save)) }
                OutlinedButton(
                    onClick = { checking = true; scope.launch { result = onCheck(url, token); checking = false } },
                    enabled = url.isNotBlank() && !checking,
                    modifier = Modifier.heightIn(min = TOUCH),
                ) { Text(stringResource(R.string.test_connection)) }
            }
            result?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            HorizontalDivider()
            SectionTitle(stringResource(R.string.settings_playback_title))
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
            SectionTitle(stringResource(R.string.music_folders))
            prefs.musicRoots.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(r, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (prefs.musicRoots.size > 1) {
                        OutlinedButton(onClick = { onRemoveRoot(r) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.remove_folder)) }
                    }
                }
            }
            OutlinedButton(onClick = onAddRoot, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.add_folder)) }
            extra()
        }
    }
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
