package uz.dinov.auralis.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import uz.dinov.auralis.domain.LibraryOps
import uz.dinov.auralis.domain.TextNorm
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Qurilmadagi audio fayllarni topadi:
 *  1) MediaStore (ichki xotira, Music, Download, SD karta, boshqa ilovalar yuklagan audio) — scoped storage doirasida;
 *  2) Foydalanuvchi Storage Access Framework orqali tanlagan papkalar.
 * Xavfsizlik cheklovlari aylanib o'tilmaydi; MANAGE_EXTERNAL_STORAGE ishlatilmaydi.
 */
class MediaScanner(private val context: Context) {

    data class Options(
        val minDurationMs: Long = 30_000,
        val skipSystemSounds: Boolean = true,
        val includedFolders: Set<String> = emptySet(),
        val excludedFolders: Set<String> = emptySet(),
        val safTrees: List<String> = emptyList(),
    )

    data class Progress(val processed: Int, val total: Int, val found: Int)

    private val resolver: ContentResolver get() = context.contentResolver

    private val collection: Uri
        get() = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    suspend fun scan(options: Options, previous: Map<String, Track>, onProgress: (Progress) -> Unit): List<Track> =
        withContext(Dispatchers.IO) {
            val fromStore = queryMediaStore(options, onProgress)
            val fromSaf = scanSafTrees(options, previous, fromStore, onProgress)
            LibraryOps.markDuplicates(fromStore + fromSaf)
        }

    @Suppress("DEPRECATION")
    private suspend fun queryMediaStore(options: Options, onProgress: (Progress) -> Unit): List<Track> {
        val genres = if (Build.VERSION.SDK_INT >= 30) emptyMap() else legacyGenres()
        val cols = mutableListOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.YEAR, MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.IS_RINGTONE, MediaStore.Audio.Media.IS_NOTIFICATION, MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_PODCAST,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            cols += MediaStore.Audio.Media.RELATIVE_PATH
            cols += MediaStore.Audio.Media.VOLUME_NAME
        }
        if (Build.VERSION.SDK_INT >= 30) {
            cols += MediaStore.Audio.Media.GENRE
            cols += MediaStore.Audio.Media.BITRATE
            cols += MediaStore.Audio.Media.ALBUM_ARTIST
            cols += MediaStore.Audio.Media.DISC_NUMBER
        }
        if (Build.VERSION.SDK_INT >= 31) cols += MediaStore.Audio.Media.IS_RECORDING

        val out = ArrayList<Track>()
        val cursor: Cursor = (
            try {
                resolver.query(collection, cols.toTypedArray(), null, null, null)
            } catch (e: SecurityException) {
                Log.w(TAG, "MediaStore ruxsati yo'q", e); null
            }
            ) ?: return out

