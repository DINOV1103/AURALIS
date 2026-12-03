package uz.dinov.auralis.domain

import uz.dinov.auralis.data.Track
import uz.dinov.auralis.data.TrackPlayCount

/**
 * Faqat foydalanuvchining o'z kutubxonasi va haqiqiy tinglash tarixiga asoslangan tavsiyalar (oflayn).
 * Onlayn kontent simulyatsiya qilinmaydi.
 */
object Recommendations {
    fun forYou(
        library: List<Track>,
        counts: List<TrackPlayCount>,
        favorites: Set<Long>,
        now: Long,
        limit: Int = 20,
    ): List<Track> {
        if (library.isEmpty() || counts.isEmpty()) return emptyList()
        val byId = library.associateBy { it.id }
        val artistScore = HashMap<String, Double>()
        val genreScore = HashMap<String, Double>()
        val albumScore = HashMap<Long, Double>()
        for (c in counts) {
            val t = byId[c.trackId] ?: continue
            val ageDays = ((now - c.lastPlayed) / 86_400_000.0).coerceAtLeast(0.0)
            val w = c.plays * (1.0 / (1.0 + ageDays / 30.0)) + if (c.trackId in favorites) 2.0 else 0.0
            if (t.artist.isNotBlank()) artistScore.merge(t.artist, w, Double::plus)
            if (t.genre.isNotBlank()) genreScore.merge(t.genre, w * 0.6, Double::plus)
            albumScore.merge(t.albumId, w * 0.4, Double::plus)
        }
        val playedRecently = counts.filter { now - it.lastPlayed < 3 * 86_400_000L }.mapTo(HashSet()) { it.trackId }
        val playCount = counts.associate { it.trackId to it.plays }
        return library.asSequence()
            .filter { it.id !in playedRecently }
            .map { t ->
                var s = (artistScore[t.artist] ?: 0.0) + (genreScore[t.genre] ?: 0.0) + (albumScore[t.albumId] ?: 0.0)
                val plays = playCount[t.id] ?: 0
                // Kashfiyot: hali tinglanmagan, lekin didga mos treklar oldinga; ko'p tinglanganlar pastga
                if (plays == 0) s *= 1.15 else s /= (1.0 + plays * 0.15)
                if (t.id in favorites) s += 1.0
                t to s
            }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { "${it.artist}|${it.albumId}|${it.titleKey}" }
            .take(limit)
            .toList()
    }

    /** Sevimli, lekin 30 kundan beri tinglanmagan qo'shiqlar. */
    fun forgottenFavorites(library: List<Track>, counts: List<TrackPlayCount>, favorites: Set<Long>, now: Long): List<Track> {
        val last = counts.associate { it.trackId to it.lastPlayed }
        return library.filter { it.id in favorites && now - (last[it.id] ?: 0L) > 30L * 86_400_000L }.take(20)
    }
}
