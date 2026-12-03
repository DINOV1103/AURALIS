package uz.dinov.auralis.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.dinov.auralis.R
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.Album
import uz.dinov.auralis.domain.Artist
import uz.dinov.auralis.domain.Recommendations
import uz.dinov.auralis.domain.TimeFmt
import java.util.Calendar

@Composable
fun HomeScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val lib by librarySnapshot()
    val state by playerState()
    val recentCounts by container.stats.recent.collectAsStateWithLifecycle()
    val topCounts by container.stats.top.collectAsStateWithLifecycle()
    val allCounts by container.stats.allCounts.collectAsStateWithLifecycle()
    val favIds by container.library.favoriteIds.collectAsStateWithLifecycle()
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val scan by container.library.scanState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val folderPicker = rememberFolderPicker { container.library.requestRescan() }
    val menu = LocalTrackMenu.current

    val visibleIds = remember(lib) { lib.tracks.mapTo(HashSet()) { it.id } }
    val recent = remember(recentCounts, lib) { recentCounts.mapNotNull { lib.byId[it.trackId] }.filter { it.id in visibleIds }.take(20) }
    val most = remember(topCounts, lib) { topCounts.mapNotNull { lib.byId[it.trackId] }.filter { it.id in visibleIds }.take(20) }
    val added = remember(lib) { lib.tracks.sortedByDescending { it.dateAddedSec }.take(20) }
    val favorites = remember(favIds, lib) { favIds.mapNotNull { lib.byId[it] }.filter { it.id in visibleIds } }
    val forYou = remember(lib, allCounts, favIds) { Recommendations.forYou(lib.tracks, allCounts, favIds, System.currentTimeMillis()) }
    val forgotten = remember(lib, allCounts, favIds) { Recommendations.forgottenFavorites(lib.tracks, allCounts, favIds, System.currentTimeMillis()) }
    val current = state.trackId?.let { lib.byId[it] } ?: recent.firstOrNull()

    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomContentPadding)) {
            item { HomeHeader(onSearch = { nav.go(Routes.SEARCH) }, onSettings = { nav.go(Routes.SETTINGS) }) }

            if (lib.loaded && lib.tracks.isEmpty()) {
                item {
                    EmptyState(Icons.Rounded.LibraryMusic, if (scan.running) s.scanning else s.emptyLibraryTitle, s.emptyLibraryBody) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostButton(s.rescan, { container.library.requestRescan() }, icon = Icons.Rounded.Refresh)
                            GhostButton(s.chooseFolder, { folderPicker.launch(null) }, icon = Icons.Rounded.FolderOpen)
                        }
                        Spacer(Modifier.height(10.dp))
                        GhostButton(s.permissionSettings, { openAppSettings(context) }, icon = Icons.Rounded.Settings)
                    }
                }
                return@LazyColumn
            }

            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item { PillChip(s.shuffleAll, true, { container.player.playTracks(lib.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle) }
                    item { PillChip(s.favorites, false, { nav.go(Routes.collection(Collections.FAVORITES)) }, icon = Icons.Rounded.Favorite) }
                    item { PillChip(s.statistics, false, { nav.go(Routes.STATS) }, icon = Icons.Rounded.BarChart) }
                    item { PillChip(s.equalizer, false, { nav.go(Routes.EQUALIZER) }, icon = Icons.Rounded.GraphicEq) }
                }
            }

            if (current != null) item { ContinueCard(current, isCurrent = state.trackId == current.id, playing = state.playWhenReady && state.trackId == current.id, onPlay = {
                if (state.trackId == current.id) container.player.togglePlay() else container.player.playTracks(listOf(current) + recent.filter { it.id != current.id })
            }, onOpen = { if (state.trackId == current.id) nav.go(Routes.PLAYER) else container.player.playTracks(listOf(current)) }) }

            if (lib.genres.isNotEmpty()) {
                item { SectionHeader(s.genres) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(lib.genres.take(16), key = { it.name }) { g -> PillChip(g.name, false, { nav.go(Routes.genre(g.name)) }) }
                    }
                }
            }

            trackSection(s.recentlyPlayed, recent, s.seeAll, { nav.go(Routes.collection(Collections.RECENT)) }, container.player::playTracks, menu)
            if (forYou.isNotEmpty()) {
                item { SectionHeader(s.forYou, action = s.seeAll, onAction = { nav.go(Routes.collection(Collections.FOR_YOU)) }) }
                item { Text(s.forYouHint, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 6.dp)) }
                item { TrackCardRow(forYou, container.player::playTracks, menu) }
            }
            trackSection(s.mostPlayed, most, s.seeAll, { nav.go(Routes.collection(Collections.MOST)) }, container.player::playTracks, menu)
            trackSection(s.recentlyAdded, added, s.seeAll, { nav.go(Routes.collection(Collections.ADDED)) }, container.player::playTracks, menu)
            trackSection(s.favorites, favorites, s.seeAll, { nav.go(Routes.collection(Collections.FAVORITES)) }, container.player::playTracks, menu)
            if (forgotten.isNotEmpty()) trackSection(s.forgotten, forgotten, null, null, container.player::playTracks, menu)

            if (lib.albums.isNotEmpty()) {
                item { SectionHeader(s.albums, action = s.seeAll, onAction = { nav.go(Routes.LIBRARY) }) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(lib.albums.sortedByDescending { a -> a.tracks.maxOf { it.dateAddedSec } }.take(15), key = { it.id }) { a -> AlbumCard(a) { nav.go(Routes.album(a.id)) } }
                    }
                }
            }
            if (lib.artists.isNotEmpty()) {
                item { SectionHeader(s.artists, action = s.seeAll, onAction = { nav.go(Routes.LIBRARY) }) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(lib.artists.sortedByDescending { it.tracks.size }.take(15), key = { "a:" + it.name }) { a -> ArtistCircle(a) { nav.go(Routes.artist(a.name)) } }
                    }
                }
            }
            if (playlists.isNotEmpty()) {
                item { SectionHeader(s.playlists, action = s.seeAll, onAction = { nav.go(Routes.LIBRARY) }) }
                items(playlists.take(5), key = { "p" + it.playlist.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { nav.go(Routes.playlist(p.playlist.id)) }.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkImage(p.tracks.firstOrNull(), Modifier.size(54.dp), corner = 14.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.playlist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.songsCount(p.tracks.size), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                        }
                        CircleIconButton(Icons.Rounded.PlayArrow, s.play, { container.player.playTracks(p.tracks) }, size = 38.dp)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth().padding(20.dp), onClick = { nav.go(Routes.STATS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BarChart, null, tint = LocalAccent.current.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.statistics, style = MaterialTheme.typography.titleMedium)
                            Text("${s.songs}: ${lib.tracks.size} · ${s.albums}: ${lib.albums.size} · ${s.artists}: ${lib.artists.size}", style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = Aur.TextTertiary)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.trackSection(
    title: String, tracks: List<Track>, action: String?, onAction: (() -> Unit)?,
    play: (List<Track>, Int, Boolean) -> Unit, menu: (Track, MenuContext) -> Unit,
) {
    if (tracks.isEmpty()) return
    item { SectionHeader(title, action = action, onAction = onAction) }
    item { TrackCardRow(tracks, play, menu) }
}

@Composable
private fun TrackCardRow(tracks: List<Track>, play: (List<Track>, Int, Boolean) -> Unit, menu: (Track, MenuContext) -> Unit) {
    val s = LocalStrings.current
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
            Column(
                Modifier.width(142.dp).clip(RoundedCornerShape(18.dp))
                    .combinedClickable(onClick = { play(tracks, i, false) }, onLongClick = { menu(t, MenuContext()) }),
            ) {
                ArtworkImage(t, Modifier.size(142.dp), corner = 18.dp, sizeHint = 142.dp)
                Spacer(Modifier.height(8.dp))
                Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artistOr(s), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeHeader(onSearch: () -> Unit, onSettings: () -> Unit) {
    val s = LocalStrings.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (TimeFmt.greetingSlot(hour)) { 0 -> s.greetingMorning; 1 -> s.greetingDay; 2 -> s.greetingEvening; else -> s.greetingNight }
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.auralis_logo_small), contentDescription = "AURALIS", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("$greeting,", style = MaterialTheme.typography.titleMedium, color = Aur.TextSecondary)
                Text(s.homeSubtitle, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            CircleIconButton(Icons.Rounded.Settings, s.navSettings, onSettings, size = 42.dp)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), 0.06f).clickable(onClick = onSearch).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Aur.TextSecondary)
            Spacer(Modifier.width(10.dp))
            Text(s.searchHint, style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary)
        }
    }
}

@Composable
private fun ContinueCard(track: Track, isCurrent: Boolean, playing: Boolean, onPlay: () -> Unit, onOpen: () -> Unit) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(184.dp).clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(accent.secondary.copy(alpha = 0.55f), Color(0xFF1A1440), accent.primary.copy(alpha = 0.35f))))
            .clickable(onClick = onOpen),
    ) {
        ArtworkImage(track, Modifier.align(Alignment.CenterEnd).size(184.dp), corner = 0.dp, sizeHint = 200.dp)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2140F33), 0.55f to Color(0xB3140F33), 1f to Color.Transparent)))
        Column(Modifier.padding(20.dp).fillMaxWidth(0.66f).align(Alignment.CenterStart)) {
            Text((if (isCurrent) s.nowPlaying else s.continueListening).uppercase(), style = MaterialTheme.typography.labelSmall, color = accent.primary)
            Spacer(Modifier.height(6.dp))
            Text(track.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(track.artistOr(s), style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).size(52.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.primary, accent.secondary))).clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, s.play, tint = Aur.Obsidian, modifier = Modifier.size(30.dp)) }
    }
}

@Composable
fun AlbumCard(a: Album, size: androidx.compose.ui.unit.Dp = 150.dp, onClick: () -> Unit) {
    val s = LocalStrings.current
    Column(Modifier.width(size).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)) {
        ArtworkImage(a.coverTrack, Modifier.size(size), corner = 18.dp, sizeHint = size)
        Spacer(Modifier.height(8.dp))
        Text(a.title.ifBlank { s.unknownAlbum }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(a.artist.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ArtistCircle(a: Artist, onClick: () -> Unit) {
    val s = LocalStrings.current
    Column(Modifier.width(104.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        ArtworkImage(a.coverTrack, Modifier.size(96.dp), shape = CircleShape, sizeHint = 96.dp)
        Spacer(Modifier.height(8.dp))
        Text(a.name.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(s.songsCount(a.tracks.size), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1)
    }
}

