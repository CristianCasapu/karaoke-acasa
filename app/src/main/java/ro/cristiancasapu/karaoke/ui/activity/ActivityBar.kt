package ro.cristiancasapu.karaoke.ui.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.ui.TOUCH

/** "Caut versurile · Lumenar - Zefirul · 37/412": what runs now; a touch opens the activity panel. */
fun Task.line(): String = buildString {
    append(label)
    if (done != null && total != null && total > 0) append(" · $done/$total")
}

@Composable
fun ActivityBar(running: List<Task>, onOpen: () -> Unit) {
    val first = running.firstOrNull() ?: return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = TOUCH).clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Column(Modifier.weight(1f)) {
                Text(first.line(), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                first.detail?.let { Text(it, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (running.size > 1) Text(stringResource(R.string.activity_more, running.size - 1), fontSize = 18.sp)
        }
    }
}

/**
 * The spinner on top, the screen under it, the result toast below it: the toast takes its own room, so it never
 * covers the player's buttons on a phone (plan reparații D2); the screen gives way while it shows.
 */
@Composable
fun ActivityFrame(
    running: List<Task>,
    toast: Done?,
    onOpen: () -> Unit,
    onAction: (DoneAction) -> Unit,
    onDismiss: () -> Unit,
    showBar: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // The library shows what runs as a spinner in its own top row (spec 5.5); the other screens keep the bar.
            if (showBar) ActivityBar(running, onOpen)
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            if (toast != null) {
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { DoneToast(toast, onAction, onDismiss) }
            }
        }
    }
}
