package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Stars
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize

/** „Îmi place” (4 stars) and „O iubesc” (5): a lit button removes the rating (spec „Favorite și stele”). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RatingButtons(stars: Int?, modifier: Modifier = Modifier, onRate: (Int?) -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RateButton(R.string.rate_like, Icons.Filled.ThumbUp, Icons.Outlined.ThumbUp, stars == Stars.LIKE) { onRate(if (stars == Stars.LIKE) null else Stars.LIKE) }
        RateButton(R.string.rate_love, Icons.Filled.Favorite, Icons.Filled.FavoriteBorder, stars == Stars.LOVE) { onRate(if (stars == Stars.LOVE) null else Stars.LOVE) }
    }
}

@Composable
private fun RateButton(text: Int, lit: ImageVector, unlit: ImageVector, on: Boolean, onClick: () -> Unit) {
    val ui = LocalUiSize.current
    val m = Modifier.heightIn(min = TOUCH).semantics { selected = on }
    val content: @Composable () -> Unit = {
        Icon(if (on) lit else unlit, null, Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(text), fontSize = ui.label)
    }
    if (on) Button(onClick, m) { content() } else FilledTonalButton(onClick, m) { content() }
}

/** Only „O iubesc”, as one 56 dp heart: where a row of buttons would take the lyrics' room (a phone). */
@Composable
fun LoveToggle(stars: Int?, onRate: (Int?) -> Unit) {
    val on = stars == Stars.LOVE
    IconButton(
        onClick = { onRate(if (on) null else Stars.LOVE) },
        // As big as the buttons next to it (72 dp at „Foarte mari”), never under 56 dp.
        modifier = Modifier.size(maxOf(TOUCH, ro.cristiancasapu.karaoke.ui.theme.LocalUiSize.current.button)).semantics { selected = on },
    ) {
        Icon(if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, stringResource(R.string.rate_love), tint = MaterialTheme.colorScheme.primary)
    }
}

/** „Câte stele are „…”?”, or a plain question when the song has no name to show (plan reparații B8). */
@Composable
fun starsTitle(name: String): String =
    if (name.isBlank()) stringResource(R.string.stars_title_plain) else stringResource(R.string.stars_title, name.trim())

@Composable
private fun starsLabel(n: Int) = pluralStringResource(R.plurals.stars_label, n, n)

/** Five stars under the artist, read as „4 stele din 5”; nothing without a rating. */
@Composable
fun StarsLine(stars: Int?, modifier: Modifier = Modifier) {
    if (stars == null || !Stars.valid(stars)) return
    val label = starsLabel(stars)
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(5) { i ->
            Icon(if (i < stars) Icons.Filled.Star else Icons.Filled.StarBorder, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** „Stele…”: 1–5 stars (64 dp where they fit, never under 56), „Fără stele”, „Renunță”, „Salvează”. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StarsDialog(title: String, initial: Int?, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf(initial?.takeIf { Stars.valid(it) }) }
    // Plan reparații B6: a dialog with narrow margins, so five stars of at least 56 dp fit one row on a 320 dp phone
    // (the platform dialog's 24 dp padding left 248 dp: the stars broke 4 + 1).
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(horizontal = 8.dp).widthIn(max = 560.dp),
        ) {
            // Scrolls with a large font on a phone held sideways, so „Salvează” is always reachable (final review #16).
            // 8 dp at the sides: on a 320 dp phone five 56 dp stars then fit with a few pixels to spare at any density.
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 8.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { heading() })
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Whole pixels per star: a size rounded up could push the fifth star to a second row.
                    val size = with(androidx.compose.ui.platform.LocalDensity.current) { (constraints.maxWidth / 5).toDp() }.coerceIn(TOUCH, 64.dp)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        for (n in 1..5) {
                            val label = starsLabel(n)
                            IconButton(
                                onClick = { chosen = n },
                                modifier = Modifier.size(size).semantics { contentDescription = label; selected = chosen == n },
                            ) {
                                Icon(
                                    if ((chosen ?: 0) >= n) Icons.Filled.Star else Icons.Filled.StarBorder, null,
                                    Modifier.size(size * 0.7f), tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                if ((chosen ?: 0) >= Stars.FAVORITE_MIN) {
                    Text(stringResource(R.string.stars_fav_hint), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 12.dp))
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onSave(null) }, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.stars_none)) }
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { onSave(chosen) }, enabled = chosen != null, modifier = Modifier.heightIn(min = TOUCH)) { Text(stringResource(R.string.save)) }
                }
            }
        }
    }
}
