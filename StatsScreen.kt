package uz.dinov.auralis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.data.StatsSummary
import uz.dinov.auralis.domain.TimeFmt
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val summary by remember { container.stats.summary() }.collectAsStateWithLifecycle(StatsSummary())
    val history by remember { container.stats.history(100) }.collectAsStateWithLifecycle(emptyList())
    val lib by librarySnapshot()
    val accent = LocalAccent.current
    var confirm by remember { mutableStateOf(false) }

    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomContentPadding)) {
            item {
                TopBar(s.statistics, onBack = { nav.popBackStack() }) {
                    if (summary.events > 0) IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.DeleteSweep, s.clearHistory) }
                }
            }
            if (summary.events == 0) {
                item { EmptyState(Icons.Rounded.BarChart, s.nothingYet, s.statsEmpty) }
                return@LazyColumn
            }
            item {
                val (h, m) = TimeFmt.hoursMinutes(summary.totalMs)
                Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().glass(RoundedCornerShape(26.dp)).padding(20.dp)) {
                    Column {
                        Text(s.totalTime.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent.primary)
                        Text(s.hoursMinutes(h, m), style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val (th, tm) = TimeFmt.hoursMinutes(summary.todayMs)
                            val (wh, wm) = TimeFmt.hoursMinutes(summary.weekMs)
                            StatTile(s.today, s.hoursMinutes(th, tm), Modifier.weight(1f))
                            StatTile(s.thisWeek, s.hoursMinutes(wh, wm), Modifier.weight(1f))
                            StatTile(s.songsPlayed, summary.songsPlayed.toString(), Modifier.weight(1f))
                        }
                    }
                }
            }
            item { WeekChart(summary) }
            if (summary.topTracks.isNotEmpty()) {
                item { SectionHeader(s.topSongs) }
                itemsIndexed(summary.topTracks, key = { _, t -> "t" + t.trackId }) { i, c ->
                    val t = lib.byId[c.trackId]
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = if (i < 3) accent.primary else Aur.TextTertiary, modifier = Modifier.width(28.dp))
                        ArtworkImage(t, Modifier.size(44.dp), corner = 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t?.title ?: "—", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t?.artistOr(s) ?: "", style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1)
                        }
                        Text(s.plays(c.plays), style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
                    }
                }
            }
            if (summary.topArtists.isNotEmpty()) {
                item { SectionHeader(s.topArtists) }
                item {
                    val maxPlays = summary.topArtists.maxOf { it.plays }.coerceAtLeast(1)
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        summary.topArtists.forEach { a ->
                            Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GradientProgress(a.plays.toFloat() / maxPlays, Modifier.weight(1f), height = 8.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(s.plays(a.plays), style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
            if (summary.topGenres.isNotEmpty()) {
                item { SectionHeader(s.topGenres) }
                item {
                    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.topGenres.forEachIndexed { i, g -> PillChip("${g.name} · ${g.plays}", i == 0, {}) }
                    }
                }
            }
            item { SectionHeader(s.history) }
            items(history, key = { "h" + it.id }) { e ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title.ifBlank { "—" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.artist.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(e.startedAt)), style = MaterialTheme.typography.labelSmall, color = Aur.TextTertiary)
                        Text(TimeFmt.duration(e.listenedMs), style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                    }
                }
            }
        }
    }
    if (confirm) ConfirmDialog(s.clearHistory, s.clearHistoryConfirm, s.delete, onDismiss = { confirm = false }, danger = true) {
        confirm = false
        scope.launch { container.stats.clear(); container.message(s.historyCleared) }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(modifier.glass(RoundedCornerShape(16.dp), 0.05f).padding(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Oxirgi 7 kunlik tinglash (haqiqiy yozuvlar bo'yicha). */
@Composable
private fun WeekChart(summary: StatsSummary) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    val tz = TimeZone.getDefault()
    val todayDay = (System.currentTimeMillis() + tz.getOffset(System.currentTimeMillis())) / 86_400_000L
    val byDay = summary.last7Days.associate { it.day to it.listenedMs }
    val days = (6 downTo 0).map { todayDay - it }
    val values = days.map { byDay[it] ?: 0L }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(s.thisWeek, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width / 7
            values.forEachIndexed { i, v ->
                val h = (size.height - 4) * (v.toFloat() / max)
                drawRoundRect(Color(0x14FFFFFF), Offset(i * w + w * 0.2f, 0f), Size(w * 0.6f, size.height), CornerRadius(10f))
                if (v > 0) drawRoundRect(Brush.verticalGradient(listOf(accent.primary, accent.secondary), size.height - h, size.height), Offset(i * w + w * 0.2f, size.height - h), Size(w * 0.6f, h), CornerRadius(10f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                val cal = Calendar.getInstance().apply { timeInMillis = d * 86_400_000L - tz.getOffset(d * 86_400_000L) + 43_200_000L }
                val idx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Du=0 ... Ya=6
                Text(s.weekdaysShort[idx], style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
