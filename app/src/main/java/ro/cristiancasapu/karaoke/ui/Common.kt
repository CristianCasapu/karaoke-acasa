package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R

val TOUCH = 56.dp

fun formatTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun NameDialog(title: String, label: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> String?) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                label = { Text(label) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } }, modifier = Modifier.aboveKeyboard())
        },
        confirmButton = {
            TextButton(onClick = { error = onOk(text); if (error == null) onDismiss() }, modifier = Modifier.heightIn(min = TOUCH)) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
fun MessageDialog(text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.ok)) } },
    )
}

/**
 * Keeps a focused text field above the keyboard. A field asks to be shown when it gains focus, which is
 * before the keyboard slides up; this asks again once the keyboard is open (and when it grows).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
fun Modifier.aboveKeyboard(): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, ime) {
        if (focused && ime > 0) {
            delay(50)
            requester.bringIntoView()
        }
    }
    bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
}

/** An icon button that looks [ro.cristiancasapu.karaoke.ui.theme.UiSize.button] big but is touched on at least [TOUCH]. */
@androidx.compose.runtime.Composable
fun TouchIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
) {
    val s = ro.cristiancasapu.karaoke.ui.theme.LocalUiSize.current
    val colors = androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(
        modifier
            .size(maxOf(TOUCH, s.button))
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = if (filled) colors.primary else androidx.compose.ui.graphics.Color.Transparent,
            contentColor = if (filled) colors.onPrimary else androidx.compose.material3.LocalContentColor.current,
            modifier = androidx.compose.ui.Modifier.size(s.button).alpha(if (enabled) 1f else 0.38f),
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Icon(icon, label, androidx.compose.ui.Modifier.size(s.icon))
            }
        }
    }
}
