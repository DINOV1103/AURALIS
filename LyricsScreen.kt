package uz.dinov.auralis.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.dinov.auralis.domain.LrcParser
import uz.dinov.auralis.domain.Lyrics
import uz.dinov.auralis.playback.PlaybackHub
import uz.dinov.auralis.playback.SpectrumBus
import java.util.Locale

@Composable
fun LyricsScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val state by playerState()
    val lib by librarySnapshot()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val track = state.trackId?.let { lib.byId[it] }
    val embedded by PlaybackHub.embedded.collectAsStateWithLifecycle()
    val accent = LocalAccent.current
    var local by remember { mutableStateOf<Lyrics?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val entryFlow = remember(track?.id) { track?.let { container.lyrics.observeEntry(it.id) } }
    val entry = entryFlow?.collectAsStateWithLifecycle(null)?.value
    LaunchedEffect(track?.id, reloadKey, entry?.text) { local = track?.let { container.lyrics.loadLocal(it) } }
    val embeddedLyrics = remember(embedded, state.mediaId) {
        embedded?.takeIf { it.mediaId == state.mediaId }?.lyrics?.let { LrcParser.parse(it, "embedded") }?.takeIf { !it.isEmpty }
    }
    val lyrics = when {
        local?.synced == true -> local
        embeddedLyrics?.synced == true -> embeddedLyrics
        local != null -> local
        else -> embeddedLyrics
    }
    val offset = entry?.offsetMs ?: 0L
    var menuOpen by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && track != null) scope.launch {
            val ok = container.lyrics.import(track.id, uri)
            container.message(if (ok) s.lyricsImported else s.lyricsImportFailed)
            reloadKey++
        }
    }
    val launchImport = { importer.launch(arrayOf("text/*", "application/octet-stream", "*/*")) }

    AuroraBackground(strength = 1.1f) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            TopBar(s.lyrics, onBack = { nav.popBackStack() }, subtitle = listOfNotNull(state.title.ifBlank { null }, state.artist.ifBlank { null }).joinToString(" · ")) {
                if (track != null) Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, s.more) }
                    DropdownMenu(menuOpen, { menuOpen = false }, containerColor = Color(0xFF1B2335)) {
                        DropdownMenuItem(text = { Text(s.importLyrics) }, leadingIcon = { Icon(Icons.Rounded.Description, null) }, onClick = { menuOpen = false; launchImport() })
                        if (entry?.text?.isNotBlank() == true) DropdownMenuItem(text = { Text(s.removeLyrics) }, onClick = { menuOpen = false; scope.launch { container.lyrics.removeImported(track.id); reloadKey++ } })
                    }
                }
            }
            if (lyrics == null || track == null) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.Subtitles, s.lyricsEmptyTitle, s.lyricsEmptyBody) {
                        if (track != null) GradientButton(s.importLyrics, launchImport, icon = Icons.Rounded.Description)
                    }
                }
            } else {
                val sourceLabel = when (lyrics.source) { "imported" -> s.lyricsSourceImported; "lrc" -> s.lyricsSourceLrc; else -> s.lyricsSourceEmbedded }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sourceLabel + if (!lyrics.synced) " · ${s.lyricsUnsynced}" else " · ${s.tapLineToSeek}", style = MaterialTheme.typography.labelMedium, color = Aur.TextTertiary, modifier = Modifier.weight(1f))
                }
                LyricsList(lyrics, offset, Modifier.weight(1f))
                if (lyrics.synced) OffsetRow(offset) { v -> scope.launch { container.lyrics.setOffset(track.id, v) } }
            }
            if (settings.visualizerEnabled && settings.animationLevel > 0) {
                SpectrumBars(state.isPlaying, Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp))
            }
            MiniControls()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LyricsList(lyrics: Lyrics, offset: Long, modifier: Modifier) {
    val container = LocalContainer.current
    val accent = LocalAccent.current
    val pos by rememberPosition(150)
    val listState = rememberLazyListState()
    val active = lyrics.activeIndex(pos, offset)
    val userDragging by listState.interactionSource.collectIsDraggedAsState()
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    LaunchedEffect(userDragging) { if (userDragging) lastUserScroll = System.currentTimeMillis() }
    LaunchedEffect(active) {
        if (active >= 0 && System.currentTimeMillis() - lastUserScroll > 3000) {
            val viewport = listState.layoutInfo.viewportSize.height
            listState.animateScrollToItem(active, -(viewport / 3))
        }
    }
    LazyColumn(modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 120.dp)) {
        itemsIndexed(lyrics.lines) { i, line ->
            val isActive = i == active
            val color by animateColorAsState(if (isActive || !lyrics.synced) Aur.TextPrimary else if (i < active) Aur.TextTertiary else Aur.TextSecondary.copy(alpha = 0.7f), label = "c")
            val scale by animateFloatAsState(if (isActive) 1f else 0.92f, label = "s")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = lyrics.synced) { container.player.seekTo((line.timeMs - offset - lyrics.fileOffsetMs).coerceAtLeast(0)) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(4.dp).height(if (isActive) 30.dp else 0.dp).clip(RoundedCornerShape(2.dp)).background(Brush.verticalGradient(listOf(accent.primary, accent.secondary))))
                if (isActive) Spacer(Modifier.width(12.dp))
                Text(
                    line.text.ifBlank { "♪" },
                    color = if (isActive) accent.primary.copy(alpha = 1f).let { androidx.compose.ui.graphics.lerp(Aur.TextPrimary, it, 0.35f) } else color,
                    fontSize = (if (lyrics.synced) 24 else 19).sp * scale,
                    lineHeight = (if (lyrics.synced) 32 else 27).sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    fontFamily = Manrope,
                )
            }
        }
    }
}

