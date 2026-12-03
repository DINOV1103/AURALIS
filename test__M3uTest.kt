package uz.dinov.auralis.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.dinov.auralis.data.Track

class M3uTest {
    private fun track(id: Long, title: String, artist: String, path: String) = Track(
        id = id, uri = "content://media/external/audio/media/$id", title = title, artist = artist, album = "A", albumArtist = "",
        albumId = 1, durationMs = 200_000, trackNumber = 0, discNumber = 0, year = 0, genre = "", sizeBytes = 1000 + id,
        mimeType = "audio/mpeg", dateAddedSec = id, dateModifiedSec = id, path = path, folder = "Music",
        fileName = path.substringAfterLast('/'), bitrate = 0, source = Track.SOURCE_MEDIASTORE, isDuplicate = false,
        titleKey = TextNorm.sortKey(title), searchKey = TextNorm.key("$title $artist"),
    )

    private val lib = listOf(
        track(1, "Yolg'iz", "Sevara", "/storage/emulated/0/Music/yolgiz.mp3"),
        track(2, "Bahor", "Shahzoda", "/storage/emulated/0/Download/bahor.flac"),
        track(3, "Tun", "Ozodbek", "/storage/emulated/0/Music/tun.ogg"),
    )

    @Test fun roundTripWriteParseMatch() {
        val text = M3u.write("Mening", lib)
        val entries = M3u.parse(text)
        assertEquals(3, entries.size)
        assertEquals(200, entries[0].durationSec)
        assertEquals("Sevara - Yolg'iz", entries[0].title)
        assertEquals(listOf(1L, 2L, 3L), M3u.match(entries, lib).map { it.id })
    }

    @Test fun matchesByFileNameAndLabelSkipsUnknown() {
        val text = """
            #EXTM3U
            #EXTINF:180,Shahzoda - Bahor
            D:\Musiqa\boshqa_nom.flac
            tun.ogg
            #EXTINF:10,Yo'q - Mavjud emas
            /sdcard/none.mp3
        """.trimIndent()
        val matched = M3u.match(M3u.parse(text), lib)
        assertEquals(listOf(2L, 3L), matched.map { it.id })
    }
}
