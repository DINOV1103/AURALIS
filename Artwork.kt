package uz.dinov.auralis.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import java.util.concurrent.ConcurrentHashMap

/** Albom muqovasi so'rovi: trek URI + albom ID. Coil xotira keshi shu kalit bo'yicha ishlaydi. */
data class Artwork(val trackId: Long, val uri: String, val albumId: Long, val fromSaf: Boolean) {
    val key: String get() = if (!fromSaf && albumId > 0) "album:$albumId" else "track:$trackId"

    companion object {
        fun of(t: Track) = Artwork(t.id, t.uri, t.albumId, t.isFromSaf)
    }
}

/**
 * Muqovani yuklash: Android 10+ da ContentResolver.loadThumbnail (tizim keshi), aks holda albumart URI,
 * oxirgi chora — fayl ichidagi rasm (MediaMetadataRetriever). Muqova bo'lmasa — xato (UI brend fonini ko'rsatadi).
 */
object ArtworkLoader {
    private val missing = ConcurrentHashMap.newKeySet<String>()
    private val albumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")

    fun load(context: Context, a: Artwork, sizePx: Int): Bitmap? {
        if (a.key in missing) return null
        val bmp = tryLoad(context, a, sizePx.coerceIn(64, 1024))
        if (bmp == null) missing += a.key
        return bmp
    }

    fun forgetMissing() = missing.clear()

    private fun tryLoad(context: Context, a: Artwork, size: Int): Bitmap? {
        val cr = context.contentResolver
        val uri = Uri.parse(a.uri)
        if (!a.fromSaf && Build.VERSION.SDK_INT >= 29) {
            runCatching { return cr.loadThumbnail(uri, Size(size, size), null) }
        }
        if (!a.fromSaf && a.albumId > 0 && Build.VERSION.SDK_INT < 29) {
            runCatching {
                cr.openInputStream(ContentUris.withAppendedId(albumArtBase, a.albumId))?.use { s ->
                    decodeSampled(s.readBytes(), size)?.let { return it }
                }
            }
        }
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val bytes = r.embeddedPicture ?: return null
            return decodeSampled(bytes, size)
        } catch (_: Exception) {
            return null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun decodeSampled(bytes: ByteArray, size: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= size && bounds.outHeight / (sample * 2) >= size) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

class ArtworkFetcher(private val data: Artwork, private val options: Options, private val context: Context) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val w = options.size.width.pxOrElse { 512 }
        val h = options.size.height.pxOrElse { 512 }
        val bmp = ArtworkLoader.load(context, data, maxOf(w, h)) ?: throw NoArtworkException()
        return DrawableResult(BitmapDrawable(context.resources, bmp), isSampled = true, dataSource = DataSource.DISK)
    }

    class Factory(private val context: Context) : Fetcher.Factory<Artwork> {
        override fun create(data: Artwork, options: Options, imageLoader: ImageLoader): Fetcher = ArtworkFetcher(data, options, context)
    }
}

class ArtworkKeyer : Keyer<Artwork> {
    override fun key(data: Artwork, options: Options): String = data.key
}

class NoArtworkException : Exception("No artwork")
