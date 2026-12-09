package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.platform.testTag
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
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
import androidx.compose.material.icons.filled.Replay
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.player.PlayerButton
import ro.cristiancasapu.karaoke.player.CurrentLine
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayerConnection

/** The lyrics' share of the window: what Settings asks for, less if the player would not fit, never under half. */
/**
 * The share the lyrics get in a [width] × [height] window with buttons of [btn]: sideways the player needs a width
 * (three buttons and the room around them), upright a height ([uprightControlsNeed]). Settings shows it too (spec 5.1).
 */
fun playerShare(requested: Int, btn: Dp, width: Dp, height: Dp, hasVolume: Boolean = true, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet()): Float =
    if (width > height) effectiveShare(requested, btn * 3 + btn * 0.25f + 64.dp, width)
    else effectiveShare(requested, uprightControlsNeed(btn, width - CONTROLS_PAD * 2, hasVolume, hidden), height)

fun effectiveShare(requested: Int, playerNeed: Dp, total: Dp): Float =
    minOf(requested / 100f, 1f - playerNeed / total).coerceAtLeast(0.5f)

/** Spec 5.3: the lyrics on top (upright) or on the left (sideways) with their share, nothing over them; the player below or beside. */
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
    lyricsShare: Int = ro.cristiancasapu.karaoke.settings.Prefs.LYRICS_SHARE_DEFAULT,
    onStop: () -> Unit = {},
    activity: String? = null,
    onActivity: () -> Unit = {},
    stars: Int? = null,
    onRate: ((Int?) -> Unit)? = {},
    /** #41: the song's key row in the ⋮ (null: not shown). */
    transpose: TransposeUi? = null,
    /** Owner, 2026-12-08: "Trimite versurile" (only with lyrics on screen) and "Trimite negativul / melodia". */
    onShareLyrics: (() -> Unit)? = null,
    onShareAudio: (() -> Unit)? = null,
    negative: Boolean = false,
    /** "Scrie versurile": opens the empty editor (null for a song from a link). */
    onWriteLyrics: (() -> Unit)? = null,
    /** #57: "Raportează versurile"; null when the lyrics on screen are not to be reported (none, a link, the user's own). */
    report: ReportUi? = null,
    /** #58: the lyrics search as the server tells it (null: none runs, or nothing to show). */
    lyricsWork: ro.cristiancasapu.karaoke.progress.LiveWork? = null,
    /** Owner, 2026-12-09: "Redare automată" and "La finalul piesei" at the top (null: not shown). */
    playback: PlaybackUi? = null,
    /** The buttons hidden from Setări → Redare (owner, 2026-12-09): they free their room for the lyrics. */
    hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet(),
) {
    var position by remember { mutableLongStateOf(0L) }
    var said by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(said) { if (said != null) { delay(SAID_MS); said = null } }
    var starsDialog by remember { mutableStateOf(false) }
    if (starsDialog && onRate != null) {
        StarsDialog(starsTitle(now.label), stars, onSave = { onRate(it); starsDialog = false }, onDismiss = { starsDialog = false })
    }
    LaunchedEffect(now.path) {
        while (true) {
            position = player.positionMs
            delay(200)
        }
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
            val ui = LocalUiSize.current
            val btn = maxOf(TOUCH, ui.button)
            // Big cover only on a tablet held sideways, where it still leaves a real square once the controls fit.
            val big = wide && maxHeight >= 640.dp
            val dialogs = rememberLyricsDialogs()
            val actions = lyricsActions(lyrics, dialogs, onSearchAgain, onEdit, manualGuess, versions, onWriteLyrics)
            var reportOpen by remember { mutableStateOf(false) }
            val reporting = report.takeIf { lyrics is LyricsUi.Shown }
            if (reportOpen && reporting != null) {
                ReportDialog(synced != null, onReason = { reportOpen = false; reporting.onReason(it) }, onDismiss = { reportOpen = false })
            }
            val menu: @Composable () -> Unit = {
                PlayerMenu(
                    fontSp, onFontChange, karaoke, synced != null, onKaraokeChange, actions, onSettings, onStop, activity, onActivity,
                    onStars = onRate?.let { { starsDialog = true } },
                    transpose = transpose?.now ?: 0, transposeOwn = transpose?.own ?: false, transposeGeneral = transpose?.general ?: 0,
                    onTranspose = transpose?.onSet, onTransposeReset = transpose?.onReset ?: {},
                    onShareLyrics = onShareLyrics.takeIf { lyrics is LyricsUi.Shown }, onShareAudio = onShareAudio,
                    shareAudioLabel = if (negative) R.string.share_negative else R.string.share_song,
                    onReport = reporting?.let { { reportOpen = true } }, reported = reporting?.reported == true,
                )
            }
            val panel: @Composable (Modifier) -> Unit = { m ->
                LyricsPanel(
                    lyrics, fontSp, karaoke, current, onFontChange, onKaraokeChange, onSearchAgain, onEdit,
                    m.testTag("lyrics-area"), manualGuess, onManualSearch, versions, dialogs, onWriteLyrics, lyricsWork,
                )
            }
            // The two rating buttons with text get a row only where it costs the lyrics nothing (spec „Favorite și stele”).
            // A hidden button is not drawn: the volume and the rating buttons are left out, the stars stay in ⋮.
            val shownVolume = volume.takeIf { ro.cristiancasapu.karaoke.player.PlayerButton.VOLUME !in hidden }
            val shownRate = onRate.takeIf { ro.cristiancasapu.karaoke.player.PlayerButton.RATING !in hidden }
            val shownPlayback = playback?.copy(showAuto = ro.cristiancasapu.karaoke.player.PlayerButton.AUTOPLAY !in hidden, showMode = ro.cristiancasapu.karaoke.player.PlayerButton.END_MODE !in hidden)
                ?.takeIf { it.showAuto || it.showMode }
            val ratingRow = shownRate != null && (big || (!wide && maxHeight * (1f - playerShare(lyricsShare, btn, maxWidth, maxHeight, shownVolume != null, hidden)) -
                uprightControlsNeed(btn, maxWidth - CONTROLS_PAD * 2, shownVolume != null, hidden) >= RATING_ROW))
            val controls: @Composable (Modifier) -> Unit = { m ->
                Controls(
                    now, player, position, { position = it }, onBack, menu, m, big = big, info = info, volume = shownVolume, onVolume = onVolume,
                    rating = RatingUi(stars, shownRate, ratingRow), playback = shownPlayback, onSaid = { said = it }, hidden = hidden,
                )
            }
            if (wide) {
                // Sideways the player needs a width: three buttons in a row plus the room around them.
                val share = playerShare(lyricsShare, btn, maxWidth, maxHeight, shownVolume != null, hidden)
                Row(Modifier.fillMaxSize()) {
                    panel(Modifier.weight(share).fillMaxHeight())
                    controls(Modifier.weight(1f - share).fillMaxHeight())
                }
            } else {
                // Upright it needs a height: top row, seek bar, transport (one or two rows), volume, and the gaps.
                val share = playerShare(lyricsShare, btn, maxWidth, maxHeight, shownVolume != null, hidden)
                Column(Modifier.fillMaxSize()) {
                    panel(Modifier.weight(share).fillMaxWidth())
                    controls(Modifier.weight(1f - share).fillMaxWidth())
                }
            }
            said?.let { SaidBanner(it, Modifier.align(Alignment.BottomCenter)) }
        }
    }
    }
}

