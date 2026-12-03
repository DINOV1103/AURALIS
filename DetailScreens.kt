package uz.dinov.auralis.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.Recommendations
import uz.dinov.auralis.domain.TimeFmt

/** Albom/ijrochi/papka/janr/to'plam ekranlari uchun umumiy shablon. */
@Composable
private fun TrackListScreen(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    cover: Track?,
    circleCover: Boolean = false,
    header: (@Composable () -> Unit)? = null,
) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val state by playerState()
    val menu = LocalTrackMenu.current
    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomContentPadding)) {
            item { DetailHero(title, subtitle, cover, circleCover, onBack = { nav.popBackStack() }) }
            item { PlayShuffleRow(onPlay = { container.player.playTracks(tracks) }, onShuffle = { container.player.playTracks(tracks, shuffle = true) }) }
            if (header != null) item { header() }
            if (tracks.isEmpty()) item { EmptyState(Icons.Rounded.MusicNote, s.nothingYet, "") }
            itemsIndexed(tracks, key = { i, t -> "${t.id}_$i" }) { i, t ->
                TrackRow(t, onClick = { container.player.playTracks(tracks, i) }, onMore = { menu(t, MenuContext()) }, isCurrent = state.trackId == t.id, isPlaying = state.isPlaying)
            }
        }
    }
}

@Composable
fun DetailHero(title: String, subtitle: String, cover: Track?, circle: Boolean, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(accent.secondary.copy(alpha = 0.35f), Color.Transparent))))
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, s.back) }
                Spacer(Modifier.weight(1f))
                actions()
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ArtworkImage(cover, Modifier.size(200.dp), corner = 28.dp, sizeHint = 220.dp, shape = if (circle) CircleShape else RoundedCornerShape(28.dp))
                Spacer(Modifier.height(18.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary, textAlign = TextAlign.Center, maxLines = 2)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun AlbumScreen(id: Long) {
    val s = LocalStrings.current
    val lib by librarySnapshot()
    val album = lib.albums.firstOrNull { it.id == id }
    val tracks = album?.tracks.orEmpty()
    val year = album?.year?.takeIf { it > 0 }?.let { " · $it" }.orEmpty()
    TrackListScreen(
        album?.title?.ifBlank { s.unknownAlbum } ?: s.unknownAlbum,
        "${album?.artist?.ifBlank { s.unknownArtist } ?: ""}$year · ${s.songsCount(tracks.size)} · ${TimeFmt.duration(album?.durationMs ?: 0)}",
        tracks, album?.coverTrack,
    )
}

@Composable
fun ArtistScreen(name: String) {
    val s = LocalStrings.current
    val nav = LocalNav.current
    val lib by librarySnapshot()
    val artist = lib.artists.firstOrNull { it.name == name }
    val tracks = artist?.tracks.orEmpty()
    val albums = remember(lib, name) { lib.albums.filter { a -> a.tracks.any { it.artist == name } } }
    TrackListScreen(
        name.ifBlank { s.unknownArtist },
        "${s.albumsCount(artist?.albumCount ?: 0)} · ${s.songsCount(tracks.size)}",
        tracks, artist?.coverTrack, circleCover = true,
        header = if (albums.size > 1) ({
            Column {
                SectionHeader(s.albums)
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
                    items(albums, key = { it.id }) { a -> AlbumCard(a, 130.dp) { nav.go(Routes.album(a.id)) } }
                }
                Spacer(Modifier.height(8.dp))
                SectionHeader(s.songs)
            }
        }) else null,
    )
}

@Composable
fun FolderScreen(path: String) {
    val s = LocalStrings.current
    val lib by librarySnapshot()
    val folder = lib.folders.firstOrNull { it.path == path }
    val tracks = folder?.tracks.orEmpty().sortedBy { it.fileName.lowercase() }
    TrackListScreen(folder?.name ?: path, "$path · ${s.songsCount(tracks.size)}", tracks, tracks.firstOrNull())
}

@Composable
fun GenreScreen(name: String) {
    val s = LocalStrings.current
    val lib by librarySnapshot()
    val g = lib.genres.firstOrNull { it.name == name }
    val tracks = g?.tracks.orEmpty()
    TrackListScreen(name, s.songsCount(tracks.size), tracks, tracks.firstOrNull())
}

