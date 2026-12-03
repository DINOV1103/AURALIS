package uz.dinov.auralis.ui

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.TimeFmt
import uz.dinov.auralis.playback.PlaybackHub
import java.text.DateFormat
import java.util.Date

@Composable
fun TrackMenuSheet(track: Track, ctx: MenuContext, onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favs by container.library.favoriteIds.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showPlaylists by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val isFav = track.id in favs

    val deleter = rememberDeleter(track) { ok ->
        if (ok) {
            scope.launch {
                container.library.removeDeleted(listOf(track.id))
                val q = container.player.state.value.queue
                q.indices.reversed().filter { q[it].trackId == track.id }.forEach { container.player.removeAt(it) }
                container.message(s.deleted)
            }
        } else container.message(s.deleteFailed)
        onDismiss()
    }

    if (!showPlaylists && !showInfo && !confirmDelete && !deleting) {
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Color(0xFF121827), contentColor = Aur.TextPrimary) {
            Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState())) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtworkImage(track, Modifier.size(56.dp), corner = 14.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${track.artistOr(s)} · ${TimeFmt.duration(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color(0x14FFFFFF))
                MenuItem(Icons.Rounded.PlayArrow, s.play) { container.player.playTracks(listOf(track)); onDismiss() }
                MenuItem(Icons.Rounded.SkipNext, s.playNext) { container.player.playNext(listOf(track)); container.message(s.playingNext); onDismiss() }
                MenuItem(Icons.AutoMirrored.Rounded.QueueMusic, s.addToQueue) { container.player.addToQueue(listOf(track)); container.message(s.addedToQueue); onDismiss() }
                MenuItem(Icons.AutoMirrored.Rounded.PlaylistAdd, s.addToPlaylist) { showPlaylists = true }
                MenuItem(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (isFav) s.removeFromFavorites else s.addToFavorites) {
                    scope.launch { container.library.toggleFavorite(track.id) }; onDismiss()
                }
                if (ctx.playlistId != null && ctx.indexInPlaylist >= 0) {
                    MenuItem(Icons.Rounded.RemoveCircleOutline, s.removeFromPlaylist) {
                        scope.launch { container.playlists.removeAt(ctx.playlistId, ctx.indexInPlaylist) }; onDismiss()
                    }
                }
                MenuItem(Icons.Rounded.Album, s.goToAlbum) { onDismiss(); nav.go(Routes.album(track.albumId)) }
                MenuItem(Icons.Rounded.Person, s.goToArtist) { onDismiss(); nav.go(Routes.artist(track.artist)) }
                MenuItem(Icons.Rounded.Info, s.trackInfo) { showInfo = true }
                MenuItem(Icons.Rounded.Share, s.share) { shareTrack(context, track); onDismiss() }
                MenuItem(Icons.Rounded.VisibilityOff, s.hideFromLibrary) {
                    scope.launch { container.library.hide(track.id) }; container.message(s.hiddenMsg); onDismiss()
                }
                MenuItem(Icons.Rounded.Delete, s.deleteFile, tint = Aur.Danger) { confirmDelete = true }
                Spacer(Modifier.size(12.dp))
            }
        }
    }

    if (showPlaylists) AddToPlaylistDialog(listOf(track), onDismiss = onDismiss)
    if (showInfo) TrackInfoDialog(track, onDismiss = onDismiss)
    if (confirmDelete) {
        ConfirmDialog(s.deleteConfirmTitle, s.deleteConfirmBody(track.fileName.ifBlank { track.title }), s.delete, onDismiss = onDismiss, danger = true) {
            confirmDelete = false
            deleting = true
            deleter()
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, tint: Color = Aur.TextPrimary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (tint == Aur.TextPrimary) LocalAccent.current.primary else tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
fun AddToPlaylistDialog(tracks: List<Track>, onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        TextInputDialog(s.newPlaylist, s.playlistName, "", onDismiss = onDismiss) { name ->
            scope.launch { container.playlists.create(name, tracks.map { it.id }); container.message(s.addedToPlaylist(name)) }
            onDismiss()
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151B2B),
        title = { Text(s.addToPlaylist) },
        text = {
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().clickable { creating = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, tint = LocalAccent.current.primary); Spacer(Modifier.width(12.dp)); Text(s.newPlaylist, style = MaterialTheme.typography.titleSmall)
                    }
                }
                items(playlists, key = { it.playlist.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            scope.launch { container.playlists.addTracks(p.playlist.id, tracks.map { it.id }); container.message(s.addedToPlaylist(p.playlist.name)) }
                            onDismiss()
                        }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkImage(p.tracks.firstOrNull(), Modifier.size(40.dp), corner = 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(p.playlist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.songsCount(p.tracks.size), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { SmallTextButton(s.cancel, onDismiss) },
    )
}

@Composable
fun TrackInfoDialog(track: Track, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val info by PlaybackHub.audioInfo.collectAsStateWithLifecycle()
    val live = info?.takeIf { it.mediaId == track.id.toString() }
    val rows = buildList {
        add(s.infoTitle to track.title)
        add(s.infoArtist to track.artistOr(s))
        add(s.infoAlbum to track.albumOr(s))
        if (track.genre.isNotBlank()) add(s.infoGenre to track.genre)
        add(s.infoDuration to TimeFmt.duration(track.durationMs))
        if (track.trackNumber > 0) add(s.infoTrackNo to track.trackNumber.toString())
        if (track.year > 0) add(s.infoYear to track.year.toString())
        add(s.infoFormat to (live?.codec ?: track.extension.ifBlank { "—" }))
        live?.sampleRateHz?.let { add(s.infoSampleRate to "${it / 1000.0} kHz") }
        live?.channels?.let { add(s.infoChannels to it.toString()) }
        val br = live?.bitrateBps ?: track.bitrate.takeIf { it > 0 }
        br?.let { add(s.infoBitrate to "${it / 1000} kbps") }
        add(s.infoSize to TimeFmt.fileSize(track.sizeBytes))
        add(s.infoMime to track.mimeType.ifBlank { "—" })
        add(s.infoDateAdded to DateFormat.getDateInstance().format(Date(track.dateAddedSec * 1000)))
        add(s.infoPath to (track.path.ifBlank { track.folder + "/" + track.fileName }))
        add(s.infoSource to if (track.isFromSaf) s.sourceSaf else s.sourceMediaStore)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151B2B),
        title = { Text(s.trackInfo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.forEach { (k, v) ->
                    Text(k, style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
                    Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
                }
            }
        },
        confirmButton = { SmallTextButton(s.close, onDismiss) },
    )
}

@Composable
fun TextInputDialog(title: String, label: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val s = LocalStrings.current
    var text by remember { mutableStateOf(initial) }
    val accent = LocalAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151B2B),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(80) }, label = { Text(label) }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent.primary, cursorColor = accent.primary, focusedLabelColor = accent.primary),
            )
        },
        confirmButton = { SmallTextButton(s.save) { if (text.isNotBlank()) onConfirm(text.trim()) } },
        dismissButton = { SmallTextButton(s.cancel, onDismiss) },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, danger: Boolean = false, onConfirm: () -> Unit) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151B2B),
        title = { Text(title) },
        text = { Text(body, color = Aur.TextSecondary) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm) { Text(confirm, color = if (danger) Aur.Danger else LocalAccent.current.primary) }
        },
        dismissButton = { SmallTextButton(s.cancel, onDismiss) },
    )
}

