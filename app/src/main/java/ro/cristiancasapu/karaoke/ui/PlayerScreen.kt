package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Spacer

import androidx.compose.material.icons.filled.Settings

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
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
    onSettings: () -> Unit = {},
    manualGuess: () -> ro.cristiancasapu.karaoke.lyrics.TitleGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "") },
    onManualSearch: (String?, String) -> Unit = { _, _ -> },
    versions: VersionActions = VersionActions(),
    info: ro.cristiancasapu.karaoke.meta.SongInfo? = null,
    volume: ro.cristiancasapu.karaoke.player.VolumeLevel? = null,
    onVolume: (Int) -> Unit = {},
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
    // A transparent Surface would keep the default black text: say the colors of the dark stage explicitly.
    Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF3A1428), Color(0xFF1A0A12), Color(0xFF12070D))))
                .safeDrawingPadding(),
        ) {
            val wide = maxWidth > maxHeight
            val tall = maxHeight >= 560.dp
            // Big cover only where it still leaves a real square once the controls fit.
            val big = wide && maxHeight >= 640.dp
            val panel: @Composable (Modifier) -> Unit = { m ->
                LyricsPanel(lyrics, fontSp, karaoke, current, onFontChange, onKaraokeChange, onSearchAgain, onEdit, m, manualGuess, onManualSearch, versions)
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    // A phone held sideways is too short for the cover: the controls come first.
                    Controls(now, player, position, { position = it }, onBack, onSettings, Modifier.weight(if (tall) 0.4f else 0.5f).fillMaxHeight(), big = big, info = info, volume = volume, onVolume = onVolume)
                    panel(Modifier.weight(if (tall) 0.6f else 0.5f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Controls(now, player, position, { position = it }, onBack, onSettings, Modifier.fillMaxWidth(), big = false, info = info, volume = volume, onVolume = onVolume)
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
    onSettings: () -> Unit,
    modifier: Modifier,
    big: Boolean,
    info: ro.cristiancasapu.karaoke.meta.SongInfo? = null,
    volume: ro.cristiancasapu.karaoke.player.VolumeLevel? = null,
    onVolume: (Int) -> Unit = {},
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(modifier) {
    val pad = if (big) 24.dp else 12.dp
    // Five round buttons (play is 1.3 times bigger) must fit side by side: smaller ones on a narrow side.
    val btn: Dp = minOf(if (big) 72.dp else 56.dp, (maxWidth - pad * 2 - 8.dp) / 5.5f).coerceAtLeast(44.dp)
    Column(
        // Big: nothing scrolls, the cover takes what is left; otherwise the column scrolls if it must.
        (if (big) Modifier.fillMaxSize() else Modifier.fillMaxWidth().verticalScroll(rememberScrollState()))
            .padding(horizontal = pad, vertical = if (big) 16.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (big) 14.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.size(TOUCH)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), Modifier.size(32.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSettings, modifier = Modifier.size(TOUCH)) {
                Icon(Icons.Filled.Settings, stringResource(R.string.settings), Modifier.size(32.dp))
            }
        }
        if (big) {
            // The cover found for the song (Task 15), else the app's gradient.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CoverArt(
                    now.path?.let { java.io.File(it) },
                    Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true), 28.dp, 96.dp, maxPx = 720,
                )
            }
        }
        val albumLine = listOfNotNull(info?.album, info?.year?.toString()).joinToString(" · ").ifEmpty { null }
        if (big) {
            Text(
                now.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Text(now.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            albumLine?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
        } else {
            // Short or narrow: a small cover beside the title keeps the room for the lyrics.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CoverArt(now.path?.let { java.io.File(it) }, Modifier.size(64.dp), 16.dp, 32.dp, maxPx = 192)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(now.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(now.artist ?: stringResource(R.string.unknown_artist), albumLine).joinToString(" · "),
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val dur = now.durationMs.coerceAtLeast(1)
        val seek = @Composable { m: Modifier ->
            Slider(
                value = if (dragging) dragValue else (position.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = { val ms = (dragValue * dur).toLong(); player.seekTo(ms); onSeek(ms); dragging = false },
                modifier = m,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f)),
            )
        }
        if (big) {
            seek(Modifier)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position), style = MaterialTheme.typography.titleMedium)
                Text(formatTime(now.durationMs), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            // Short screens: the times sit beside the bar, so the volume row still fits without scrolling.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatTime(position), style = MaterialTheme.typography.titleMedium)
                seek(Modifier.weight(1f))
                Text(formatTime(now.durationMs), style = MaterialTheme.typography.titleMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Tonal(Icons.Filled.SkipPrevious, R.string.previous, btn, now.hasPrevious) { player.previous() }
            Tonal(Icons.Filled.Replay10, R.string.back10, btn) { player.back10() }
            FilledIconButton(
                onClick = { player.toggle() },
                modifier = Modifier.size(btn * 1.3f),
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
        volume?.let { VolumeBar(it, onSet = onVolume) }
    }
    }
}

@Composable
private fun Tonal(icon: ImageVector, label: Int, size: Dp, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size)) {
        Icon(icon, stringResource(label), Modifier.size(size * 0.6f))
    }
}
