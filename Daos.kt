package uz.dinov.auralis.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks")
    fun observeAll(): Flow<List<Track>>

    @Query("SELECT * FROM tracks")
    suspend fun getAll(): List<Track>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun get(id: Long): Track?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<Track>

    @Query("SELECT * FROM tracks WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): Track?

    @Upsert
    suspend fun upsertAll(tracks: List<Track>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int
}

@Dao
abstract class PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updated_at DESC")
    abstract fun observePlaylists(): Flow<List<Playlist>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    abstract suspend fun get(id: Long): Playlist?

    @Query("SELECT * FROM playlists")
    abstract suspend fun getAll(): List<Playlist>

    @Insert
    abstract suspend fun insert(p: Playlist): Long

    @Query("UPDATE playlists SET name = :name, updated_at = :now WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE playlists SET updated_at = :now WHERE id = :id")
    abstract suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun deletePlaylist(id: Long)

    @Query("SELECT * FROM playlist_items ORDER BY playlist_id, position")
    abstract fun observeAllItems(): Flow<List<PlaylistItem>>

    @Query("SELECT * FROM playlist_items WHERE playlist_id = :id ORDER BY position")
    abstract suspend fun items(id: Long): List<PlaylistItem>

    @Query("SELECT * FROM playlist_items")
    abstract suspend fun allItems(): List<PlaylistItem>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlist_id = :id")
    abstract suspend fun maxPosition(id: Long): Int

    @Insert
    abstract suspend fun insertItems(items: List<PlaylistItem>)

    @Query("DELETE FROM playlist_items WHERE playlist_id = :id")
    abstract suspend fun clearItems(id: Long)

    @Transaction
    open suspend fun replaceItems(id: Long, trackIds: List<Long>) {
        clearItems(id)
        insertItems(trackIds.mapIndexed { i, t -> PlaylistItem(playlistId = id, trackId = t, position = i) })
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY added_at DESC")
    fun observe(): Flow<List<Favorite>>

    @Query("SELECT * FROM favorites")
    suspend fun getAll(): List<Favorite>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(f: Favorite)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAll(f: List<Favorite>)

    @Query("DELETE FROM favorites WHERE track_id = :trackId")
    suspend fun remove(trackId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE track_id = :trackId)")
    suspend fun isFavorite(trackId: Long): Boolean
}

data class TrackPlayCount(
    @ColumnInfo(name = "track_id") val trackId: Long,
    val plays: Int,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
    @ColumnInfo(name = "last_played") val lastPlayed: Long,
)

data class NamePlayCount(
    val name: String,
    val plays: Int,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
)

data class DayTotal(
    val day: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
)

@Dao
interface StatsDao {
    @Insert
    suspend fun insert(e: PlayEvent)

    @Insert
    suspend fun insertAll(e: List<PlayEvent>)

    @Query("SELECT * FROM play_events")
    suspend fun getAll(): List<PlayEvent>

    @Query("SELECT COUNT(*) FROM play_events")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM play_events WHERE started_at >= :since")
    fun observeListenedSince(since: Long): Flow<Long>

    @Query("SELECT COUNT(DISTINCT track_id) FROM play_events")
    fun observeDistinctTracks(): Flow<Int>

    @Query(
        "SELECT track_id, COUNT(*) AS plays, SUM(listened_ms) AS listened_ms, MAX(started_at) AS last_played " +
            "FROM play_events GROUP BY track_id ORDER BY plays DESC, listened_ms DESC LIMIT :limit"
    )
    fun observeTopTracks(limit: Int): Flow<List<TrackPlayCount>>

    @Query(
        "SELECT track_id, COUNT(*) AS plays, SUM(listened_ms) AS listened_ms, MAX(started_at) AS last_played " +
            "FROM play_events GROUP BY track_id ORDER BY last_played DESC LIMIT :limit"
    )
    fun observeRecent(limit: Int): Flow<List<TrackPlayCount>>

    @Query(
        "SELECT track_id, COUNT(*) AS plays, SUM(listened_ms) AS listened_ms, MAX(started_at) AS last_played " +
            "FROM play_events GROUP BY track_id"
    )
    fun observeAllTrackCounts(): Flow<List<TrackPlayCount>>

    @Query(
        "SELECT artist AS name, COUNT(*) AS plays, SUM(listened_ms) AS listened_ms FROM play_events " +
            "WHERE artist != '' GROUP BY artist ORDER BY plays DESC LIMIT :limit"
    )
    fun observeTopArtists(limit: Int): Flow<List<NamePlayCount>>

    @Query(
        "SELECT genre AS name, COUNT(*) AS plays, SUM(listened_ms) AS listened_ms FROM play_events " +
            "WHERE genre != '' GROUP BY genre ORDER BY plays DESC LIMIT :limit"
    )
    fun observeTopGenres(limit: Int): Flow<List<NamePlayCount>>

    @Query(
        "SELECT ((started_at + :tzOffset) / 86400000) AS day, SUM(listened_ms) AS listened_ms FROM play_events " +
            "WHERE started_at >= :since GROUP BY day ORDER BY day"
    )
    fun observeDailyTotals(since: Long, tzOffset: Long): Flow<List<DayTotal>>

    @Query("SELECT * FROM play_events ORDER BY started_at DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<PlayEvent>>

    @Query("DELETE FROM play_events")
    suspend fun clear()
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics WHERE track_id = :trackId")
    fun observe(trackId: Long): Flow<LyricsEntry?>

    @Query("SELECT * FROM lyrics WHERE track_id = :trackId")
    suspend fun get(trackId: Long): LyricsEntry?

    @Upsert
    suspend fun upsert(e: LyricsEntry)

    @Query("UPDATE lyrics SET offset_ms = :offset WHERE track_id = :trackId")
    suspend fun setOffset(trackId: Long, offset: Long)

    @Query("DELETE FROM lyrics WHERE track_id = :trackId")
    suspend fun delete(trackId: Long)
}

@Dao
abstract class QueueDao {
    @Query("SELECT * FROM queue_items ORDER BY position")
    abstract suspend fun getAll(): List<QueueItem>

    @Query("DELETE FROM queue_items")
    abstract suspend fun clear()

    @Insert
    abstract suspend fun insertAll(items: List<QueueItem>)

    @Transaction
    open suspend fun replace(trackIds: List<Long>) {
        clear()
        insertAll(trackIds.mapIndexed { i, id -> QueueItem(i, id) })
    }
}

@Dao
interface HiddenDao {
    @Query("SELECT * FROM hidden_tracks")
    fun observe(): Flow<List<HiddenTrack>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hide(h: HiddenTrack)

    @Query("DELETE FROM hidden_tracks WHERE track_id = :trackId")
    suspend fun unhide(trackId: Long)

    @Query("DELETE FROM hidden_tracks")
    suspend fun clear()
}
