package uz.dinov.auralis.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.dinov.auralis.domain.TimeFmt
import uz.dinov.auralis.playback.QueueEntry
import kotlin.math.roundToInt

private val SheetColor = Color(0xFF111726)

@Composable
fun QueueSheet(onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val state by playerState()
    val lib by librarySnapshot()
    val accent = LocalAccent.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val items = remember { mutableStateListOf<Pair<Int, QueueEntry>>() }
    var dragging by remember { mutableStateOf(false) }
    var uidSeed by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.queue) {
        if (!dragging) { items.clear(); items.addAll(state.queue.mapIndexed { i, q -> (uidSeed + i) to q }); uidSeed += state.queue.size + 1 }
    }
    val listState = rememberLazyListState()
    val reorder = rememberReorderState(listState, 1, { items.size },
        onMove = { from, to -> dragging = true; items.add(to, items.removeAt(from)) },
        onEnd = { from, to -> container.player.move(from, to); dragging = false },
    )
    LaunchedEffect(Unit) { if (state.currentIndex > 0) listState.scrollToItem(state.currentIndex) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SheetColor, contentColor = Aur.TextPrimary) {
        Column(Modifier.fillMaxHeight(0.85f).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.queue, style = MaterialTheme.typography.titleLarge)
                    Text(s.songsCount(items.size), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                }
                if (items.isNotEmpty()) SmallTextButton(s.clearQueue) { container.player.clearQueue(); onDismiss() }
            }
            if (items.isEmpty()) {
                EmptyState(Icons.Rounded.DragHandle, s.queueEmpty, "")
                return@Column
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item(key = "hint") { Text(s.dragToReorder, style = MaterialTheme.typography.bodySmall, color = Aur.TextTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
                itemsIndexed(items, key = { _, row -> "q${row.first}" }) { i, row ->
                    val q = row.second
                    val current = i == state.currentIndex && !dragging
                    val t = q.trackId?.let { lib.byId[it] }
                    Row(
                        Modifier.fillMaxWidth().reorderItem(reorder, i)
                            .background(if (current) accent.primary.copy(alpha = 0.10f) else if (reorder.draggingIndex == i) Color(0xFF1B2335) else Color.Transparent)
                            .clickable { container.player.skipTo(i) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            ArtworkImage(t, Modifier.size(46.dp), corner = 10.dp, sizeHint = 46.dp)
                            if (current) Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x99080B14)), contentAlignment = Alignment.Center) { PlayingBars(state.isPlaying) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(q.title, style = MaterialTheme.typography.titleSmall, color = if (current) accent.primary else Aur.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(q.artist.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { container.player.removeAt(i) }) { Icon(Icons.Rounded.Close, s.delete, tint = Aur.TextTertiary) }
                        Box(Modifier.size(40.dp).clip(CircleShape).dragHandle(reorder, row.first) { items.indexOfFirst { it.first == row.first } }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DragHandle, s.dragToReorder, tint = Aur.TextTertiary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val timer by container.sleepTimer.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var custom by remember { mutableFloatStateOf(25f) }
    var remaining by remember { mutableLongStateOf(timer.remainingMs()) }
    LaunchedEffect(timer) { while (timer.active && !timer.endOfTrack) { remaining = timer.remainingMs(SystemClock.elapsedRealtime()); delay(500) } }
    val accent = LocalAccent.current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SheetColor, contentColor = Aur.TextPrimary) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(s.sleepTimer, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            if (timer.active) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(s.timerRemaining, style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
                    Text(if (timer.endOfTrack) s.stopsAfterTrack else TimeFmt.duration(remaining), style = MaterialTheme.typography.displayMedium, color = accent.primary)
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s.cancelTimer, { container.sleepTimer.cancel() })
                }
                Spacer(Modifier.height(14.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5, 10, 15, 30, 45, 60).forEach { m ->
                    PillChip(s.minutes(m), false, {
                        container.sleepTimer.start(m * 60_000L, settings.sleepFade); container.message(s.timerSet); onDismiss()
                    })
                }
                PillChip(s.endOfTrack, timer.endOfTrack, { container.sleepTimer.startEndOfTrack(); container.message(s.timerSet); onDismiss() })
            }
            Spacer(Modifier.height(18.dp))
            Text("${s.customDuration}: ${s.minutes(custom.roundToInt())}", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = custom, onValueChange = { custom = it }, valueRange = 1f..180f,
                colors = SliderDefaults.colors(thumbColor = accent.primary, activeTrackColor = accent.primary, inactiveTrackColor = Color(0x22FFFFFF)),
            )
            GradientButton(s.customDuration, {
                container.sleepTimer.start(custom.roundToInt() * 60_000L, settings.sleepFade); container.message(s.timerSet); onDismiss()
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SettingSwitch(s.fadeOut, settings.sleepFade, { v -> scope.launch { container.settings.setSleepFade(v) } })
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedSheet(onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val state by playerState()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = LocalAccent.current
    var value by remember { mutableFloatStateOf(state.speed) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SheetColor, contentColor = Aur.TextPrimary) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("${s.speed}: ${"%.2f".format(value)}×", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { v ->
                    PillChip("${v}×", kotlin.math.abs(value - v) < 0.01f, { value = v; container.player.setSpeed(v) })
                }
            }
            Slider(
                value = value, onValueChange = { value = (it * 20).roundToInt() / 20f }, onValueChangeFinished = { container.player.setSpeed(value) },
                valueRange = 0.5f..2f,
                colors = SliderDefaults.colors(thumbColor = accent.primary, activeTrackColor = accent.primary, inactiveTrackColor = Color(0x22FFFFFF)),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
