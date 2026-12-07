package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.player.VolumeLevel
import kotlin.math.roundToInt

/** Quieter · slider · louder, for the phone's music volume. */
@Composable
fun VolumeBar(v: VolumeLevel, modifier: Modifier = Modifier, onSet: (Int) -> Unit) {
    val max = v.max.coerceAtLeast(1)
    val percent = v.level * 100 / max
    val desc = stringResource(R.string.volume)
    val state = stringResource(R.string.volume_percent, percent)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onSet(v.level - 1) }, enabled = v.level > 0, modifier = Modifier.size(TOUCH)) {
            Icon(Icons.AutoMirrored.Filled.VolumeDown, stringResource(R.string.volume_down), Modifier.size(32.dp))
        }
        Slider(
            value = v.level.toFloat(),
            onValueChange = { if (it.roundToInt() != v.level) onSet(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            steps = (max - 1).coerceAtLeast(0),
            modifier = Modifier.weight(1f).semantics { contentDescription = desc; stateDescription = state },
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
        )
        FilledTonalIconButton(onClick = { onSet(v.level + 1) }, enabled = v.level < max, modifier = Modifier.size(TOUCH)) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, stringResource(R.string.volume_up), Modifier.size(32.dp))
        }
    }
}
