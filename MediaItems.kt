@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import uz.dinov.auralis.data.Track

/** Track <-> MediaItem moslashtirish. mediaId = trek ID (yoki tashqi fayl uchun "ext:<uri>"). */
object MediaItems {
    private val albumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")
    const val EXTRA_TRACK_ID = "auralis_track_id"

    fun artworkUri(t: Track): Uri? =
        if (t.source == Track.SOURCE_MEDIASTORE && t.albumId > 0) ContentUris.withAppendedId(albumArtBase, t.albumId) else null

    fun from(t: Track, unknownArtist: String = ""): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(t.title)
            .setArtist(t.artist.ifBlank { unknownArtist })
            .setAlbumTitle(t.album)
            .setAlbumArtist(t.albumArtist.ifBlank { null })
            .setGenre(t.genre.ifBlank { null })
            .setTrackNumber(t.trackNumber.takeIf { it > 0 })
            .setReleaseYear(t.year.takeIf { it > 0 })
            .setArtworkUri(artworkUri(t))
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setExtras(Bundle().apply { putLong(EXTRA_TRACK_ID, t.id) })
            .build()
        val uri = Uri.parse(t.uri)
        return MediaItem.Builder()
            .setMediaId(t.id.toString())
            .setUri(uri)
            .setMimeType(t.mimeType.ifBlank { null }?.takeIf { it.contains('/') && !it.endsWith("*") })
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(meta)
            .build()
    }

    fun external(uri: Uri, title: String): MediaItem = MediaItem.Builder()
        .setMediaId("ext:$uri")
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsPlayable(true).setIsBrowsable(false).build())
        .build()

    fun trackId(item: MediaItem?): Long? = item?.mediaId?.toLongOrNull()

    /** Controller'dan kelgan elementda URI bo'lmasa (IPC), RequestMetadata'dan tiklanadi. */
    fun resolve(item: MediaItem, lookup: (Long) -> Track?): MediaItem? {
        if (item.localConfiguration != null) return item
        val uri = item.requestMetadata.mediaUri
        if (uri != null) return item.buildUpon().setUri(uri).build()
        val t = trackId(item)?.let(lookup) ?: return null
        return from(t)
    }
}
