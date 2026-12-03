package uz.dinov.auralis.playback

import android.os.SystemClock

/**
 * Haqiqiy tinglash vaqtini o'lchaydi (faqat ijro bo'layotgan vaqt). Yozuv sharti:
 * kamida 30 soniya yoki qisqa qo'shiqlarda davomiylikning yarmi (kamida 10 s).
 * Sof mantiq — unit testlanadi (soat tashqaridan beriladi).
 */
class ListenTracker(
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClock: () -> Long = { System.currentTimeMillis() },
    private val onRecord: (Session) -> Unit,
) {
    data class Session(val key: String, val durationMs: Long, val startedAt: Long, val listenedMs: Long, val completed: Boolean)

    private var key: String? = null
    private var durationMs = 0L
    private var startedAt = 0L
    private var accumulated = 0L
    private var playingSince: Long? = null

    fun onItem(newKey: String?, newDurationMs: Long, previousCompleted: Boolean) {
        finish(previousCompleted)
        key = newKey; durationMs = newDurationMs; startedAt = wallClock(); accumulated = 0L
        if (playingSince != null) playingSince = clock()
    }

    fun onDuration(ms: Long) { if (ms > 0) durationMs = ms }

    fun onPlaying(playing: Boolean) {
        val now = clock()
        if (playing) { if (playingSince == null) playingSince = now }
        else playingSince?.let { accumulated += now - it; playingSince = null }
    }

    fun listenedMs(): Long = accumulated + (playingSince?.let { clock() - it } ?: 0L)

    fun finish(completed: Boolean) {
        val k = key ?: return
        val listened = listenedMs()
        playingSince = playingSince?.let { clock() }
        accumulated = 0L
        key = null
        if (qualifies(listened, durationMs)) onRecord(Session(k, durationMs, startedAt, listened, completed))
    }

    companion object {
        fun qualifies(listenedMs: Long, durationMs: Long): Boolean {
            if (listenedMs >= 30_000) return true
            return durationMs in 1..59_999 && listenedMs >= maxOf(10_000, durationMs / 2)
        }
    }
}
