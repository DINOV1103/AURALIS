package uz.dinov.auralis.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import uz.dinov.auralis.data.PlaylistWithTracks
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.Album
import uz.dinov.auralis.domain.Artist
import uz.dinov.auralis.domain.FolderInfo
import uz.dinov.auralis.domain.GenreInfo
import uz.dinov.auralis.domain.LibraryOps
import uz.dinov.auralis.domain.TextNorm

private data class SearchResults(
    val songs: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<PlaylistWithTracks> = emptyList(),
    val folders: List<FolderInfo> = emptyList(),
    val genres: List<GenreInfo> = emptyList(),
) {
    val isEmpty get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty() && folders.isEmpty() && genres.isEmpty()
}

/** Tezkor oflayn qidiruv (debounce + oldindan tayyorlangan normallashtirilgan kalitlar, fon oqimida). */
@Composable
fun SearchScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val lib by librarySnapshot()
    val state by playerState()
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val menu = LocalTrackMenu.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(SearchResults()) }
    val focus = remember { FocusRequester() }
    val accent = LocalAccent.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(lib, playlists) {
        snapshotFlow { query }.debounce(220).distinctUntilChanged().collectLatest { q ->
            results = if (q.isBlank()) SearchResults() else withContext(Dispatchers.Default) {
                val tokens = TextNorm.tokens(q)
                fun match(text: String) = TextNorm.key(text).let { k -> tokens.all { k.contains(it) } }
                SearchResults(
                    songs = LibraryOps.search(lib.tracks, q, 100),
                    albums = lib.albums.filter { match(it.title + " " + it.artist) }.take(20),
                    artists = lib.artists.filter { match(it.name) }.take(20),
                    playlists = playlists.filter { match(it.playlist.name) }.take(20),
                    folders = lib.folders.filter { match(it.path) }.take(20),
                    genres = lib.genres.filter { match(it.name) }.take(20),
                )
            }
        }
    }
    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomContentPadding)) {
            item {
                Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(s.navSearch, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
                    TextField(
                        value = query, onValueChange = { query = it.take(100) },
                        placeholder = { Text(s.searchHint) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Clear, s.close) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        shape = RoundedCornerShape(18.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0x14FFFFFF), unfocusedContainerColor = Color(0x0FFFFFFF),
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = accent.primary,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
            if (query.isBlank()) {
                item { EmptyState(Icons.Rounded.Search, s.navSearch, s.searchPrompt) }
            } else if (results.isEmpty) {
                item { EmptyState(Icons.Rounded.SearchOff, s.searchEmpty, s.searchPrompt) }
            } else {
                if (results.songs.isNotEmpty()) {
                    item { SectionHeader("${s.songs} · ${results.songs.size}") }
                    itemsIndexed(results.songs, key = { _, t -> "s" + t.id }) { i, t ->
                        TrackRow(t, onClick = { container.player.playTracks(results.songs, i) }, onMore = { menu(t, MenuContext()) }, isCurrent = state.trackId == t.id, isPlaying = state.isPlaying)
                    }
                }
                if (results.albums.isNotEmpty()) {
                    item { SectionHeader(s.albums) }
                    items(results.albums, key = { "al" + it.id }) { a -> ListEntry(a.coverTrack, a.title.ifBlank { s.unknownAlbum }, a.artist.ifBlank { s.unknownArtist }) { nav.go(Routes.album(a.id)) } }
                }
                if (results.artists.isNotEmpty()) {
                    item { SectionHeader(s.artists) }
                    items(results.artists, key = { "ar" + it.name }) { a -> ListEntry(a.coverTrack, a.name.ifBlank { s.unknownArtist }, s.songsCount(a.tracks.size), circle = true) { nav.go(Routes.artist(a.name)) } }
                }
                if (results.playlists.isNotEmpty()) {
                    item { SectionHeader(s.playlists) }
                    items(results.playlists, key = { "pl" + it.playlist.id }) { p -> IconEntry(Icons.AutoMirrored.Rounded.PlaylistPlay, p.playlist.name, s.songsCount(p.tracks.size)) { nav.go(Routes.playlist(p.playlist.id)) } }
                }
                if (results.genres.isNotEmpty()) {
                    item { SectionHeader(s.genres) }
                    items(results.genres, key = { "g" + it.name }) { g -> IconEntry(Icons.Rounded.Category, g.name, s.songsCount(g.tracks.size)) { nav.go(Routes.genre(g.name)) } }
                }
                if (results.folders.isNotEmpty()) {
                    item { SectionHeader(s.folders) }
                    items(results.folders, key = { "f" + it.path }) { f -> IconEntry(Icons.Rounded.Folder, f.name, f.path) { nav.go(Routes.folder(f.path)) } }
                }
            }
        }
    }
}

