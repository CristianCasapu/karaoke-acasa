package ro.cristiancasapu.karaoke.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.BuildConfig
import ro.cristiancasapu.karaoke.R

/** "Despre": the dedication for Paul Untaru, then the credits. Shown once at the first start too. */
@Composable
fun AboutScreen(firstTime: Boolean, onClose: () -> Unit, extra: @Composable () -> Unit = {}) {
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!firstTime) {
                Row(Modifier.fillMaxWidth()) {
                    IconButton(onClick = onClose, modifier = Modifier.size(TOUCH)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up)) }
                }
            }
            Icon(Icons.Filled.Favorite, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.dedication_title), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.dedication_body),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 720.dp),
            )
            Text(stringResource(R.string.dedication_sign), style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic)
            if (firstTime) {
                Button(onClick = onClose, modifier = Modifier.heightIn(min = TOUCH)) {
                    Text(stringResource(R.string.continue_), style = MaterialTheme.typography.titleLarge)
                }
            }
            HorizontalDivider(Modifier.widthIn(max = 720.dp))
            val small = MaterialTheme.typography.bodyLarge
            Text(stringResource(R.string.credits_version, BuildConfig.VERSION_NAME), style = small)
            Text(stringResource(R.string.credits_lyrics), style = small, textAlign = TextAlign.Center)
            Text(stringResource(R.string.credits_diacritics), style = small, textAlign = TextAlign.Center)
            Text(stringResource(R.string.credits_code), style = small, textAlign = TextAlign.Center)
            extra()
        }
    }
}