private val CONTROLS_PAD = 12.dp

/** The rating buttons' row and the stars above them, with the gaps. */
private val RATING_ROW = TOUCH + 24.dp + 16.dp

/** How the player shows the rating: a row of buttons where it fits, else the „O iubesc” heart; null: no rating. */
private class RatingUi(val stars: Int?, val onRate: ((Int?) -> Unit)?, val row: Boolean)
private val TRANSPORT_GAP = 8.dp

/** The transport row's buttons besides play and "De la început", in their fixed order. */
private val ROW_BUTTONS = listOf(ro.cristiancasapu.karaoke.player.PlayerButton.PREVIOUS, ro.cristiancasapu.karaoke.player.PlayerButton.BACK10, ro.cristiancasapu.karaoke.player.PlayerButton.FWD10, ro.cristiancasapu.karaoke.player.PlayerButton.NEXT)

/** The transport buttons shown (play is 1.25×) fit in one row of [width]. */
internal fun transportInOneRow(btn: Dp, width: Dp, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet()): Boolean {
    val k = ROW_BUTTONS.count { it !in hidden }
    return width >= btn * k + btn * 1.25f + TRANSPORT_GAP * k
}

/**
 * "De la început" fits in that row too (owner, 2026-12-09). Where only the others fit, it goes at the start of the
 * seek bar instead of a row of its own: the lyrics keep their room.
 */