        cursor.use { c ->
            val total = c.count
            fun idx(name: String) = c.getColumnIndex(name)
            val iId = idx(MediaStore.Audio.Media._ID); val iTitle = idx(MediaStore.Audio.Media.TITLE)
            val iArtist = idx(MediaStore.Audio.Media.ARTIST); val iAlbum = idx(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = idx(MediaStore.Audio.Media.ALBUM_ID); val iDur = idx(MediaStore.Audio.Media.DURATION)
            val iTrack = idx(MediaStore.Audio.Media.TRACK); val iYear = idx(MediaStore.Audio.Media.YEAR)
            val iSize = idx(MediaStore.Audio.Media.SIZE); val iMime = idx(MediaStore.Audio.Media.MIME_TYPE)
            val iAdded = idx(MediaStore.Audio.Media.DATE_ADDED); val iMod = idx(MediaStore.Audio.Media.DATE_MODIFIED)
            val iName = idx(MediaStore.Audio.Media.DISPLAY_NAME); val iData = idx(MediaStore.Audio.Media.DATA)
            val iRing = idx(MediaStore.Audio.Media.IS_RINGTONE); val iNotif = idx(MediaStore.Audio.Media.IS_NOTIFICATION)
            val iAlarm = idx(MediaStore.Audio.Media.IS_ALARM)
            val iRel = idx("relative_path"); val iVol = idx("volume_name"); val iGenre = idx("genre")
            val iBitrate = idx("bitrate"); val iAlbumArtist = idx("album_artist"); val iDisc = idx("disc_number")
            val iRec = idx("is_recording")
            var processed = 0
            while (c.moveToNext()) {
                coroutineContext.ensureActive()
                processed++
                if (processed % 50 == 0 || processed == total) onProgress(Progress(processed, total, out.size))

                val duration = c.longOrZero(iDur)
                if (duration < options.minDurationMs) continue
                if (options.skipSystemSounds) {
                    if (c.intOrZero(iRing) != 0 || c.intOrZero(iNotif) != 0 || c.intOrZero(iAlarm) != 0) continue
                    if (iRec >= 0 && c.intOrZero(iRec) != 0) continue
                }
                val id = c.getLong(iId)
                val data = c.stringOrEmpty(iData)
                val name = c.stringOrEmpty(iName).ifBlank { data.substringAfterLast('/') }
                val folder = folderOf(c.stringOrEmpty(iRel), c.stringOrEmpty(iVol), data)
                if (!folderAllowed(folder, options)) continue

                val rawTitle = c.stringOrEmpty(iTitle)
                val title = rawTitle.ifBlank { name.substringBeforeLast('.') }.ifBlank { name }
                val artist = cleanUnknown(c.stringOrEmpty(iArtist))
                val album = cleanUnknown(c.stringOrEmpty(iAlbum))
                val trackRaw = c.intOrZero(iTrack)
                val discFromCol = if (iDisc >= 0) c.stringOrEmpty(iDisc).substringBefore('/').toIntOrNull() ?: 0 else 0
                val genre = if (iGenre >= 0) c.stringOrEmpty(iGenre) else genres[id].orEmpty()
                val uri = ContentUris.withAppendedId(collection, id).toString()
                out += Track(
                    id = id, uri = uri, title = title, artist = artist, album = album,
                    albumArtist = if (iAlbumArtist >= 0) cleanUnknown(c.stringOrEmpty(iAlbumArtist)) else "",
                    albumId = c.longOrZero(iAlbumId),
                    durationMs = duration,
                    trackNumber = trackRaw % 1000,
                    discNumber = if (discFromCol > 0) discFromCol else trackRaw / 1000,
                    year = c.intOrZero(iYear),
                    genre = genre.trim(),
                    sizeBytes = c.longOrZero(iSize),
                    mimeType = c.stringOrEmpty(iMime),
                    dateAddedSec = c.longOrZero(iAdded),
                    dateModifiedSec = c.longOrZero(iMod),
                    path = data,
                    folder = folder,
                    fileName = name,
                    bitrate = if (iBitrate >= 0) c.intOrZero(iBitrate) else 0,
                    source = Track.SOURCE_MEDIASTORE,
                    isDuplicate = false,
                    titleKey = TextNorm.sortKey(title),
                    searchKey = LibraryOps.buildSearchKey(title, artist, album, genre, folder, name),
                )
            }
            onProgress(Progress(total, total, out.size))
        }
        return out
    }

    /** Android 8–10: janr ustuni yo'q, Genres jadvali orqali bog'lanadi. */
    @Suppress("DEPRECATION")
    private fun legacyGenres(): Map<Long, String> {
        val map = HashMap<Long, String>()
        try {
            resolver.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME), null, null, null)?.use { g ->
                while (g.moveToNext()) {
                    val gid = g.getLong(0); val gname = g.getString(1) ?: continue
                    resolver.query(MediaStore.Audio.Genres.Members.getContentUri("external", gid), arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID), null, null, null)?.use { m ->
                        while (m.moveToNext()) map[m.getLong(0)] = gname
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Janrlarni o'qib bo'lmadi", e)
        }
        return map
    }

