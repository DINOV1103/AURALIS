package uz.dinov.auralis.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import kotlinx.coroutines.launch
import uz.dinov.auralis.domain.TimeFmt
import uz.dinov.auralis.playback.AudioInfo
import uz.dinov.auralis.playback.PlaybackHub

@Composable
fun NowPlayingScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val state by playerState()
    val lib by librarySnapshot()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val favs by container.library.favoriteIds.collectAsStateWithLifecycle()
    val info by PlaybackHub.audioInfo.collectAsStateWithLifecycle()
    val timer by container.sleepTimer.state.collectAsStateWithLifecycle()
    val track = state.trackId?.let { lib.byId[it] }
    val menu = LocalTrackMenu.current
    var showQueue by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    fun tap() = view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

    AuroraBackground(strength = 1.3f) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Rounded.KeyboardArrowDown, s.back, modifier = Modifier.size(30.dp)) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.nowPlaying.uppercase(), style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                    Text(track?.album?.ifBlank { null } ?: state.album.ifBlank { "AURALIS" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { track?.let { menu(it, MenuContext()) } }, enabled = track != null) { Icon(Icons.Rounded.MoreVert, s.more) }
            }

            if (!state.hasMedia) {
                Spacer(Modifier.weight(1f))
                EmptyState(Icons.Rounded.MusicNote, s.nothingPlaying, s.nothingPlayingBody) {
                    GradientButton(s.shuffleAll, { container.player.playTracks(lib.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle, enabled = lib.tracks.isNotEmpty())
                }
                Spacer(Modifier.weight(1.4f))
                return@Column
            }

            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                SonicOrb(
                    track = track,
                    isPlaying = state.isPlaying,
                    reactive = settings.visualizerEnabled,
                    animationLevel = settings.animationLevel,
                    modifier = Modifier.fillMaxWidth(0.94f).aspectRatio(1f),
                )
                if (!settings.visualizerEnabled) {
                    Text(s.visualizerOff, style = MaterialTheme.typography.labelSmall, color = Aur.TextTertiary, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.title.ifBlank { track?.title.orEmpty() }, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.artist.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.titleMedium, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = track != null) { track?.let { nav.go(Routes.artist(it.artist)) } },
                    )
                }
                if (track != null) {
                    val fav = track.id in favs
                    IconButton(onClick = { tap(); scope.launch { container.library.toggleFavorite(track.id) } }) {
                        Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (fav) s.removeFromFavorites else s.addToFavorites, tint = if (fav) Aur.Magenta else Aur.TextSecondary, modifier = Modifier.size(30.dp))
                    }
                }
            }
            FormatChips(info?.takeIf { it.mediaId == state.mediaId }, track?.extension, state.speed, timer.active)

            SeekBar(state.durationMs, Modifier.padding(horizontal = 24.dp, vertical = 6.dp))

            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { tap(); container.player.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, s.shuffle, tint = if (state.shuffle) accent.primary else Aur.TextSecondary)
                }
                IconButton(onClick = { tap(); container.player.previous() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, s.previous, modifier = Modifier.size(38.dp)) }
                PlayButton(state.playWhenReady) { tap(); container.player.togglePlay() }
                IconButton(onClick = { tap(); container.player.next() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, s.next, modifier = Modifier.size(38.dp)) }
                IconButton(onClick = { tap(); container.player.cycleRepeat() }) {
                    val (icon, desc) = when (state.repeatMode) {
                        Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne to s.repeatOne
                        Player.REPEAT_MODE_ALL -> Icons.Rounded.Repeat to s.repeatAll
                        else -> Icons.Rounded.Repeat to s.repeatOff
                    }
                    Icon(icon, desc, tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) accent.primary else Aur.TextSecondary)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).glass(RoundedCornerShape(22.dp), 0.05f).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BottomAction(Icons.AutoMirrored.Rounded.QueueMusic, s.queue) { showQueue = true }
                BottomAction(Icons.Rounded.Subtitles, s.lyrics) { nav.go(Routes.LYRICS) }
                BottomAction(Icons.Rounded.GraphicEq, s.equalizer) { nav.go(Routes.EQUALIZER) }
                BottomAction(Icons.Rounded.Bedtime, s.sleepTimer, highlighted = timer.active) { showTimer = true }
                BottomAction(Icons.Rounded.Speed, s.speed, highlighted = state.speed != 1f) { showSpeed = true }
            }
        }
    }
    if (showQueue) QueueSheet(onDismiss = { showQueue = false })
    if (showTimer) SleepTimerSheet(onDismiss = { showTimer = false })
    if (showSpeed) SpeedSheet(onDismiss = { showSpeed = false })
}

