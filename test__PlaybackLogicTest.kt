package uz.dinov.auralis.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.dinov.auralis.data.SettingsRepository
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.data.TrackPlayCount
import uz.dinov.auralis.domain.LibraryOps
import uz.dinov.auralis.domain.Recommendations
import uz.dinov.auralis.domain.SortField
import uz.dinov.auralis.domain.TextNorm

class PlaybackLogicTest {
    @Test fun listenThresholds() {
        assertTrue(ListenTracker.qualifies(30_000, 240_000))
        assertFalse(ListenTracker.qualifies(29_999, 240_000))
        assertTrue(ListenTracker.qualifies(20_000, 40_000))   // qisqa trek: yarmi
        assertFalse(ListenTracker.qualifies(9_000, 15_000))   // kamida 10 s
        assertFalse(ListenTracker.qualifies(15_000, 0))
    }

    @Test fun trackerCountsOnlyPlayingTime() {
        var now = 0L
        val recorded = mutableListOf<ListenTracker.Session>()
        val tr = ListenTracker(clock = { now }, wallClock = { 1_000L }, onRecord = { recorded += it })
        tr.onItem("1", 200_000, false)
        tr.onPlaying(true); now += 20_000
        tr.onPlaying(false); now += 60_000          // pauza hisoblanmaydi
        tr.onPlaying(true); now += 15_000
        assertEquals(35_000, tr.listenedMs())
        tr.onItem("2", 200_000, previousCompleted = true)
        assertEquals(1, recorded.size)
        assertEquals("1", recorded[0].key)
        assertEquals(35_000, recorded[0].listenedMs)
        assertTrue(recorded[0].completed)
        now += 5_000
        tr.finish(false)                             // 5 s — yozilmaydi
        assertEquals(1, recorded.size)
    }

    @Test fun sortSettingParsing() {
        assertEquals(SortField.ARTIST, SettingsRepository.parseSort("ARTIST:0").field)
        assertFalse(SettingsRepository.parseSort("ARTIST:0").ascending)
        assertEquals(SortField.TITLE, SettingsRepository.parseSort("garbage").field)
        assertTrue(SettingsRepository.parseSort(null).ascending)
    }

    private fun t(id: Long, artist: String, genre: String = "") = Track(
        id = id, uri = "u$id", title = "T$id", artist = artist, album = "A", albumArtist = "", albumId = id, durationMs = 200_000,
        trackNumber = 0, discNumber = 0, year = 0, genre = genre, sizeBytes = id, mimeType = "audio/mpeg", dateAddedSec = id,
        dateModifiedSec = id, path = "", folder = "Music", fileName = "t$id.mp3", bitrate = 0, source = 0, isDuplicate = false,
        titleKey = TextNorm.sortKey("T$id"), searchKey = LibraryOps.buildSearchKey("T$id", artist, "A", genre, "Music", "t$id.mp3"),
    )

    @Test fun recommendationsUseOnlyLocalLibraryAndHistory() {
        val lib = listOf(t(1, "Sevara", "Pop"), t(2, "Sevara", "Pop"), t(3, "Sevara"), t(4, "Boshqa", "Rock"), t(5, "Boshqa2"))
        val now = 100L * 86_400_000L
        val counts = listOf(TrackPlayCount(1, plays = 12, listenedMs = 1, lastPlayed = now - 10 * 86_400_000L))
        val rec = Recommendations.forYou(lib, counts, favorites = emptySet(), now = now)
        assertTrue(rec.isNotEmpty())
        assertTrue(rec.all { it in lib })
        assertEquals(setOf(2L, 3L), rec.take(2).map { it.id }.toSet()) // o'sha ijrochi birinchi
        assertTrue(rec.none { it.id == 5L })                         // aloqasi yo'q trek tavsiya qilinmaydi
        assertTrue(Recommendations.forYou(lib, emptyList(), emptySet(), now).isEmpty()) // tarix yo'q — tavsiya yo'q (soxta emas)
    }
}