    private suspend fun scanSafTrees(options: Options, previous: Map<String, Track>, fromStore: List<Track>, onProgress: (Progress) -> Unit): List<Track> {
        if (options.safTrees.isEmpty()) return emptyList()
        val storeKeys = fromStore.mapTo(HashSet()) { "${it.fileName}|${it.sizeBytes}" }
        val out = ArrayList<Track>()
        for (tree in options.safTrees) {
            val treeUri = Uri.parse(tree)
            val hasPermission = context.contentResolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }
            if (!hasPermission) continue
            val docs = ArrayList<SafDoc>()
            try {
                walk(treeUri, DocumentsContract.getTreeDocumentId(treeUri), "", 0, docs)
            } catch (e: Exception) {
                Log.w(TAG, "SAF papkani o'qib bo'lmadi: $tree", e); continue
            }
            val treeName = treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: "SAF"
            docs.forEachIndexed { i, d ->
                coroutineContext.ensureActive()
                if (i % 10 == 0) onProgress(Progress(i, docs.size, out.size))
                if ("${d.name}|${d.size}" in storeKeys) return@forEachIndexed // MediaStore'da bor — dublikat yaratmaymiz
                val prev = previous[d.uri.toString()]
                val track = if (prev != null && prev.dateModifiedSec == d.modified / 1000 && prev.sizeBytes == d.size) prev
                else readSafTrack(d, "$treeName/${d.relDir}".trimEnd('/'))
                if (track != null && track.durationMs >= options.minDurationMs) out += track
            }
        }
        return out
    }

    private data class SafDoc(val uri: Uri, val name: String, val mime: String, val size: Long, val modified: Long, val relDir: String)

    private fun walk(tree: Uri, docId: String, rel: String, depth: Int, out: MutableList<SafDoc>) {
        if (depth > 8 || out.size > 20_000) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        resolver.query(children, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2) ?: ""
                if (name.startsWith(".")) continue
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    walk(tree, id, if (rel.isEmpty()) name else "$rel/$name", depth + 1, out)
                } else if (isAudio(mime, name)) {
                    out += SafDoc(DocumentsContract.buildDocumentUriUsingTree(tree, id), name, mime, c.getLong(3), c.getLong(4), rel)
                }
            }
        }
    }

    private fun readSafTrack(d: SafDoc, folder: String): Track? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, d.uri)
            val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().ifBlank { d.name.substringBeforeLast('.') }
            val artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
            val album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
            val albumArtist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty()
            val genre = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).orEmpty()
            val trackNo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            val disc = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            val year = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0
            val bitrate = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            val uriStr = d.uri.toString()
            Track(
                id = safId(uriStr), uri = uriStr, title = title, artist = artist, album = album, albumArtist = albumArtist,
                albumId = safId("album:$album|${albumArtist.ifBlank { artist }}"),
                durationMs = duration, trackNumber = trackNo, discNumber = disc, year = year, genre = genre,
                sizeBytes = d.size, mimeType = d.mime.ifBlank { mimeFromName(d.name) },
                dateAddedSec = d.modified / 1000, dateModifiedSec = d.modified / 1000,
                path = "", folder = folder, fileName = d.name, bitrate = bitrate, source = Track.SOURCE_SAF,
                isDuplicate = false, titleKey = TextNorm.sortKey(title),
                searchKey = LibraryOps.buildSearchKey(title, artist, album, genre, folder, d.name),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Metama'lumotni o'qib bo'lmadi: ${d.name}", e); null
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    companion object {
        private const val TAG = "AuralisScanner"
        private val audioExt = setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "oga", "opus", "wma", "mka", "3gp", "amr", "mp4", "webm", "aiff", "aif")

        fun isAudio(mime: String, name: String): Boolean =
            mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in audioExt

        fun mimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "mp3" -> "audio/mpeg"; "flac" -> "audio/flac"; "wav" -> "audio/x-wav"; "aac" -> "audio/aac"
            "m4a", "mp4" -> "audio/mp4"; "ogg", "oga" -> "audio/ogg"; "opus" -> "audio/opus"; else -> "audio/*"
        }

        /** SAF hujjati uchun barqaror manfiy ID (MediaStore ID'lari bilan to'qnashmaydi). */
        fun safId(key: String): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a 64
            for (b in key.toByteArray()) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }
            val v = h and Long.MAX_VALUE
            return -(if (v == 0L) 1L else v)
        }

        fun cleanUnknown(s: String): String = if (s.equals("<unknown>", ignoreCase = true)) "" else s.trim()

        fun folderOf(relativePath: String, volume: String, data: String): String {
            val rel = relativePath.trim().trimEnd('/')
            val base = when {
                rel.isNotEmpty() -> rel
                data.isNotEmpty() -> {
                    val parent = File(data).parent.orEmpty()
                    val m = Regex("^/storage/(emulated/\\d+|[^/]+)/?(.*)$").find(parent)
                    if (m != null) m.groupValues[2] else parent.trimStart('/')
                }
                else -> ""
            }
            val onSd = volume.isNotEmpty() && volume != "external_primary" && volume != "external"
            val legacySd = volume.isEmpty() && data.startsWith("/storage/") && !data.startsWith("/storage/emulated/")
            return when {
                onSd -> "SD/$base".trimEnd('/')
                legacySd -> "SD/$base".trimEnd('/')
                else -> base.ifEmpty { "/" }
            }
        }

        fun folderAllowed(folder: String, o: Options): Boolean {
            if (o.excludedFolders.any { folder == it || folder.startsWith("$it/") }) return false
            if (o.includedFolders.isEmpty()) return true
            return o.includedFolders.any { folder == it || folder.startsWith("$it/") }
        }
    }
}

private fun Cursor.stringOrEmpty(i: Int): String = if (i < 0 || isNull(i)) "" else getString(i) ?: ""
private fun Cursor.longOrZero(i: Int): Long = if (i < 0 || isNull(i)) 0L else getLong(i)
private fun Cursor.intOrZero(i: Int): Int = if (i < 0 || isNull(i)) 0 else getInt(i)