fun shareTrack(context: Context, track: Track) {
    val uri = Uri.parse(track.uri)
    val send = Intent(Intent.ACTION_SEND)
        .setType(track.mimeType.ifBlank { "audio/*" })
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(send, track.title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * Faylni haqiqiy o'chirish — faqat ilova ichidagi tasdiqdan keyin va Android tizimi ruxsati bilan:
 *  Android 11+: MediaStore.createDeleteRequest (tizim dialogi),
 *  Android 10: RecoverableSecurityException orqali tizim dialogi,
 *  Android 8–9: WRITE_EXTERNAL_STORAGE ruxsati faqat shu paytda so'raladi,
 *  SAF fayllar: DocumentsContract.deleteDocument.
 */
@Composable
private fun rememberDeleter(track: Track, onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = Uri.parse(track.uri)
    val sender = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT == 29) scope.launch { onResult(withContext(Dispatchers.IO) { runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false) }) }
            else onResult(true)
        } else onResult(false)
    }
    val doDelete: () -> Unit = {
        scope.launch {
            if (track.isFromSaf) {
                onResult(withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false) })
            } else if (Build.VERSION.SDK_INT >= 30) {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                sender.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } else {
                try {
                    val ok = withContext(Dispatchers.IO) { context.contentResolver.delete(uri, null, null) > 0 }
                    onResult(ok)
                } catch (e: SecurityException) {
                    if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
                        sender.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                    } else onResult(false)
                }
            }
        }
    }
    val writePerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) doDelete() else onResult(false) }
    return {
        if (Build.VERSION.SDK_INT <= 28 && !track.isFromSaf &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) writePerm.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else doDelete()
    }
}
