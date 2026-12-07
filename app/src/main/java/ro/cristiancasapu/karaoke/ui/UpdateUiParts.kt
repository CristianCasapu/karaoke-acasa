package ro.cristiancasapu.karaoke.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.update.ShareApp
import ro.cristiancasapu.karaoke.update.InstallEvents
import ro.cristiancasapu.karaoke.update.UpdateInstaller
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private fun installOrAskPermission(ctx: Context, scope: CoroutineScope, u: UpdateUi.Ready, onNeedPermission: () -> Unit) {
    if (InstallEvents.state.value == InstallEvents.State.Installing) return
    if (UpdateInstaller.canInstall(ctx)) {
        scope.launch { UpdateInstaller.install(ctx, u.apk) }
    } else {
        onNeedPermission()
        ctx.startActivity(UpdateInstaller.permissionIntent(ctx))
    }
}

@Composable
fun UpdateBanner(vm: AppViewModel) {
    val u by vm.update.collectAsState()
    val dismissed by vm.bannerDismissed.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var needPerm by remember { mutableStateOf(false) }
    InstallFailure()
    if (dismissed) return
    // Downloaded: one big question, one tap (Android always asks the owner before installing).
    (u as? UpdateUi.Ready)?.let { ready ->
        AlertDialog(
            onDismissRequest = { vm.bannerDismissed.value = true },
            title = { Text(stringResource(R.string.update_ready_title, ready.release.version), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(stringResource(R.string.update_ready_body), style = MaterialTheme.typography.titleMedium) },
            confirmButton = {
                Button({ installOrAskPermission(ctx, scope, ready) { needPerm = true } }, Modifier.heightIn(min = TOUCH)) {
                    Text(stringResource(R.string.install_now), style = MaterialTheme.typography.titleMedium)
                }
            },
            dismissButton = { TextButton({ vm.bannerDismissed.value = true }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.later)) } },
        )
        if (needPerm) MessageDialog(stringResource(R.string.update_need_permission)) { needPerm = false }
        return
    }
    val (text, rel) = when (val s = u) {
        is UpdateUi.Available -> stringResource(R.string.update_available, s.release.version) to s
        is UpdateUi.Downloading -> stringResource(R.string.update_downloading, s.percent) to s
        is UpdateUi.Ready -> stringResource(R.string.update_available, s.release.version) to s
        else -> return
    }
    Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            when (rel) {
                is UpdateUi.Available -> Button({ vm.download(rel.release) }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.update_now)) }
                is UpdateUi.Ready -> Button({ installOrAskPermission(ctx, scope, rel) { needPerm = true } }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.update_now)) }
                else -> {}
            }
            TextButton({ vm.bannerDismissed.value = true }, Modifier.heightIn(min = TOUCH)) {
                Text(stringResource(R.string.later), color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
    if (needPerm) MessageDialog(stringResource(R.string.update_need_permission)) { needPerm = false }
}

@Composable
fun UpdateSection(vm: AppViewModel, auto: Boolean) {
    val u by vm.update.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var needPerm by remember { mutableStateOf(false) }
    val installing by InstallEvents.state.collectAsState()
    if (installing == InstallEvents.State.Installing) Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.titleMedium)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider()
        SectionTitle(stringResource(R.string.updates))
        AutoUpdateRow(auto) { vm.setAutoUpdate(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ vm.checkUpdates(manual = true) }, Modifier.heightIn(min = TOUCH), enabled = u !is UpdateUi.Checking && u !is UpdateUi.Downloading) {
                Text(stringResource(R.string.check_updates))
            }
            when (val s = u) {
                is UpdateUi.Available -> Button({ vm.download(s.release) }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.update_now)) }
                is UpdateUi.Ready -> Button({ installOrAskPermission(ctx, scope, s) { needPerm = true } }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.update_now)) }
                else -> {}
            }
        }
        when (val s = u) {
            is UpdateUi.UpToDate -> Text(stringResource(R.string.up_to_date, s.version), style = MaterialTheme.typography.titleMedium)
            is UpdateUi.Available -> Text(stringResource(R.string.update_available, s.release.version), style = MaterialTheme.typography.titleMedium)
            is UpdateUi.Ready -> Text(stringResource(R.string.update_available, s.release.version), style = MaterialTheme.typography.titleMedium)
            is UpdateUi.Downloading -> {
                Text(stringResource(R.string.update_downloading, s.percent), style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
            is UpdateUi.Failed -> Text(s.message, style = MaterialTheme.typography.titleMedium)
            else -> {}
        }
        ShareButton(vm)
    }
    if (needPerm) MessageDialog(stringResource(R.string.update_need_permission)) { needPerm = false }
}

/** "Trimite aplicația": link to the latest version, or the APK file, through the Android share sheet. */
@Composable
fun ShareButton(vm: AppViewModel) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Button({ open = true }, Modifier.heightIn(min = TOUCH)) {
        Icon(Icons.Filled.Share, null)
        Text("  " + stringResource(R.string.share_app), style = MaterialTheme.typography.titleMedium)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.share_app)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ open = false; ctx.startActivity(ShareApp.chooser(ctx, ShareApp.linkIntent(ctx))) }, Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                        Text(stringResource(R.string.share_link), style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton({
                        open = false
                        val (apk, version) = vm.apkToShare()
                        runCatching { ctx.startActivity(ShareApp.chooser(ctx, ShareApp.apkIntent(ctx, apk, version))) }
                    }, Modifier.fillMaxWidth().heightIn(min = TOUCH)) {
                        Text(stringResource(R.string.share_apk), style = MaterialTheme.typography.titleMedium)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ open = false }, Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun InstallFailure() {
    val st by InstallEvents.state.collectAsState()
    if (st == InstallEvents.State.Failed) MessageDialog(stringResource(R.string.install_failed)) { InstallEvents.state.value = InstallEvents.State.Idle }
}

/** The "Actualizări automate" switch with its label. */
@Composable
fun AutoUpdateRow(auto: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = TOUCH).toggleable(value = auto, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.auto_update), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(auto, null)
    }
}
