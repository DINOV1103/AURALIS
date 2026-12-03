@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.dinov.auralis.data.AuralisDatabase
import uz.dinov.auralis.data.SettingsRepository
import uz.dinov.auralis.data.Track

data class QueueEntry(val mediaId: String, val trackId: Long?, val title: String, val artist: String)

data class PlayerUiState(
    val connected: Boolean = false,
    val mediaId: String? = null,
    val trackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUri: Uri? = null,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val buffering: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = -1,
    val hasMedia: Boolean = false,
)

/**
 * UI tomoni: MediaController orqali PlaybackService bilan bog'lanadi.
 * Barcha buyruqlar sessiya orqali o'tadi — bildirishnoma, qulf ekrani va vidjet bilan bir xil holat.
 */
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
    private val db: AuralisDatabase,
    private val settings: SettingsRepository,
) {
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()
    private var restoreAttempted = false
    private val pending = ArrayList<(MediaController) -> Unit>()

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: run { future = null; return@addListener }
            controller = c
            c.addListener(listener)
            refresh(c)
            pending.toList().forEach { it(c) }
            pending.clear()
            maybeRestore(c)
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
        _state.value = _state.value.copy(connected = false)
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else { pending += block; connect() }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            (player as? MediaController)?.let { refresh(it, events.contains(Player.EVENT_TIMELINE_CHANGED) || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) }
        }
    }

    private fun refresh(c: MediaController, queueChanged: Boolean = true) {
        val item = c.currentMediaItem
        val md = item?.mediaMetadata
        val queue = if (queueChanged) (0 until c.mediaItemCount).map { i ->
            val m = c.getMediaItemAt(i)
            QueueEntry(m.mediaId, MediaItems.trackId(m), m.mediaMetadata.title?.toString().orEmpty(), m.mediaMetadata.artist?.toString().orEmpty())
        } else _state.value.queue
        _state.value = PlayerUiState(
            connected = true,
            mediaId = item?.mediaId,
            trackId = MediaItems.trackId(item),
            title = md?.title?.toString().orEmpty(),
            artist = md?.artist?.toString().orEmpty(),
            album = md?.albumTitle?.toString().orEmpty(),
            artworkUri = md?.artworkUri,
            isPlaying = c.isPlaying,
            playWhenReady = c.playWhenReady,
            buffering = c.playbackState == Player.STATE_BUFFERING,
            durationMs = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            speed = c.playbackParameters.speed,
            queue = queue,
            currentIndex = c.currentMediaItemIndex,
            hasMedia = c.mediaItemCount > 0,
        )
    }

    /** Ilova qayta ochilganda oxirgi navbat va pozitsiyani tiklash (avtomatik ijro qilinmaydi). */
    private fun maybeRestore(c: MediaController) {
        if (restoreAttempted || c.mediaItemCount > 0) return
        restoreAttempted = true
        scope.launch {
            val s = settings.awaitLoaded()
            if (!s.restorePlayback) return@launch
            val ids = db.queue().getAll().map { it.trackId }
            if (ids.isEmpty()) return@launch
            val tracks = db.tracks().getByIds(ids).associateBy { it.id }
            val items = ids.mapNotNull { tracks[it] }.map { MediaItems.from(it) }
            if (items.isEmpty() || c.mediaItemCount > 0) return@launch
            c.setMediaItems(items, s.queueIndex.coerceIn(0, items.size - 1), s.queuePositionMs)
            c.prepare()
        }
    }

    val currentPosition: Long get() = controller?.currentPosition ?: 0L
    val bufferedPosition: Long get() = controller?.bufferedPosition ?: 0L

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val items = tracks.map { MediaItems.from(it) }
        withController { c ->
            c.shuffleModeEnabled = shuffle
            val start = if (shuffle) tracks.indices.random() else startIndex.coerceIn(0, items.size - 1)
            c.setMediaItems(items, start, 0L)
            c.prepare()
            c.play()
        }
    }

    fun playUri(uri: Uri, title: String) = withController { c ->
        c.setMediaItem(MediaItems.external(uri, title)); c.prepare(); c.play()
    }

    fun playNext(tracks: List<Track>) = withController { c ->
        val items = tracks.map { MediaItems.from(it) }
        if (c.mediaItemCount == 0) { c.setMediaItems(items); c.prepare() }
        else c.addMediaItems(c.currentMediaItemIndex + 1, items)
    }

    fun addToQueue(tracks: List<Track>) = withController { c ->
        val items = tracks.map { MediaItems.from(it) }
        if (c.mediaItemCount == 0) { c.setMediaItems(items); c.prepare() } else c.addMediaItems(items)
    }

    fun togglePlay() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(c.currentMediaItemIndex, 0)
            c.play()
        }
    }

    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() else if (it.repeatMode == Player.REPEAT_MODE_ALL) it.seekTo(0, 0) }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms.coerceAtLeast(0)) }
    fun skipTo(index: Int) = withController { c -> if (index in 0 until c.mediaItemCount) { c.seekTo(index, 0); c.play() } }
    fun removeAt(index: Int) = withController { c -> if (index in 0 until c.mediaItemCount) c.removeMediaItem(index) }
    fun move(from: Int, to: Int) = withController { c -> if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) c.moveMediaItem(from, to) }
    fun clearQueue() = withController { it.clearMediaItems() }
    fun setShuffle(on: Boolean) = withController { it.shuffleModeEnabled = on }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun setSpeed(speed: Float) {
        withController { it.playbackParameters = PlaybackParameters(speed) }
        scope.launch { settings.setPlaybackSpeed(speed) }
    }

    fun currentItem(): MediaItem? = controller?.currentMediaItem
}