internal fun restartInTransport(btn: Dp, width: Dp, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet()): Boolean {
    val k = ROW_BUTTONS.count { it !in hidden } + 1
    return width >= btn * k + btn * 1.25f + TRANSPORT_GAP * k
}

/** "De la început" sits at the start of the seek bar: shown, and the transport row has no room for it. */
private fun restartBySeek(btn: Dp, width: Dp, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton>) =
    ro.cristiancasapu.karaoke.player.PlayerButton.RESTART !in hidden && transportInOneRow(btn, width, hidden) && !restartInTransport(btn, width, hidden)

/** The height of the seek bar's row: a button's, when "De la început" sits in it. */
private fun seekRowHeight(btn: Dp, width: Dp, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton>) = if (restartBySeek(btn, width, hidden)) maxOf(48.dp, btn) else 48.dp

/** The second transport row (two-row layout): "De la început" and the 10-second jumps, those shown. */
private val SECOND_ROW = listOf(ro.cristiancasapu.karaoke.player.PlayerButton.RESTART, ro.cristiancasapu.karaoke.player.PlayerButton.BACK10, ro.cristiancasapu.karaoke.player.PlayerButton.FWD10)

/** How long the sentence after a tap on a playback button stays. */
private const val SAID_MS = 3000L

/** The height the upright controls take: top row, seek bar, transport in one or two rows, volume, gaps (final review #3). */
internal fun uprightControlsNeed(btn: Dp, width: Dp, hasVolume: Boolean, hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet()): Dp {
    val second = SECOND_ROW.any { it !in hidden }
    val transport = if (transportInOneRow(btn, width, hidden) || !second) btn * 1.25f else btn * 1.25f + TRANSPORT_GAP + btn
    val n = listOf(ro.cristiancasapu.karaoke.player.PlayerButton.AUTOPLAY, ro.cristiancasapu.karaoke.player.PlayerButton.END_MODE).count { it !in hidden }
    val toggles = if (n > 0 && togglesOwnRow(btn, width, n)) btn + 4.dp else 0.dp
    return btn + seekRowHeight(btn, width, hidden) + transport + (if (hasVolume) TOUCH else 0.dp) + 24.dp + toggles
}

/** What the title keeps, at least, in the top row of the small layouts. */
private val TITLE_MIN = 80.dp

/**
 * The two playback buttons do not fit the small layouts' top row next to back, ⋮ and the title: they get a row of
 * their own (owner, 2026-12-09; only with very large buttons on a phone).
 */
internal fun togglesOwnRow(btn: Dp, width: Dp, n: Int = 2) = width < btn * 2 + togglesIconsWidth(btn, n) + 10.dp + TITLE_MIN