@Composable
private fun FormatChips(info: AudioInfo?, ext: String?, speed: Float, timerActive: Boolean) {
    val s = LocalStrings.current
    val chips = buildList {
        val codec = info?.codec ?: ext?.takeIf { it.isNotBlank() }
        codec?.let { add(it) }
        info?.sampleRateHz?.let { add(if (it % 1000 == 0) "${it / 1000} kHz" else String.format(java.util.Locale.ROOT, "%.1f kHz", it / 1000f)) }
        info?.bitsPerSample?.takeIf { info.codec == "FLAC" || info.codec == "WAV" || info.codec == "ALAC" }?.let { add("$it-bit") }
        info?.bitrateBps?.let { add("${it / 1000} kbps") }
        info?.channels?.let { add(if (it == 1) "Mono" else if (it == 2) "Stereo" else "$it ch") }
        if (speed != 1f) add("${s.speed} ${speed}×")
        if (timerActive) add("☾ ${s.sleepTimer}")
    }
    if (chips.isEmpty()) { Spacer(Modifier.height(8.dp)); return }
    LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips) { c ->
            Text(
                c, style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary,
                modifier = Modifier.border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val s = LocalStrings.current
    Box(
        Modifier.size(86.dp).shadow(28.dp, CircleShape, ambientColor = accent.secondary, spotColor = accent.primary)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent.primary, Aur.Blue, accent.secondary, Aur.Magenta)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(78.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF1A1F3A), Color(0xFF0C0F1C)))), contentAlignment = Alignment.Center) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) s.pause else s.play, modifier = Modifier.size(44.dp), tint = Aur.TextPrimary)
        }
    }
}

@Composable
private fun BottomAction(icon: ImageVector, label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = if (highlighted) accent.primary else Aur.TextPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (highlighted) accent.primary else Aur.TextSecondary, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Interaktiv progress: bosish yoki surish orqali o'tkazish, porlovchi tutqich bilan. */
@Composable
fun SeekBar(durationMs: Long, modifier: Modifier = Modifier, thumb: Dp = 14.dp) {
    val container = LocalContainer.current
    val accent = LocalAccent.current
    val pos by rememberPosition(200)
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val fraction = if (dragFraction >= 0f) dragFraction else if (durationMs > 0) (pos.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(30.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { o -> if (durationMs > 0) container.player.seekTo(((o.x / size.width).coerceIn(0f, 1f) * durationMs).toLong()) }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { if (durationMs > 0 && dragFraction >= 0f) container.player.seekTo((dragFraction * durationMs).toLong()); dragFraction = -1f },
                        onDragCancel = { dragFraction = -1f },
                    ) { change, _ -> change.consume(); dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            val y = size.height / 2
            val h = 4.dp.toPx()
            drawLine(Color(0x26FFFFFF), Offset(0f, y), Offset(size.width, y), h, StrokeCap.Round)
            val x = size.width * fraction
            drawLine(Brush.horizontalGradient(listOf(accent.primary, Aur.Blue, accent.secondary)), Offset(0f, y), Offset(x.coerceAtLeast(0.1f), y), h, StrokeCap.Round)
            val tr = thumb.toPx() / 2
            drawCircle(Brush.radialGradient(listOf(accent.primary.copy(alpha = 0.55f), Color.Transparent), center = Offset(x, y), radius = tr * 2.6f), tr * 2.6f, Offset(x, y))
            drawCircle(Color.White, tr, Offset(x, y))
            drawCircle(accent.secondary, tr * 0.45f, Offset(x, y))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(TimeFmt.duration(if (dragFraction >= 0f) (dragFraction * durationMs).toLong() else pos), style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
            Spacer(Modifier.weight(1f))
            Text(TimeFmt.duration(durationMs), style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
        }
    }
}

