package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.player.PlayMode
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize

/** Owner, 2026-12-09: "Redare automată" and "La finalul piesei", as two buttons at the top of the player. */
data class PlaybackUi(
    val autoPlay: Boolean,
    val mode: PlayMode,
    /** Turns "Redare automată" over, from the stored value (two quick taps count twice). */
    val onAutoPlay: () -> Unit,
    /** Moves "La finalul piesei" to the next mode, from the stored value. */
    val onMode: () -> Unit,
    /** Each button can be hidden from Setări → Redare (owner, 2026-12-09). */
    val showAuto: Boolean = true,
    val showMode: Boolean = true,
)

private fun PlayMode.icon(): ImageVector = when (this) {
    PlayMode.NEXT -> Icons.AutoMirrored.Filled.PlaylistPlay
    PlayMode.REPEAT_ONE -> Icons.Filled.RepeatOne
    PlayMode.SHUFFLE -> Icons.Filled.Shuffle
    PlayMode.CURRENT_ONLY -> Icons.Filled.StopCircle
}

private fun PlayMode.word(): Int = when (this) {
    PlayMode.NEXT -> R.string.mode_word_next
    PlayMode.REPEAT_ONE -> R.string.mode_word_repeat
    PlayMode.SHUFFLE -> R.string.mode_word_shuffle
    PlayMode.CURRENT_ONLY -> R.string.mode_word_current
}

/** The whole name of a mode, as in Settings. */
internal fun PlayMode.title(): Int = when (this) {
    PlayMode.NEXT -> R.string.play_mode_next
    PlayMode.REPEAT_ONE -> R.string.play_mode_repeat
    PlayMode.SHUFFLE -> R.string.play_mode_shuffle
    PlayMode.CURRENT_ONLY -> R.string.play_mode_current
}

private val PAD = 14.dp
private val GAP = 8.dp

/**
 * The width of each button with its word, measured at the real text size: the widest word of its states, so a
 * tap never changes the button's size.
 */
data class ToggleWidths(val auto: Dp, val mode: Dp) {
    /** The buttons shown, with their words, and the gap after each. */
    val words: Dp get() = auto + mode + GAP * listOf(auto, mode).count { it > 0.dp }

    /** Only the buttons [p] shows (a hidden one takes no room). */
    fun of(p: PlaybackUi) = ToggleWidths(if (p.showAuto) auto else 0.dp, if (p.showMode) mode else 0.dp)
}

@Composable
fun rememberToggleWidths(): ToggleWidths {
    val ui = LocalUiSize.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val ctx = LocalContext.current
    // The style the button's text really has (labelLarge: medium weight, letter spacing), at the app's size.
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = ui.label)
    return remember(ui, density, style) {
        fun widest(ids: List<Int>): Dp = with(density) {
            ids.maxOf { measurer.measure(ctx.getString(it), style, maxLines = 1).size.width }.toDp()
        } + ui.icon + PAD * 2 + GAP + 2.dp
        ToggleWidths(
            widest(listOf(R.string.auto_word_on, R.string.auto_word_off)),
            widest(PlayMode.entries.map { it.word() }),
        )
    }
}

/** The two buttons without their words (a Material button is at least 58 dp wide), and the gap after them. */
internal fun togglesIconsWidth(btn: Dp, n: Int = 2) = (maxOf(btn, 58.dp) + GAP) * n

/**
 * [words]: the short word next to each icon (where the row has room); without it the icon alone, and its whole
 * name for a screen reader. Each tap tells the new state in a sentence ([onSaid]).
 */
@Composable
fun PlaybackToggles(p: PlaybackUi, words: Boolean, widths: ToggleWidths, onSaid: (String) -> Unit) {
    if (p.showAuto) {
        val auto = if (p.autoPlay) R.string.auto_word_on else R.string.auto_word_off
        val autoSaid = stringResource(if (p.autoPlay) R.string.auto_said_off else R.string.auto_said_on)
        Toggle(
            if (p.autoPlay) Icons.Filled.PlayCircle else Icons.Filled.PauseCircle, stringResource(auto),
            stringResource(R.string.auto_desc, stringResource(auto)), words, widths.auto,
        ) { p.onAutoPlay(); onSaid(autoSaid) }
        Spacer(Modifier.width(GAP))
    }
    if (p.showMode) {
        val next = p.mode.following()
        val modeSaid = stringResource(R.string.mode_said, stringResource(next.title()))
        Toggle(
            p.mode.icon(), stringResource(p.mode.word()),
            stringResource(R.string.mode_said, stringResource(p.mode.title())), words, widths.mode,
        ) { p.onMode(); onSaid(modeSaid) }
        Spacer(Modifier.width(GAP))
    }
}

@Composable
private fun Toggle(icon: ImageVector, word: String, whole: String, words: Boolean, wide: Dp, onClick: () -> Unit) {
    val ui = LocalUiSize.current
    val btn = maxOf(TOUCH, ui.button)
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = btn).widthIn(min = if (words) wide else btn).semantics { contentDescription = whole },
        contentPadding = PaddingValues(horizontal = if (words) PAD else 0.dp),
    ) {
        Icon(icon, null, Modifier.size(ui.icon))
        if (words) {
            Spacer(Modifier.width(GAP))
            Text(word, fontSize = ui.label, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * The sentence after a tap, large and readable, for a few seconds. Drawn, not a Surface: taps go through it to the
 * buttons under it (review 2026-12-09), and a screen reader reads it out.
 */
@Composable
fun SaidBanner(text: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Text(
        text, fontSize = 20.sp, textAlign = TextAlign.Center, color = colors.inverseOnSurface,
        modifier = modifier.padding(16.dp).widthIn(max = 720.dp)
            .shadow(6.dp, shape).background(colors.inverseSurface, shape)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
