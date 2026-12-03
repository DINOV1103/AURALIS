package uz.dinov.auralis.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.Flow
import uz.dinov.auralis.AppContainer
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.playback.HubEvent
import uz.dinov.auralis.playback.PlaybackHub

@Composable
fun AuralisRoot(container: AppContainer, openPlayerRequests: Flow<Unit>) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    if (!settings.loaded) return
    val strings = stringsFor(settings.language)
    val player by container.player.state.collectAsStateWithLifecycle()
    val lib by container.library.snapshot.collectAsStateWithLifecycle()
    val current = player.trackId?.let { lib.byId[it] }
    val accent = rememberArtworkAccent(current)
    CompositionLocalProvider(LocalStrings provides strings, LocalContainer provides container) {
        AuralisTheme(ThemeFlags(settings.amoled, settings.animationLevel), accent) {
            if (!settings.onboardingDone) OnboardingScreen()
            else MainScaffold(openPlayerRequests)
        }
    }
}

@Composable
private fun MainScaffold(openPlayerRequests: Flow<Unit>) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    var menuTarget by remember { mutableStateOf<Pair<Track, MenuContext>?>(null) }

    LaunchedEffect(Unit) { openPlayerRequests.collect { nav.go(Routes.PLAYER) } }
    LaunchedEffect(Unit) { container.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(s) {
        PlaybackHub.events.collect { e ->
            when (e) {
                is HubEvent.Skipped -> snackbar.showSnackbar(s.skippedUnavailable(e.title.ifBlank { "?" }))
                HubEvent.SleepTimerFinished -> snackbar.showSnackbar(s.timerFinished)
            }
        }
    }

    CompositionLocalProvider(LocalNav provides nav, LocalTrackMenu provides { t, ctx -> menuTarget = t to ctx }) {
        Box(Modifier.fillMaxSize().background(LocalThemeFlags.current.background)) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(160)) },
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(Routes.HOME) { HomeScreen() }
                composable(Routes.LIBRARY) { LibraryScreen() }
                composable(Routes.SEARCH) { SearchScreen() }
                composable(Routes.SETTINGS) { SettingsScreen() }
                composable(
                    Routes.PLAYER,
                    enterTransition = { slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(320)) },
                    exitTransition = { fadeOut(tween(160)) },
                    popExitTransition = { slideOutVertically(tween(260)) { it / 3 } + fadeOut(tween(220)) },
                ) { NowPlayingScreen() }
                composable(Routes.LYRICS) { LyricsScreen() }
                composable(Routes.EQUALIZER) { EqualizerScreen() }
                composable(Routes.STATS) { StatsScreen() }
                composable(Routes.FOLDERS) { FoldersSettingsScreen() }
                composable(Routes.ABOUT) { AboutScreen() }
                composable(Routes.PRIVACY) { PrivacyScreen() }
                composable(Routes.ALBUM, listOf(navArgument("id") { type = NavType.LongType })) { AlbumScreen(it.arguments?.getLong("id") ?: 0L) }
                composable(Routes.ARTIST, listOf(navArgument("name") { type = NavType.StringType })) {
                    ArtistScreen((it.arguments?.getString("name") ?: "").let { n -> if (n == Routes.UNKNOWN) "" else n })
                }
                composable(Routes.FOLDER, listOf(navArgument("path") { type = NavType.StringType })) { FolderScreen(it.arguments?.getString("path") ?: "") }
                composable(Routes.GENRE, listOf(navArgument("name") { type = NavType.StringType })) { GenreScreen(it.arguments?.getString("name") ?: "") }
                composable(Routes.PLAYLIST, listOf(navArgument("id") { type = NavType.LongType })) { PlaylistScreen(it.arguments?.getLong("id") ?: 0L) }
                composable(Routes.COLLECTION, listOf(navArgument("kind") { type = NavType.StringType })) { CollectionScreen(it.arguments?.getString("kind") ?: Collections.ALL) }
            }

            val fullscreen = route in Routes.fullscreen
            val showBottomBar = route != null && route != Routes.EQUALIZER && !fullscreen
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                AnimatedVisibility(visible = !fullscreen, enter = fadeIn(), exit = fadeOut()) {
                    MiniPlayer(onOpen = { nav.go(Routes.PLAYER) })
                }
                AnimatedVisibility(visible = showBottomBar, enter = fadeIn(), exit = fadeOut()) {
                    BottomBar(route, onSelect = { target ->
                        if (target == Routes.PLAYER) nav.go(Routes.PLAYER)
                        else nav.navigate(target) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
                if (!showBottomBar) Spacer(Modifier.navigationBarsPadding())
            }
            SnackbarHost(
                snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (showBottomBar) 150.dp else 24.dp),
            ) { data ->
                Snackbar(data, containerColor = Color(0xF21B2335), contentColor = Aur.TextPrimary, shape = RoundedCornerShape(16.dp))
            }
        }

        menuTarget?.let { (track, ctx) ->
            TrackMenuSheet(track, ctx, onDismiss = { menuTarget = null })
        }
    }
}

