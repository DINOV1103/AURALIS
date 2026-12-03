@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Uyqu taymeri. Ilova jarayonida (foreground xizmat tirik bo'lgan vaqtda) ishlaydi, shuning uchun
 * ilova yopilgan yoki ekran qulflangan holatda ham to'g'ri ishlaydi. So'nish: oxirgi 30 soniyada ovoz
 * asta-sekin pasayadi, keyin ijro to'xtaydi va ovoz asl holatiga qaytariladi.
 */
class SleepTimer(private val scope: CoroutineScope) {
    data class State(
        val active: Boolean = false,
        val endAtElapsed: Long = 0,
        val totalMs: Long = 0,
        val endOfTrack: Boolean = false,
        val fade: Boolean = true,
    ) {
        fun remainingMs(now: Long = SystemClock.elapsedRealtime()): Long = if (active && !endOfTrack) (endAtElapsed - now).coerceAtLeast(0) else 0
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var job: Job? = null

    fun start(durationMs: Long, fade: Boolean) {
        cancel()
        val end = SystemClock.elapsedRealtime() + durationMs
        _state.value = State(active = true, endAtElapsed = end, totalMs = durationMs, fade = fade)
        job = scope.launch(Dispatchers.Main) {
            while (true) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) break
                if (fade && left <= FADE_MS) {
                    PlaybackHub.fadeVolume = (left.toFloat() / FADE_MS).coerceIn(0f, 1f).let { it * it }
                    PlaybackHub.applyVolume()
                    delay(200)
                } else delay(minOf(1000L, left - FADE_MS).coerceAtLeast(200L))
            }
            PlaybackHub.player?.pause()
            delay(300)
            PlaybackHub.fadeVolume = 1f
            PlaybackHub.applyVolume()
            _state.value = State()
            PlaybackHub.emit(HubEvent.SleepTimerFinished)
        }
    }

    /** Joriy qo'shiq tugagach to'xtash (ExoPlayer pauseAtEndOfMediaItems). */
    fun startEndOfTrack() {
        cancel()
        PlaybackHub.player?.pauseAtEndOfMediaItems = true
        _state.value = State(active = true, endOfTrack = true)
    }

    /** Xizmat: pleer qo'shiq oxirida to'xtaganda chaqiradi. */
    fun onPausedAtEndOfItem() {
        if (!_state.value.endOfTrack) return
        PlaybackHub.player?.pauseAtEndOfMediaItems = false
        _state.value = State()
        PlaybackHub.emit(HubEvent.SleepTimerFinished)
    }

    fun cancel() {
        job?.cancel(); job = null
        if (_state.value.endOfTrack) PlaybackHub.player?.pauseAtEndOfMediaItems = false
        if (PlaybackHub.fadeVolume != 1f) { PlaybackHub.fadeVolume = 1f; PlaybackHub.applyVolume() }
        _state.value = State()
    }

    companion object { const val FADE_MS = 30_000L }
}
