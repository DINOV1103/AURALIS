package uz.dinov.auralis.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Qurilmadagi haqiqiy audio fayl. Faqat MediaStore yoki foydalanuvchi tanlagan (SAF) papkadan olinadi —
 * soxta/demo qo'shiqlar hech qachon yozilmaydi.
 *
 * id: MediaStore _ID (musbat) yoki SAF hujjati uchun barqaror manfiy xesh.
 */
@Entity(
    tableName = "tracks",
    indices = [
        Index("title_key"), Index("artist"), Index("album_id"), Index("date_added"),
        Index("folder"), Index("uri", unique = true)
    ]
)
data class Track(
    @PrimaryKey val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    @ColumnInfo(name = "album_artist") val albumArtist: String,
    @ColumnInfo(name = "album_id") val albumId: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "track_number") val trackNumber: Int,
    @ColumnInfo(name = "disc_number") val discNumber: Int,
    val year: Int,
    val genre: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "date_added") val dateAddedSec: Long,
    @ColumnInfo(name = "date_modified") val dateModifiedSec: Long,
    val path: String,
    val folder: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    val bitrate: Int,
    val source: Int,
    @ColumnInfo(name = "is_duplicate") val isDuplicate: Boolean,
    @ColumnInfo(name = "title_key") val titleKey: String,
    @ColumnInfo(name = "search_key") val searchKey: String,
) {
    val isFromSaf: Boolean get() = source == SOURCE_SAF
    val displayArtist: String get() = artist
    val extension: String get() = fileName.substringAfterLast('.', "").uppercase()

    companion object {
        const val SOURCE_MEDIASTORE = 0
        const val SOURCE_SAF = 1
    }
}

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "playlist_items",
    indices = [Index(value = ["playlist_id", "position"])]
)
data class PlaylistItem(
    @PrimaryKey(autoGenerate = true) val itemId: Long = 0,
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    @ColumnInfo(name = "track_id") val trackId: Long,
    val position: Int,
)

@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey @ColumnInfo(name = "track_id") val trackId: Long,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/** Haqiqiy tinglash hodisasi. Statistikalar faqat shu yozuvlardan hisoblanadi. */
@Entity(
    tableName = "play_events",
    indices = [Index("track_id"), Index("started_at")]
)
data class PlayEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "track_id") val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
    val completed: Boolean,
)

/** Foydalanuvchi qo'lda import qilgan qo'shiq matni (LRC yoki oddiy matn) va vaqt tuzatmasi. */
@Entity(tableName = "lyrics")
data class LyricsEntry(
    @PrimaryKey @ColumnInfo(name = "track_id") val trackId: Long,
    val text: String,
    @ColumnInfo(name = "offset_ms") val offsetMs: Long,
    val source: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Saqlangan navbat (ilova qayta ochilganda tiklanadi). */
@Entity(tableName = "queue_items")
data class QueueItem(
    @PrimaryKey val position: Int,
    @ColumnInfo(name = "track_id") val trackId: Long,
)

/** "Kutubxonadan olib tashlash" — fayl o'chirilmaydi, faqat ko'rinishdan yashiriladi. */
@Entity(tableName = "hidden_tracks")
data class HiddenTrack(
    @PrimaryKey @ColumnInfo(name = "track_id") val trackId: Long,
    @ColumnInfo(name = "hidden_at") val hiddenAt: Long,
)