/** Har bir ekran pastki panel va mini-pleer ostida qolmasligi uchun. */
val BottomContentPadding = 168.dp

@Composable
private fun BottomBar(route: String?, onSelect: (String) -> Unit) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(68.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF0141A2B), Color(0xF20D111D))))
                .border(1.dp, GlassBorder, RoundedCornerShape(26.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            NavItem(Icons.Outlined.Home, s.navHome, route == Routes.HOME) { onSelect(Routes.HOME) }
            NavItem(Icons.Outlined.LibraryMusic, s.navLibrary, route == Routes.LIBRARY) { onSelect(Routes.LIBRARY) }
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(54.dp)
                        .shadow(18.dp, CircleShape, ambientColor = accent.secondary, spotColor = accent.primary)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent.primary, Aur.Blue, accent.secondary)))
                        .clickable { onSelect(Routes.PLAYER) }
                        .semantics { contentDescription = s.navPlayer },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF0E1220)), contentAlignment = Alignment.Center) {
                        WaveGlyph(Modifier.size(26.dp))
                    }
                }
            }
            NavItem(Icons.Outlined.Search, s.navSearch, route == Routes.SEARCH) { onSelect(Routes.SEARCH) }
            NavItem(Icons.Outlined.Settings, s.navSettings, route == Routes.SETTINGS) { onSelect(Routes.SETTINGS) }
        }
    }
}

/** Markaziy tugmadagi to'lqin belgisi (brend elementi; statik ikonka). */
@Composable
fun WaveGlyph(modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    Canvas(modifier) {
        val heights = floatArrayOf(0.35f, 0.7f, 1f, 0.6f, 0.85f, 0.45f, 0.25f)
        val n = heights.size
        val gap = size.width / (n * 2f - 1f)
        val brush = Brush.horizontalGradient(listOf(accent.primary, Aur.Violet, Aur.Magenta))
        for (i in 0 until n) {
            val h = size.height * heights[i]
            drawRoundRect(brush, Offset(i * gap * 2f, (size.height - h) / 2f), Size(gap, h), CornerRadius(gap / 2f))
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val view = LocalView.current
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable {
            view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }.padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = if (selected) accent.primary else Aur.TextSecondary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) accent.primary else Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val state by playerState()
    val lib by librarySnapshot()
    if (!state.hasMedia) return
    val track = state.trackId?.let { lib.byId[it] }
    val pos by rememberPosition(500)
    val view = LocalView.current
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xF2182038), Color(0xF21E1838))))
                .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onOpen),
        ) {
            Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(track, Modifier.size(44.dp), corner = 12.dp, sizeHint = 44.dp, shape = CircleShape)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.title.ifBlank { s.nothingPlaying }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.artist.ifBlank { s.unknownArtist }, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = {
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    container.player.togglePlay()
                }) {
                    Icon(if (state.playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.playWhenReady) s.pause else s.play, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { container.player.next() }) { Icon(Icons.Rounded.SkipNext, s.next, modifier = Modifier.size(28.dp)) }
            }
            val frac = if (state.durationMs > 0) pos.toFloat() / state.durationMs else 0f
            GradientProgress(frac, Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp), height = 2.dp)
        }
    }
}
