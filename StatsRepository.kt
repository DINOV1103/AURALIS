package uz.dinov.auralis.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import java.util.TimeZone

data class StatsSummary(
    val totalMs: Long = 0,
    val todayMs: Long = 0,
    val weekMs: Long = 0,
    val songsPlayed: Int = 0,
    val events: Int = 0,
    val topTracks: List<TrackPlayCount> = emptyList(),
    val topArtists: List<NamePlayCount> = emptyList(),
    val topGenres: List<NamePlayCount> = emptyList(),
    val last7Days: List<DayTotal> = emptyList(),
)

/** Tinglash statistikasi faqat haqiqiy PlayEvent yozuvlaridan hisoblanadi (soxta ma'lumot yo'q). */
class StatsRepository(private val db: AuralisDatabase, scope: CoroutineScope) {
    private val dao = db.stats()

    val recent: StateFlow<List<TrackPlayCount>> = dao.observeRecent(60).stateIn(scope, SharingStarted.Eagerly, emptyList())
    val top: StateFlow<List<TrackPlayCount>> = dao.observeTopTracks(60).stateIn(scope, SharingStarted.Eagerly, emptyList())
    val allCounts: StateFlow<List<TrackPlayCount>> = dao.observeAllTrackCounts().stateIn(scope, SharingStarted.Eagerly, emptyList())
    fun history(limit: Int = 200): Flow<List<PlayEvent>> = dao.observeHistory(limit)

    fun summary(): Flow<StatsSummary> {
        val now = System.currentTimeMillis()
        val tz = TimeZone.getDefault().getOffset(now).toLong()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val weekStart = startOfDay - 6 * 86_400_000L
        return combine(
            combine(dao.observeListenedSince(0), dao.observeListenedSince(startOfDay), dao.observeListenedSince(weekStart)) { a, b, c -> Triple(a, b, c) },
            combine(dao.observeDistinctTracks(), dao.observeCount()) { a, b -> a to b },
            dao.observeTopTracks(10),
            combine(dao.observeTopArtists(8), dao.observeTopGenres(6)) { a, g -> a to g },
            dao.observeDailyTotals(weekStart, tz),
        ) { totals, counts, tracks, ag, days ->
            StatsSummary(
                totalMs = totals.first, todayMs = totals.second, weekMs = totals.third,
                songsPlayed = counts.first, events = counts.second, topTracks = tracks,
                topArtists = ag.first, topGenres = ag.second, last7Days = days,
            )
        }
    }

    suspend fun record(e: PlayEvent) = dao.insert(e)
    suspend fun clear() = dao.clear()
}