@Composable
private fun Controls(
    now: NowPlaying,
    player: PlayerConnection,
    position: Long,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    menu: @Composable () -> Unit,
    modifier: Modifier,
    big: Boolean,
    info: ro.cristiancasapu.karaoke.meta.SongInfo? = null,
    volume: ro.cristiancasapu.karaoke.player.VolumeLevel? = null,
    onVolume: (Int) -> Unit = {},
    rating: RatingUi = RatingUi(null, null, false),
    playback: PlaybackUi? = null,
    onSaid: (String) -> Unit = {},
    hidden: Set<ro.cristiancasapu.karaoke.player.PlayerButton> = emptySet(),
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val ui = LocalUiSize.current
    BoxWithConstraints(modifier) {
    val pad = if (big) 24.dp else CONTROLS_PAD
    val btn: Dp = maxOf(TOUCH, ui.button)
    val gap = TRANSPORT_GAP
    // Six buttons in a row when they fit; five, with "De la început" by the seek bar; otherwise previous/play/next above,
    // "De la început" and the 10-second jumps below.
    val oneRow = transportInOneRow(btn, maxWidth - pad * 2, hidden)
    val restartBySeek = restartBySeek(btn, maxWidth - pad * 2, hidden)
    val show = { b: ro.cristiancasapu.karaoke.player.PlayerButton -> b !in hidden }
    val topRoom = maxWidth - pad * 2
    // The two playback buttons (owner, 2026-12-09) say their word where the top row has room for it: next to ⋮ on the
    // big layout (else on a row of their own right under it), and only while the title keeps 220 dp otherwise.
    val widths = rememberToggleWidths().let { w -> playback?.let { w.of(it) } ?: w }
    val shownToggles = playback?.let { listOf(it.showAuto, it.showMode).count { s -> s } } ?: 0
    val narrowRow = !big && playback != null && togglesOwnRow(btn, topRoom, shownToggles)
    val inline = if (big) topRoom >= btn * 2 + widths.words else !narrowRow && topRoom >= btn * 4 + widths.words + 220.dp
    val ownRow = (big && !inline && topRoom >= widths.words) || narrowRow
    val toggles = when { playback == null || ownRow -> 0.dp; inline -> widths.words; else -> togglesIconsWidth(btn, shownToggles) }
    val togglesRow: @Composable () -> Unit = { if (!ownRow) playback?.let { PlaybackToggles(it, inline, widths, onSaid) } }
    Column(
        // Big: nothing scrolls, the cover takes what is left; otherwise the column scrolls if it must.
        (if (big) Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
            .padding(horizontal = pad, vertical = if (big) 16.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (big) 14.dp else 4.dp, if (big) Alignment.Top else Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val albumLine = listOfNotNull(info?.album, info?.year?.toString()).joinToString(" · ").ifEmpty { null }
        if (big) {
            Row(Modifier.fillMaxWidth()) {
                TouchIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), onBack)
                Spacer(Modifier.weight(1f))
                togglesRow()
                menu()
            }
            if (ownRow) playback?.let { p ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { PlaybackToggles(p, true, widths, onSaid) }
            }
            // The cover found for the song (Task 15), else the app's gradient.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CoverArt(
                    now.path?.let { java.io.File(it) },
                    Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true), 28.dp, 96.dp, maxPx = 720,
                )
            }
            Text(
                now.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Text(now.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            albumLine?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
            rating.onRate?.let { r ->
                StarsLine(rating.stars)
                RatingButtons(rating.stars, Modifier.fillMaxWidth(), r)
            }
        } else {
            // One row: back, a small cover with the title, the menu. The lyrics keep their room.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TouchIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), onBack)
                // Where the row is short the heart gives way to the playback buttons: the stars stay in ⋮ (owner, 2026-12-09).
                val heart = rating.onRate != null && !rating.row && (toggles == 0.dp || topRoom >= btn * 3 + toggles + 10.dp + TITLE_MIN)
                // The small cover gives way to the heart, and to the title: it shows only where the title keeps its room
                // beside it (a phone held sideways left the title four letters, emulator test 2026-12-09).
                val coverFits = if (heart) topRoom >= btn * 4 + 10.dp + 120.dp + toggles
                    else topRoom >= btn * 2 + ui.button + 10.dp + toggles + TITLE_MIN
                if (coverFits) {
                    CoverArt(now.path?.let { java.io.File(it) }, Modifier.size(ui.button), 12.dp, ui.icon, maxPx = 192)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(now.title, fontSize = ui.listTitle, lineHeight = ui.listTitle * 1.25f, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(now.artist ?: stringResource(R.string.unknown_artist), albumLine).joinToString(" · "),
                        fontSize = ui.label, lineHeight = ui.label * 1.3f, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                togglesRow()
                if (heart) LoveToggle(rating.stars, rating.onRate!!)
                menu()
            }
            if (narrowRow) playback?.let { p ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { PlaybackToggles(p, topRoom >= widths.words, widths, onSaid) }
            }
            if (rating.row) rating.onRate?.let { r ->
                StarsLine(rating.stars)
                RatingButtons(rating.stars, Modifier.fillMaxWidth(), r)
            }
        }
        // #42: only a negative made in the app has its original next to it.
        val hasOriginal = remember(now.path) { now.path?.let { ro.cristiancasapu.karaoke.negative.Originals.has(java.io.File(it)) } == true }
        if (hasOriginal) {
            val original by player.original.collectAsState()
            VoiceSwitch(original, { player.switchOriginal(it) })
        }
        val dur = now.durationMs.coerceAtLeast(1)
        val seekLabel = stringResource(R.string.seek_position)
        val seek = @Composable { m: Modifier ->
            Slider(
                value = if (dragging) dragValue else (position.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = { val ms = (dragValue * dur).toLong(); player.seekTo(ms); onSeek(ms); dragging = false },
                modifier = m.semantics { contentDescription = seekLabel },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f)),
            )
        }
        // Previous, next and "De la început" work whenever a song is loaded: at the ends they go round (owner, 2026-12-09).
        val song = now.path != null
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (restartBySeek) Tonal(Icons.Filled.Replay, R.string.restart, btn, song) { player.restart() }
            Text(formatTime(position), fontSize = ui.label)
            seek(Modifier.weight(1f))
            Text(formatTime(now.durationMs), fontSize = ui.label)
        }
        val play = @Composable {
            FilledIconButton(
                onClick = { player.toggle() },
                modifier = Modifier.size(btn * 1.25f),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFFBEFEA), contentColor = Color(0xFF2A0F1E)),
            ) {
                Icon(
                    if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (now.playing) R.string.pause else R.string.play),
                    Modifier.size(ui.icon * 1.4f),
                )
            }
        }
        if (oneRow) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (show(PlayerButton.PREVIOUS)) Tonal(Icons.Filled.SkipPrevious, R.string.previous, btn, song) { player.previous() }
                if (show(PlayerButton.RESTART) && !restartBySeek) Tonal(Icons.Filled.Replay, R.string.restart, btn, song) { player.restart() }
                if (show(PlayerButton.BACK10)) Tonal(Icons.Filled.Replay10, R.string.back10, btn) { player.back10() }
                play()
                if (show(PlayerButton.FWD10)) Tonal(Icons.Filled.Forward10, R.string.fwd10, btn) { player.fwd10() }
                if (show(PlayerButton.NEXT)) Tonal(Icons.Filled.SkipNext, R.string.next, btn, song) { player.next() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (show(PlayerButton.PREVIOUS)) Tonal(Icons.Filled.SkipPrevious, R.string.previous, btn, song) { player.previous() }
                play()
                if (show(PlayerButton.NEXT)) Tonal(Icons.Filled.SkipNext, R.string.next, btn, song) { player.next() }
            }
            if (SECOND_ROW.any(show)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (show(PlayerButton.RESTART)) Tonal(Icons.Filled.Replay, R.string.restart, btn, song) { player.restart() }
                if (show(PlayerButton.BACK10)) Tonal(Icons.Filled.Replay10, R.string.back10, btn) { player.back10() }
                if (show(PlayerButton.FWD10)) Tonal(Icons.Filled.Forward10, R.string.fwd10, btn) { player.fwd10() }
            }
        }
        volume?.let { VolumeBar(it, onSet = onVolume) }
    }
    }
}

@Composable
private fun Tonal(icon: ImageVector, label: Int, size: Dp, enabled: Boolean = true, onClick: () -> Unit) {
    val ui = LocalUiSize.current
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size)) {
        Icon(icon, stringResource(label), Modifier.size(ui.icon))
    }
}