@Composable
fun CollectionScreen(kind: String) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val lib by librarySnapshot()
    val favIds by container.library.favoriteIds.collectAsStateWithLifecycle()
    val recent by container.stats.recent.collectAsStateWithLifecycle()
    val top by container.stats.top.collectAsStateWithLifecycle()
    val all by container.stats.allCounts.collectAsStateWithLifecycle()
    val visible = remember(lib) { lib.tracks.mapTo(HashSet()) { it.id } }
    val (title, tracks) = remember(kind, lib, favIds, recent, top, all, s) {
        when (kind) {
            Collections.FAVORITES -> s.favorites to favIds.mapNotNull { lib.byId[it] }.filter { it.id in visible }
            Collections.RECENT -> s.recentlyPlayed to recent.mapNotNull { lib.byId[it.trackId] }.filter { it.id in visible }
            Collections.MOST -> s.mostPlayed to top.mapNotNull { lib.byId[it.trackId] }.filter { it.id in visible }
            Collections.ADDED -> s.recentlyAdded to lib.tracks.sortedByDescending { it.dateAddedSec }.take(100)
            Collections.FOR_YOU -> s.forYou to Recommendations.forYou(lib.tracks, all, favIds, System.currentTimeMillis(), 60)
            else -> s.allSongs to lib.tracks
        }
    }
    TrackListScreen(title, s.songsCount(tracks.size), tracks, tracks.firstOrNull())
}

@Composable
fun PlaylistScreen(id: Long) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val state by playerState()
    val menu = LocalTrackMenu.current
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val p = playlists.firstOrNull { it.playlist.id == id }
    // Har qatorga barqaror uid: sudrash paytida LazyColumn kaliti o'zgarmaydi (pleylistda bir trek bir necha marta bo'lishi mumkin)
    val items = remember { mutableStateListOf<Pair<Int, Track>>() }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(p?.tracks) { if (!dragging && p != null) { items.clear(); items.addAll(p.tracks.mapIndexed { i, t -> i to t }) } }
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val header = 2
    val reorder = rememberReorderState(listState, header, { items.size },
        onMove = { from, to -> dragging = true; items.add(to, items.removeAt(from)) },
        onEnd = { _, _ -> scope.launch { container.playlists.setOrder(id, items.map { it.second.id }); dragging = false } },
    )
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri: Uri? ->
        if (uri != null && p != null) scope.launch { container.message(if (container.playlists.exportM3u(p, uri)) s.exported else s.exportFailed) }
    }

    if (p == null) {
        AuroraBackground { Column { TopBar(s.playlists, onBack = { nav.popBackStack() }); EmptyState(Icons.AutoMirrored.Rounded.PlaylistPlay, s.nothingYet, "") } }
        return
    }
    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = BottomContentPadding)) {
            item(key = "hero") {
                DetailHero(p.playlist.name, s.songsCount(p.tracks.size) + if (p.missing > 0) " · ${s.missingTracks(p.missing)}" else "", p.tracks.firstOrNull(), false, onBack = { nav.popBackStack() }) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, s.more) }
                        DropdownMenu(menuOpen, { menuOpen = false }, containerColor = Color(0xFF1B2335)) {
                            DropdownMenuItem(text = { Text(s.rename) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menuOpen = false; renaming = true })
                            DropdownMenuItem(text = { Text(s.exportM3u) }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null) }, onClick = { menuOpen = false; exporter.launch("${p.playlist.name}.m3u") })
                            DropdownMenuItem(text = { Text(s.delete, color = Aur.Danger) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Aur.Danger) }, onClick = { menuOpen = false; deleting = true })
                        }
                    }
                }
            }
            item(key = "actions") {
                Column {
                    PlayShuffleRow(onPlay = { container.player.playTracks(items.map { it.second }) }, onShuffle = { container.player.playTracks(items.map { it.second }, shuffle = true) })
                    if (items.size > 1) Text(s.dragToReorder, style = MaterialTheme.typography.bodySmall, color = Aur.TextTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                }
            }
            if (items.isEmpty()) item(key = "empty") { EmptyState(Icons.AutoMirrored.Rounded.PlaylistPlay, s.playlists, s.playlistEmpty) }
            itemsIndexed(items, key = { _, row -> "row${row.first}" }) { i, row ->
                val t = row.second
                TrackRow(
                    t, onClick = { container.player.playTracks(items.map { it.second }, i) }, onMore = { menu(t, MenuContext(playlistId = id, indexInPlaylist = i)) },
                    modifier = Modifier.reorderItem(reorder, i).background(if (reorder.draggingIndex == i) Color(0xFF1B2335) else Color.Transparent),
                    isCurrent = state.trackId == t.id, isPlaying = state.isPlaying,
                    trailing = {
                        Box(Modifier.size(40.dp).clip(CircleShape).dragHandle(reorder, row.first) { items.indexOfFirst { it.first == row.first } }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DragHandle, s.dragToReorder, tint = Aur.TextTertiary)
                        }
                    },
                )
            }
        }
    }
    if (renaming) TextInputDialog(s.rename, s.playlistName, p.playlist.name, onDismiss = { renaming = false }) { name ->
        renaming = false; scope.launch { container.playlists.rename(id, name) }
    }
    if (deleting) ConfirmDialog(s.delete, s.deletePlaylistConfirm(p.playlist.name), s.delete, onDismiss = { deleting = false }, danger = true) {
        deleting = false
        scope.launch { container.playlists.delete(id) }
        nav.popBackStack()
    }
}
