package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.player.CurrentLine
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayerConnection

/** Landscape: controls on the left 40%, lyrics on the right 60%. Portrait: controls above, lyrics below. */
@Composable
fun PlayerScreen(
    now: NowPlaying,
    player: PlayerConnection,
    lyrics: LyricsUi,
    fontSp: Int,
    karaoke: Boolean,
    onBack: () -> Unit,
    onFontChange: (Int) -> Unit,
    onKaraokeChange: (Boolean) -> Unit,
    onSearchAgain: () -> Unit,
    onEdit: () -> Unit,
    manualGuess: () -> ro.cristiancasapu.karaoke.lyrics.TitleGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "") },
    onManualSearch: (String?, String) -> Unit = { _, _ -> },
) {
    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(now.path) {
        while (true) {
            position = player.positionMs
            delay(200)
        }
    }
    val view = LocalView.current
    DisposableEffect(now.playing) {
        view.keepScreenOn = now.playing
        onDispose { view.keepScreenOn = false }
    }
    val synced = (lyrics as? LyricsUi.Shown)?.lyrics?.takeIf { it.synced }
    val current = if (karaoke && synced != null) CurrentLine.index(synced.lines, position) else -1
    // The karaoke stage is always dark: plum to near-black, like the design.
    KaraokeTheme(dark = true) {
    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF3A1428), Color(0xFF1A0A12), Color(0xFF12070D))))
                .safeDrawingPadding(),
        ) {
            val wide = maxWidth > maxHeight
            val panel: @Composable (Modifier) -> Unit = { m ->
                LyricsPanel(lyrics, fontSp, karaoke, current, onFontChange, onKaraokeChange, onSearchAgain, onEdit, m, manualGuess, onManualSearch)
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Controls(now, player, position, { position = it }, onBack, Modifier.weight(0.4f).fillMaxHeight(), big = true)
                    panel(Modifier.weight(0.6f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Controls(now, player, position, { position = it }, onBack, Modifier.fillMaxWidth(), big = false)
                    panel(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
    }
}

@Composable
private fun Controls(
    now: NowPlaying,
    player: PlayerConnection,
    position: Long,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
    big: Boolean,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val btn: Dp = if (big) 72.dp else 60.dp
    Column(
        modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (big) 14.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.size(TOUCH)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), Modifier.size(32.dp))
            }
        }
        if (big) {
            // Cover: the icon's gradient with the title, until real covers arrive (Task 15).
            Box(
                Modifier.fillMaxWidth(0.78f).aspectRatio(1f).clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF9A2554), Color(0xFFFF6F4B)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MusicNote, null, Modifier.fillMaxSize(0.4f), tint = Color.White.copy(alpha = 0.9f))
            }
        }
        Text(
            now.title,
            style = (if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall).copy(fontWeight = FontWeight.Bold),
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(now.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        val dur = now.durationMs.coerceAtLeast(1)
        Slider(
            value = if (dragging) dragValue else (position.toFloat() / dur).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { val ms = (dragValue * dur).toLong(); player.seekTo(ms); onSeek(ms); dragging = false },
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f)),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), style = MaterialTheme.typography.titleMedium)
            Text(formatTime(now.durationMs), style = MaterialTheme.typography.titleMedium)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Tonal(Icons.Filled.SkipPrevious, R.string.previous, btn, now.hasPrevious) { player.previous() }
            Tonal(Icons.Filled.Replay10, R.string.back10, btn) { player.back10() }
            FilledIconButton(
                onClick = { player.toggle() },
                modifier = Modifier.size(btn * 1.35f),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFFBEFEA), contentColor = Color(0xFF2A0F1E)),
            ) {
                Icon(
                    if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (now.playing) R.string.pause else R.string.play),
                    Modifier.size(btn * 0.8f),
                )
            }
            Tonal(Icons.Filled.Forward10, R.string.fwd10, btn) { player.fwd10() }
            Tonal(Icons.Filled.SkipNext, R.string.next, btn, now.hasNext) { player.next() }
        }
    }
}

@Composable
private fun Tonal(icon: ImageVector, label: Int, size: Dp, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size)) {
        Icon(icon, stringResource(label), Modifier.size(size * 0.6f))
    }
}
