package ro.cristiancasapu.karaoke.ui.cleanup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.ui.TOUCH

/** First time (spec 5.7): "Curăță numele: 412 fișiere de pus în ordine" with "Pornește"; the owner picks the moment. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CleanupBanner(count: Int, onStart: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.cleanup_banner, count), fontSize = 20.sp, modifier = Modifier.align(Alignment.CenterVertically))
            Button(onClick = onStart, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cleanup_start), fontSize = 18.sp) }
        }
    }
}
