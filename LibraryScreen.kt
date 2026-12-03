package uz.dinov.auralis.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.data.PlaylistWithTracks
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.LibraryOps
import uz.dinov.auralis.domain.SortField
import uz.dinov.auralis.domain.SortSpec

private enum class LibTab { SONGS, ALBUMS, ARTISTS, FOLDERS, PLAYLISTS, GENRES }

@Composable
fun LibraryScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val lib by librarySnapshot()
    val state by playerState()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val favIds by container.library.favoriteIds.collectAsStateWithLifecycle()
    val recent by container.stats.recent.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val menu = LocalTrackMenu.current
    var tab by rememberSaveable { mutableStateOf(LibTab.SONGS) }
    var sortOpen by remember { mutableStateOf(false) }
    var newPlaylist by remember { mutableStateOf(false) }
    val grid = settings.libraryGrid
    val sort = settings.librarySort
    val sorted = remember(lib.tracks, sort) { LibraryOps.sort(lib.tracks, sort) }
    val gridState = rememberLazyGridState()
    val context = LocalContext.current

    val m3uPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()?.substringBeforeLast('.') ?: "M3U"
            val r = container.playlists.importM3u(uri, name, lib.tracks)
            container.message(if (r != null) s.importResult(r.second, r.third) else s.exportFailed)
        }
    }

    val cols = when (tab) {
        LibTab.ALBUMS, LibTab.ARTISTS -> if (grid) 2 else 1
        else -> 1
    }
    val headerCount = 4

    AuroraBackground {
        Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                state = gridState,
                contentPadding = PaddingValues(bottom = BottomContentPadding),
                modifier = Modifier.fillMaxSize(),
            ) {
                full("top") {
                    TopBar(s.library, onBack = null, subtitle = s.songsCount(lib.tracks.size)) {
                        IconButton(onClick = { container.library.requestRescan() }) { Icon(Icons.Rounded.Refresh, s.rescan) }
                        Box {
                            IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, s.sortBy) }
                            SortMenu(sortOpen, sort, onDismiss = { sortOpen = false }) { scope.launch { container.settings.setLibrarySort(it) } }
                        }
                        IconButton(onClick = { scope.launch { container.settings.setLibraryGrid(!grid) } }) {
                            Icon(if (grid) Icons.AutoMirrored.Rounded.List else Icons.Rounded.GridView, if (grid) s.listView else s.gridView)
                        }
                    }
                }
                full("tiles") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        item { QuickTile(Icons.AutoMirrored.Rounded.PlaylistPlay, s.playlists, playlists.size.toString()) { tab = LibTab.PLAYLISTS } }
                        item { QuickTile(Icons.Rounded.Favorite, s.favorites, favIds.size.toString()) { nav.go(Routes.collection(Collections.FAVORITES)) } }
                        item { QuickTile(Icons.Rounded.History, s.recentlyPlayed, recent.size.toString()) { nav.go(Routes.collection(Collections.RECENT)) } }
                        item { QuickTile(Icons.AutoMirrored.Rounded.TrendingUp, s.mostPlayed, "") { nav.go(Routes.collection(Collections.MOST)) } }
                        item { QuickTile(Icons.Rounded.NewReleases, s.recentlyAdded, "") { nav.go(Routes.collection(Collections.ADDED)) } }
                    }
                }
                full("tabs") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                        val all = listOf(
                            LibTab.SONGS to (s.songs to Icons.Rounded.MusicNote), LibTab.ALBUMS to (s.albums to Icons.Rounded.Album),
                            LibTab.ARTISTS to (s.artists to Icons.Rounded.Person), LibTab.FOLDERS to (s.folders to Icons.Rounded.Folder),
                            LibTab.PLAYLISTS to (s.playlists to Icons.AutoMirrored.Rounded.PlaylistPlay), LibTab.GENRES to (s.genres to Icons.Rounded.Category),
                        )
                        items(all, key = { it.first.name }) { (t, p) -> PillChip(p.first, tab == t, { tab = t }, icon = p.second) }
                    }
                }
                full("actions") {
                    when (tab) {
                        LibTab.SONGS -> PlayShuffleRow(onPlay = { container.player.playTracks(sorted) }, onShuffle = { container.player.playTracks(sorted, shuffle = true) })
                        LibTab.PLAYLISTS -> Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostButton(s.newPlaylist, { newPlaylist = true }, icon = Icons.Rounded.Add)
                            GhostButton(s.importM3u, { m3uPicker.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/*", "text/*", "application/octet-stream")) }, icon = Icons.Rounded.FileDownload)
                        }
                        else -> Spacer(Modifier.height(4.dp))
                    }
                }
                when (tab) {
                    LibTab.SONGS -> itemsIndexed(sorted, key = { _, t -> t.id }) { i, t ->
                        TrackRow(t, onClick = { container.player.playTracks(sorted, i) }, onMore = { menu(t, MenuContext()) }, isCurrent = state.trackId == t.id, isPlaying = state.isPlaying)
                    }
                    LibTab.ALBUMS -> if (grid) items(lib.albums, key = { it.id }) { a ->
                        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) { AlbumCard(a, 160.dp) { nav.go(Routes.album(a.id)) } }
                    } else items(lib.albums, key = { it.id }) { a ->
                        ListEntry(a.coverTrack, a.title.ifBlank { s.unknownAlbum }, "${a.artist.ifBlank { s.unknownArtist }} · ${s.songsCount(a.tracks.size)}") { nav.go(Routes.album(a.id)) }
                    }
                    LibTab.ARTISTS -> if (grid) items(lib.artists, key = { "ar" + it.name }) { a ->
                        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) { ArtistCircle(a) { nav.go(Routes.artist(a.name)) } }
                    } else items(lib.artists, key = { "ar" + it.name }) { a ->
                        ListEntry(a.coverTrack, a.name.ifBlank { s.unknownArtist }, "${s.albumsCount(a.albumCount)} · ${s.songsCount(a.tracks.size)}", circle = true) { nav.go(Routes.artist(a.name)) }
                    }
                    LibTab.FOLDERS -> items(lib.folders, key = { "f" + it.path }) { f ->
                        IconEntry(Icons.Rounded.Folder, f.name, "${f.path} · ${s.songsCount(f.tracks.size)}") { nav.go(Routes.folder(f.path)) }
                    }
                    LibTab.GENRES -> items(lib.genres, key = { "g" + it.name }) { g ->
                        IconEntry(Icons.Rounded.Category, g.name, s.songsCount(g.tracks.size)) { nav.go(Routes.genre(g.name)) }
                    }
                    LibTab.PLAYLISTS -> {
                        if (playlists.isEmpty()) full("plEmpty") { EmptyState(Icons.AutoMirrored.Rounded.PlaylistPlay, s.playlists, s.nothingYet) }
                        items(playlists, key = { "pl" + it.playlist.id }) { p -> PlaylistEntry(p) { nav.go(Routes.playlist(p.playlist.id)) } }
                    }
                }
                if (lib.loaded && lib.tracks.isEmpty() && tab != LibTab.PLAYLISTS) full("empty") {
                    EmptyState(Icons.Rounded.MusicNote, s.emptyLibraryTitle, s.emptyLibraryBody) {
                        GhostButton(s.rescan, { container.library.requestRescan() }, icon = Icons.Rounded.Refresh)
                    }
                }
            }

            if (tab == LibTab.SONGS && sort.field in setOf(SortField.TITLE, SortField.ARTIST, SortField.ALBUM) && sorted.size > 30) {
                val index = remember(sorted, sort) { LibraryOps.letterIndex(sorted, sort.field) }
                AlphabetRail(
                    letters = index.keys.toList(),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp, top = 120.dp, bottom = 180.dp),
                ) { letter -> index[letter]?.let { scope.launch { gridState.scrollToItem(it + headerCount) } } }
            }
        }
    }

    if (newPlaylist) {
        TextInputDialog(s.newPlaylist, s.playlistName, "", onDismiss = { newPlaylist = false }) { name ->
            newPlaylist = false
            scope.launch { container.playlists.create(name) }
        }
    }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
fun PlayShuffleRow(onPlay: () -> Unit, onShuffle: () -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GradientButton(s.playAll, onPlay, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow)
        GhostButton(s.shuffleAll, onShuffle, Modifier.weight(1f), icon = Icons.Rounded.Shuffle)
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, count: String, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Column(
        Modifier.width(96.dp).glass(RoundedCornerShape(20.dp), 0.06f).clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(accent.primary.copy(alpha = 0.25f), accent.secondary.copy(alpha = 0.35f)))), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Aur.TextPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count.isNotEmpty()) Text(count, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
    }
}

@Composable
fun ListEntry(track: Track?, title: String, subtitle: String, circle: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ArtworkImage(track, Modifier.size(56.dp), corner = 14.dp, sizeHint = 56.dp, shape = if (circle) CircleShape else RoundedCornerShape(14.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun IconEntry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).glass(RoundedCornerShape(14.dp), 0.06f), contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent.primary) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaylistEntry(p: PlaylistWithTracks, onClick: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ArtworkImage(p.tracks.firstOrNull(), Modifier.size(56.dp), corner = 14.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(p.playlist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.songsCount(p.tracks.size), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
        }
        CircleIconButton(Icons.Rounded.PlayArrow, s.play, { container.player.playTracks(p.tracks) }, size = 40.dp)
    }
}

@Composable
private fun SortMenu(open: Boolean, current: SortSpec, onDismiss: () -> Unit, onPick: (SortSpec) -> Unit) {
    val s = LocalStrings.current
    DropdownMenu(expanded = open, onDismissRequest = onDismiss, containerColor = Color(0xFF1B2335)) {
        listOf(SortField.TITLE to s.sortTitle, SortField.ARTIST to s.sortArtist, SortField.ALBUM to s.sortAlbum, SortField.DURATION to s.sortDuration, SortField.DATE_ADDED to s.sortDate).forEach { (f, label) ->
            DropdownMenuItem(
                text = { Text(label) },
                leadingIcon = { if (current.field == f) Icon(Icons.Rounded.Check, null, tint = LocalAccent.current.primary) else Spacer(Modifier.size(24.dp)) },
                onClick = { onPick(current.copy(field = f)); onDismiss() },
            )
        }
        HorizontalDivider(color = Color(0x22FFFFFF))
        DropdownMenuItem(text = { Text(s.ascending) }, leadingIcon = { if (current.ascending) Icon(Icons.Rounded.Check, null) else Spacer(Modifier.size(24.dp)) }, onClick = { onPick(current.copy(ascending = true)); onDismiss() })
        DropdownMenuItem(text = { Text(s.descending) }, leadingIcon = { if (!current.ascending) Icon(Icons.Rounded.Check, null) else Spacer(Modifier.size(24.dp)) }, onClick = { onPick(current.copy(ascending = false)); onDismiss() })
    }
}

/** Alifbo bo'yicha tez o'tish paneli (bosish yoki surish). */
@Composable
fun AlphabetRail(letters: List<Char>, modifier: Modifier = Modifier, onLetter: (Char) -> Unit) {
    if (letters.size < 2) return
    var height by remember { mutableIntStateOf(1) }
    val pick: (Float) -> Unit = { y -> onLetter(letters[((y / height) * letters.size).toInt().coerceIn(0, letters.size - 1)]) }
    Column(
        modifier.fillMaxHeight().width(22.dp).clip(RoundedCornerShape(11.dp)).background(Color(0x14FFFFFF))
            .onSizeChanged { height = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectVerticalDragGestures(onDragStart = { o -> pick(o.y) }) { change, _ -> pick(change.position.y) }
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { c ->
            Text(c.toString(), style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary, modifier = Modifier.clickable { onLetter(c) })
        }
    }
}
