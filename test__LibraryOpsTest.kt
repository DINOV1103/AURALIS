package uz.dinov.auralis.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.dinov.auralis.data.MediaScanner
import uz.dinov.auralis.data.Track

class LibraryOpsTest {
    private fun t(
        id: Long, title: String, artist: String = "Artist", album: String = "Album", albumId: Long = 1, dur: Long = 180_000,
        size: Long = 5_000_000, folder: String = "Music", added: Long = id, genre: String = "", source: Int = Track.SOURCE_MEDIASTORE,
    ) = Track(
        id = id, uri = "content://x/$id", title = title, artist = artist, album = album, albumArtist = "", albumId = albumId,
        durationMs = dur, trackNumber = id.toInt(), discNumber = 1, year = 2020, genre = genre, sizeBytes = size, mimeType = "audio/mpeg",
        dateAddedSec = added, dateModifiedSec = added, path = "/storage/emulated/0/$folder/$title.mp3", folder = folder,
        fileName = "$title.mp3", bitrate = 320_000, source = source, isDuplicate = false,
        titleKey = TextNorm.sortKey(title), searchKey = LibraryOps.buildSearchKey(title, artist, album, genre, folder, "$title.mp3"),
    )

    @Test fun duplicatesKeepOneCopyPreferringMusicFolder() {
        val a = t(1, "Song", folder = "Download", added = 5)
        val b = t(2, "Song", folder = "Music", added = 9)
        val c = t(3, "Song", folder = "Telegram", added = 1)
        val other = t(4, "Song", size = 4_000_000) // hajmi farq qiladi — dublikat emas
        val marked = LibraryOps.markDuplicates(listOf(a, b, c, other)).associateBy { it.id }
        assertFalse(marked.getValue(2).isDuplicate)
        assertTrue(marked.getValue(1).isDuplicate)
        assertTrue(marked.getValue(3).isDuplicate)
        assertFalse(marked.getValue(4).isDuplicate)
    }

    @Test fun durationToleranceTwoSeconds() {
        val a = t(1, "X", dur = 180_400)
        val b = t(2, "X", dur = 180_900)
        assertEquals(LibraryOps.dupKey(a), LibraryOps.dupKey(b))
    }

    @Test fun sortingByEachField() {
        val list = listOf(t(1, "Bravo", "Zed", dur = 300_000, added = 3), t(2, "alpha", "Amy", dur = 100_000, added = 1), t(3, "Charlie", "Mo", dur = 200_000, added = 2))
        assertEquals(listOf(2L, 1L, 3L), LibraryOps.sort(list, SortSpec(SortField.TITLE)).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), LibraryOps.sort(list, SortSpec(SortField.TITLE, false)).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), LibraryOps.sort(list, SortSpec(SortField.ARTIST)).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), LibraryOps.sort(list, SortSpec(SortField.DURATION)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), LibraryOps.sort(list, SortSpec(SortField.DATE_ADDED, false)).map { it.id })
    }

    @Test fun letterIndexPointsToFirstOccurrence() {
        val sorted = LibraryOps.sort(listOf(t(1, "Apple"), t(2, "Avocado"), t(3, "Banana"), t(4, "7 Rings")), SortSpec())
        val idx = LibraryOps.letterIndex(sorted, SortField.TITLE)
        assertEquals(0, idx['#'])
        assertEquals(1, idx['A'])
        assertEquals(3, idx['B'])
    }

    @Test fun searchMatchesAllTokensAcrossScripts() {
        val lib = listOf(t(1, "Yolgʻiz", "Sevara"), t(2, "Bahor", "Шахзода", genre = "Pop"), t(3, "Tun", "Ozodbek", folder = "Download/Telegram"))
        assertEquals(listOf(1L), LibraryOps.search(lib, "yolgiz").map { it.id })
        assertEquals(listOf(2L), LibraryOps.search(lib, "shaxzoda bahor").map { it.id })
        assertEquals(listOf(2L), LibraryOps.search(lib, "pop").map { it.id })
        assertEquals(listOf(3L), LibraryOps.search(lib, "telegram").map { it.id })
        assertTrue(LibraryOps.search(lib, "yoq narsa").isEmpty())
        assertTrue(LibraryOps.search(lib, "   ").isEmpty())
    }

    @Test fun snapshotGroupsAndHidesCorrectly() {
        val tracks = listOf(
            t(1, "A1", "X", "Alb1", 10), t(2, "A2", "X", "Alb1", 10), t(3, "B1", "Y", "Alb2", 20, folder = "Download", genre = "Rock"),
            t(4, "B1", "Y", "Alb2", 20, folder = "Music", genre = "Rock"),
        )
        val marked = LibraryOps.markDuplicates(tracks)
        val snap = LibrarySnapshot.build(marked, hidden = setOf(2L), showDuplicates = false)
        assertEquals(listOf(1L, 4L), snap.tracks.map { it.id }.sorted())
        assertEquals(2, snap.albums.size)
        assertEquals(2, snap.artists.size)
        assertEquals(1, snap.genres.size)
        assertEquals(1, snap.duplicateCount)
        assertTrue(snap.byId.containsKey(2L)) // yashirilgan ham ID bo'yicha topiladi (pleylistlar uchun)
        val withDup = LibrarySnapshot.build(marked, hidden = emptySet(), showDuplicates = true)
        assertEquals(4, withDup.tracks.size)
    }

    @Test fun scannerHelpers() {
        assertTrue(MediaScanner.safId("content://tree/a") < 0)
        assertEquals(MediaScanner.safId("x"), MediaScanner.safId("x"))
        assertEquals("Music/Rock", MediaScanner.folderOf("Music/Rock/", "external_primary", ""))
        assertEquals("SD/Music", MediaScanner.folderOf("Music/", "1a2b-3c4d", ""))
        assertEquals("Download", MediaScanner.folderOf("", "", "/storage/emulated/0/Download/a.mp3"))
        assertEquals("SD/Music", MediaScanner.folderOf("", "", "/storage/1A2B-3C4D/Music/a.mp3"))
        val opts = MediaScanner.Options(excludedFolders = setOf("Download/Telegram"), includedFolders = emptySet())
        assertFalse(MediaScanner.folderAllowed("Download/Telegram/Voice", opts))
        assertTrue(MediaScanner.folderAllowed("Download", opts))
        val only = MediaScanner.Options(includedFolders = setOf("Music"))
        assertTrue(MediaScanner.folderAllowed("Music/Rock", only))
        assertFalse(MediaScanner.folderAllowed("Musicals", only))
        assertTrue(MediaScanner.isAudio("", "song.FLAC"))
        assertTrue(MediaScanner.isAudio("audio/ogg", "x"))
        assertFalse(MediaScanner.isAudio("image/png", "cover.png"))
        assertEquals("", MediaScanner.cleanUnknown("<unknown>"))
    }
}
