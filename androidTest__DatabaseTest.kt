package uz.dinov.auralis

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uz.dinov.auralis.data.AuralisDatabase
import uz.dinov.auralis.data.Favorite
import uz.dinov.auralis.data.LyricsEntry
import uz.dinov.auralis.data.PlayEvent
import uz.dinov.auralis.data.Playlist
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.LibraryOps
import uz.dinov.auralis.domain.TextNorm

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: AuralisDatabase

    private fun t(id: Long, title: String, artist: String = "A") = Track(
        id = id, uri = "content://media/external/audio/media/$id", title = title, artist = artist, album = "Alb", albumArtist = "",
        albumId = 1, durationMs = 180_000, trackNumber = 1, discNumber = 1, year = 2024, genre = "Pop", sizeBytes = 1000 + id,
        mimeType = "audio/mpeg", dateAddedSec = id, dateModifiedSec = id, path = "/sdcard/Music/$title.mp3", folder = "Music",
        fileName = "$title.mp3", bitrate = 320000, source = Track.SOURCE_MEDIASTORE, isDuplicate = false,
        titleKey = TextNorm.sortKey(title), searchKey = LibraryOps.buildSearchKey(title, artist, "Alb", "Pop", "Music", "$title.mp3"),
    )

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AuralisDatabase::class.java).build()
    }

    @After fun close() = db.close()

    @Test fun tracksUpsertUpdateDelete() = runBlocking {
        db.tracks().upsertAll(listOf(t(1, "One"), t(2, "Two"), t(3, "Three")))
        assertEquals(3, db.tracks().count())
        db.tracks().upsertAll(listOf(t(2, "Two (edit)")))
        assertEquals("Two (edit)", db.tracks().get(2)!!.title)
        db.tracks().deleteIds(listOf(1, 3))
        assertEquals(listOf(2L), db.tracks().getAll().map { it.id })
    }

    @Test fun playlistCrudReorderAndFilesUntouched() = runBlocking {
        db.tracks().upsertAll(listOf(t(1, "One"), t(2, "Two"), t(3, "Three")))
        val id = db.playlists().insert(Playlist(name = "Yo'l", createdAt = 1, updatedAt = 1))
        db.playlists().replaceItems(id, listOf(1, 2, 3))
        assertEquals(listOf(1L, 2L, 3L), db.playlists().items(id).map { it.trackId })
        db.playlists().replaceItems(id, listOf(3, 1, 2))
        assertEquals(listOf(3L, 1L, 2L), db.playlists().items(id).map { it.trackId })
        db.playlists().rename(id, "Yangi nom", 2)
        assertEquals("Yangi nom", db.playlists().get(id)!!.name)
        db.playlists().clearItems(id); db.playlists().deletePlaylist(id)
        assertEquals(0, db.playlists().getAll().size)
        assertEquals(3, db.tracks().count()) // pleylist o'chirilganda treklar qoladi
    }

    @Test fun favoritesToggle() = runBlocking {
        db.favorites().add(Favorite(5, 1))
        db.favorites().add(Favorite(5, 2)) // IGNORE
        assertTrue(db.favorites().isFavorite(5))
        assertEquals(1, db.favorites().observe().first().size)
        db.favorites().remove(5)
        assertFalse(db.favorites().isFavorite(5))
    }

    @Test fun statsAggregatesRealEvents() = runBlocking {
        val now = System.currentTimeMillis()
        db.stats().insertAll(listOf(
            PlayEvent(trackId = 1, title = "One", artist = "Sevara", album = "", genre = "Pop", startedAt = now - 1000, listenedMs = 60_000, completed = true),
            PlayEvent(trackId = 1, title = "One", artist = "Sevara", album = "", genre = "Pop", startedAt = now - 500, listenedMs = 40_000, completed = false),
            PlayEvent(trackId = 2, title = "Two", artist = "Boshqa", album = "", genre = "", startedAt = now - 10L * 86_400_000L, listenedMs = 30_000, completed = true),
        ))
        assertEquals(130_000L, db.stats().observeListenedSince(0).first())
        assertEquals(100_000L, db.stats().observeListenedSince(now - 86_400_000L).first())
        assertEquals(2, db.stats().observeDistinctTracks().first())
        val top = db.stats().observeTopTracks(10).first()
        assertEquals(1L, top.first().trackId); assertEquals(2, top.first().plays)
        assertEquals("Sevara", db.stats().observeTopArtists(5).first().first().name)
        assertEquals(listOf("Pop"), db.stats().observeTopGenres(5).first().map { it.name })
        assertEquals(1L, db.stats().observeRecent(5).first().first().trackId)
        db.stats().clear()
        assertEquals(0, db.stats().observeCount().first())
    }

    @Test fun queuePersistsOrder() = runBlocking {
        db.queue().replace(listOf(9, 7, 8))
        assertEquals(listOf(9L, 7L, 8L), db.queue().getAll().map { it.trackId })
        db.queue().replace(listOf(1))
        assertEquals(listOf(1L), db.queue().getAll().map { it.trackId })
    }

    @Test fun lyricsOffsetStored() = runBlocking {
        db.lyrics().upsert(LyricsEntry(3, "[00:01.00]Salom", 0, "imported", 1))
        db.lyrics().setOffset(3, 750)
        assertEquals(750L, db.lyrics().get(3)!!.offsetMs)
    }
}
