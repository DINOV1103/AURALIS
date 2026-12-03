@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.dinov.auralis.AuralisApp
import uz.dinov.auralis.MainActivity
import uz.dinov.auralis.R
import uz.dinov.auralis.data.PlayEvent
import uz.dinov.auralis.widget.WidgetSync

/** PCM tahlil/balans protsessorini audio zanjirga qo'shadi (gapless va tezlik saqlanadi). */
class AuralisRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    init { setEnableAudioFloatOutput(false) }
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
        DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf<AudioProcessor>(AuralisAudioProcessor()))
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
}

/**
 * Media3 MediaSessionService: fon rejimi, qulf ekrani, bildirishnoma, Bluetooth/simli quloqchin tugmalari,
 * audio fokus (qo'ng'iroq paytida pauza), quloqchin uzilganda pauza, navbat va pozitsiyani saqlash.
 * Ijro Activity hayot siklidan mustaqil.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as AuralisApp).container
    private lateinit var tracker: ListenTracker
    private var saveQueueJob: Job? = null
    private var consecutiveErrors = 0

    override fun onCreate() {
        super.onCreate()
        val c = container
        val s = c.settings.settings.value
        player = ExoPlayer.Builder(this, AuralisRenderersFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(s.pauseOnDisconnect)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        player.setAudioSessionId(c.effects.sessionId)
        player.playbackParameters = PlaybackParameters(s.playbackSpeed)
        player.shuffleModeEnabled = s.shuffle
        player.repeatMode = s.repeatMode
        PlaybackHub.attach(player)

        tracker = ListenTracker(onRecord = record@{ sess ->
            val id = sess.key.toLongOrNull() ?: return@record
            val t = c.library.snapshot.value.byId[id]
            scope.launch(Dispatchers.IO) {
                c.stats.record(
                    PlayEvent(
                        trackId = id, title = t?.title.orEmpty(), artist = t?.artist.orEmpty(), album = t?.album.orEmpty(),
                        genre = t?.genre.orEmpty(), startedAt = sess.startedAt, listenedMs = sess.listenedMs, completed = sess.completed,
                    )
                )
            }
        })

        player.addListener(listener)

        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
        val pi = PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player)
            .setSessionActivity(pi)
            .setCallback(SessionCallback())
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).setChannelName(R.string.notification_channel_name).build()
        )

        // Sozlamalar o'zgarishi: quloqchin harakati, ReplayGain
        scope.launch {
            c.settings.settings.map { it.pauseOnDisconnect }.distinctUntilChanged().collect { player.setHandleAudioBecomingNoisy(it) }
        }
        scope.launch {
            c.settings.settings.map { it.replayGain }.distinctUntilChanged().collect { updateReplayGain() }
        }
        // Ijro paytida pozitsiyani davriy saqlash (ilova kutilmaganda yopilsa ham tiklanadi)
        scope.launch {
            while (isActive) {
                delay(15_000)
                if (player.isPlaying) saveState()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) {
            saveState()
            stopSelf()
        }
    }

    override fun onDestroy() {
        tracker.finish(false)
        saveState()
        player.removeListener(listener)
        PlaybackHub.detach(player)
        PlaybackHub.clearTrackInfo()
        session?.run { player.release(); release() }
        session = null
        scope.cancel()
        super.onDestroy()
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            tracker.onPlaying(isPlaying)
            if (!isPlaying) saveState()
            if (isPlaying) container.effects.apply(container.settings.settings.value)
            WidgetSync.push(this@PlaybackService, player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            tracker.onItem(mediaItem?.mediaId, player.duration.takeIf { it != C.TIME_UNSET } ?: 0L, completed)
            PlaybackHub.clearTrackInfo()
            PlaybackHub.replayGainVolume = 1f
            PlaybackHub.applyVolume()
            scheduleQueueSave()
            WidgetSync.push(this@PlaybackService, player)
        }

        override fun onTracksChanged(tracks: Tracks) {
            val id = player.currentMediaItem?.mediaId ?: return
            PlaybackHub.onTracks(id, tracks)
            updateReplayGain()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrors = 0
                player.duration.takeIf { it != C.TIME_UNSET }?.let { tracker.onDuration(it) }
            }
            if (playbackState == Player.STATE_ENDED) tracker.finish(true)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) container.sleepTimer.onPausedAtEndOfItem()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) scheduleQueueSave()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = saveState()
        override fun onRepeatModeChanged(repeatMode: Int) = saveState()

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            container.effects.rebind(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            // O'chirilgan/ruxsatsiz/buzilgan fayl: foydalanuvchiga xabar beriladi va keyingisiga o'tiladi
            val title = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty()
            PlaybackHub.emit(HubEvent.Skipped(title))
            consecutiveErrors++
            if (consecutiveErrors <= 5 && player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            } else {
                consecutiveErrors = 0
                player.stop()
            }
            if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) container.library.requestRescan()
        }
    }

    private fun updateReplayGain() {
        val enabled = container.settings.settings.value.replayGain
        val db = PlaybackHub.embedded.value?.takeIf { it.mediaId == player.currentMediaItem?.mediaId }?.replayGainDb
        // Faqat susaytirish: musbat ReplayGain kuchaytirmaydi (kliplanish xavfi yo'q)
        PlaybackHub.replayGainVolume = if (enabled && db != null) Gain.dbToLinear(db.coerceAtMost(0f)) else 1f
        PlaybackHub.applyVolume()
    }

    private fun scheduleQueueSave() {
        saveQueueJob?.cancel()
        saveQueueJob = scope.launch {
            delay(800)
            val ids = (0 until player.mediaItemCount).mapNotNull { MediaItems.trackId(player.getMediaItemAt(it)) }
            container.db.queue().replace(ids)
            saveState()
        }
    }

    private fun saveState() {
        if (!::player.isInitialized) return
        val idx = player.currentMediaItemIndex
        val pos = player.currentPosition.coerceAtLeast(0)
        val shuffle = player.shuffleModeEnabled
        val repeat = player.repeatMode
        val s = container.settings
        container.appScope.launch { s.setQueueState(idx, pos, shuffle, repeat) }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val lib = container.library.snapshot.value.byId
            return Futures.immediateFuture(mediaItems.mapNotNull { MediaItems.resolve(it) { id -> lib[id] } }.toMutableList())
        }

        /** Bluetooth/quloqchin "play" bosilganda ilova yopiq bo'lsa — oxirgi navbat tiklanadi. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val c = container
            val s = c.settings.awaitLoaded()
            val ids = c.db.queue().getAll().map { it.trackId }
            val tracks = c.db.tracks().getByIds(ids).associateBy { it.id }
            val items = ids.mapNotNull { tracks[it] }.map { MediaItems.from(it) }
            if (items.isEmpty()) throw IllegalStateException("Saqlangan navbat yo'q")
            MediaSession.MediaItemsWithStartPosition(items, s.queueIndex.coerceIn(0, items.size - 1), s.queuePositionMs)
        }
    }
}