@Composable
private fun OffsetRow(offset: Long, onChange: (Long) -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.lyricsOffset, style = MaterialTheme.typography.labelLarge, color = Aur.TextSecondary, modifier = Modifier.weight(1f))
        CircleIconButton(Icons.Rounded.Remove, "-0.25s", { onChange(offset - 250) }, size = 34.dp)
        Text(String.format(Locale.ROOT, "%+.2f s", offset / 1000f), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp).clickable { onChange(0) })
        CircleIconButton(Icons.Rounded.Add, "+0.25s", { onChange(offset + 250) }, size = 34.dp)
    }
}

@Composable
private fun MiniControls() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val state by playerState()
    Column(Modifier.padding(horizontal = 20.dp).glass(RoundedCornerShape(22.dp), 0.06f).padding(horizontal = 12.dp, vertical = 6.dp)) {
        SeekBar(state.durationMs, Modifier.padding(horizontal = 6.dp), thumb = 10.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { container.player.previous() }) { Icon(Icons.Rounded.SkipPrevious, s.previous) }
            IconButton(onClick = { container.player.togglePlay() }, modifier = Modifier.size(52.dp)) {
                Icon(if (state.playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, s.play, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { container.player.next() }) { Icon(Icons.Rounded.SkipNext, s.next) }
        }
    }
}

/** Gorizontal haqiqiy spektr chiziqlari (SpectrumBus). Ma'lumot bo'lmasa — hech narsa chizilmaydi. */
@Composable
fun SpectrumBars(isPlaying: Boolean, modifier: Modifier = Modifier, bars: Int = 40) {
    val accent = LocalAccent.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val raw = remember { FloatArray(SpectrumBus.BANDS) }
    val smooth = remember { FloatArray(bars) }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(isPlaying) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            SpectrumBus.acquire()
            try {
                while (true) {
                    var settled = false
                    withFrameNanos {
                        val got = if (isPlaying) SpectrumBus.read(raw) else null
                        var mx = 0f
                        for (i in 0 until bars) {
                            val src = (i.toFloat() / bars * SpectrumBus.BANDS).toInt().coerceIn(0, SpectrumBus.BANDS - 1)
                            val target = if (got != null) raw[src] else 0f
                            smooth[i] += (target - smooth[i]) * (if (target > smooth[i]) 0.5f else 0.12f)
                            if (smooth[i] > mx) mx = smooth[i]
                        }
                        frame++
                        settled = !isPlaying && mx < 0.005f
                    }
                    if (settled) break
                }
            } finally { SpectrumBus.release() }
        }
    }
    Canvas(modifier) {
        frame
        val w = size.width / bars
        val brush = Brush.horizontalGradient(listOf(accent.primary, Aur.Blue, accent.secondary, Aur.Magenta))
        for (i in 0 until bars) {
            val v = smooth[i]
            if (v < 0.01f) continue
            val h = size.height * v
            drawRoundRect(brush, Offset(i * w + w * 0.25f, (size.height - h) / 2), Size(w * 0.5f, h), CornerRadius(w * 0.25f))
        }
    }
}

