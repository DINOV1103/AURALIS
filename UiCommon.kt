package uz.dinov.auralis.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay
import uz.dinov.auralis.AppContainer
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.LibrarySnapshot
import uz.dinov.auralis.playback.PlayerUiState

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer berilmagan") }
val LocalNav = staticCompositionLocalOf<NavHostController> { error("NavController berilmagan") }
val LocalTrackMenu = staticCompositionLocalOf<(Track, MenuContext) -> Unit> { { _, _ -> } }

/** Trek menyusi qayerdan ochilgani (pleylist ichida bo'lsa "olib tashlash" ham ko'rinadi). */
data class MenuContext(val playlistId: Long? = null, val indexInPlaylist: Int = -1)

object Routes {
    const val UNKNOWN = "~"
    const val HOME = "home"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val LYRICS = "lyrics"
    const val EQUALIZER = "equalizer"
    const val STATS = "stats"
    const val FOLDERS = "folders"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val ALBUM = "album/{id}"
    const val ARTIST = "artist/{name}"
    const val FOLDER = "folder/{path}"
    const val GENRE = "genre/{name}"
    const val PLAYLIST = "playlist/{id}"
    const val COLLECTION = "collection/{kind}"

    fun album(id: Long) = "album/$id"
    fun artist(name: String) = "artist/${Uri.encode(name.ifEmpty { UNKNOWN })}"
    fun folder(path: String) = "folder/${Uri.encode(path)}"
    fun genre(name: String) = "genre/${Uri.encode(name)}"
    fun playlist(id: Long) = "playlist/$id"
    fun collection(kind: String) = "collection/$kind"

    val tabs = setOf(HOME, LIBRARY, SEARCH, SETTINGS)
    val fullscreen = setOf(PLAYER, LYRICS)
}

object Collections {
    const val FAVORITES = "favorites"
    const val RECENT = "recent"
    const val MOST = "most"
    const val ADDED = "added"
    const val FOR_YOU = "foryou"
    const val ALL = "all"
}

@Composable
fun playerState(): State<PlayerUiState> = LocalContainer.current.player.state.collectAsStateWithLifecycle()

@Composable
fun librarySnapshot(): State<LibrarySnapshot> = LocalContainer.current.library.snapshot.collectAsStateWithLifecycle()

/**
 * Ijro pozitsiyasi: faqat ekran ko'rinib turganda va ijro bo'layotganda yangilanadi (batareya tejaladi).
 */
@Composable
fun rememberPosition(intervalMs: Long = 250): State<Long> {
    val container = LocalContainer.current
    val state by container.player.state.collectAsStateWithLifecycle()
    val pos = remember { mutableLongStateOf(container.player.currentPosition) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.isPlaying, state.mediaId) {
        pos.longValue = container.player.currentPosition
        if (!state.isPlaying) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                pos.longValue = container.player.currentPosition
                delay(intervalMs)
            }
        }
    }
    return pos
}

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }
