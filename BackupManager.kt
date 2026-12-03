package uz.dinov.auralis.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Foydalanuvchi ma'lumotlarini (pleylistlar, sevimlilar, tinglash tarixi, import qilingan matnlar)
 * JSON faylga zaxiralash va tiklash. Fayl faqat foydalanuvchi tanlagan joyga (SAF) yoziladi — hech qayerga yuborilmaydi.
 * Treklar boshqa qurilmada ham topilishi uchun URI + yo'l + fayl nomi + sarlavha bo'yicha moslanadi.
 */
class BackupManager(private val context: Context, private val db: AuralisDatabase) {

    data class Result(val playlists: Int, val favorites: Int, val events: Int, val unmatched: Int)

    suspend fun export(target: Uri): Boolean = withContext(Dispatchers.IO) {
        val tracks = db.tracks().getAll().associateBy { it.id }
        fun ref(id: Long): JSONObject? = tracks[id]?.let { t ->
            JSONObject().put("uri", t.uri).put("path", t.path).put("file", t.fileName).put("title", t.title)
                .put("artist", t.artist).put("duration", t.durationMs).put("size", t.sizeBytes)
        }
        val root = JSONObject().put("app", "AURALIS").put("format", 1).put("exportedAt", System.currentTimeMillis())
        root.put("favorites", JSONArray().apply { db.favorites().getAll().forEach { f -> ref(f.trackId)?.let { put(it.put("addedAt", f.addedAt)) } } })
        val items = db.playlists().allItems().groupBy { it.playlistId }
        root.put("playlists", JSONArray().apply {
            db.playlists().getAll().forEach { p ->
                val arr = JSONArray()
                items[p.id].orEmpty().sortedBy { it.position }.forEach { i -> ref(i.trackId)?.let { arr.put(it) } }
                put(JSONObject().put("name", p.name).put("createdAt", p.createdAt).put("tracks", arr))
            }
        })
        root.put("events", JSONArray().apply {
            db.stats().getAll().forEach { e ->
                put(JSONObject().put("title", e.title).put("artist", e.artist).put("album", e.album).put("genre", e.genre)
                    .put("startedAt", e.startedAt).put("listenedMs", e.listenedMs).put("completed", e.completed)
                    .put("track", ref(e.trackId) ?: JSONObject()))
            }
        })
        runCatching {
            context.contentResolver.openOutputStream(target, "wt")?.use { it.write(root.toString(1).toByteArray()) } != null
        }.getOrDefault(false)
    }

    suspend fun import(source: Uri): Result? = withContext(Dispatchers.IO) {
        val text = runCatching { context.contentResolver.openInputStream(source)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            ?: return@withContext null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext null
        if (root.optString("app") != "AURALIS") return@withContext null
        val lib = db.tracks().getAll()
        val byUri = lib.associateBy { it.uri }
        val byPath = lib.filter { it.path.isNotBlank() }.associateBy { it.path }
        val byFile = lib.groupBy { "${it.fileName}|${it.sizeBytes}" }
        val byTitle = lib.groupBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
        var unmatched = 0
        fun match(o: JSONObject?): Track? {
            if (o == null || o.length() == 0) return null
            val t = byUri[o.optString("uri")] ?: byPath[o.optString("path")]
                ?: byFile["${o.optString("file")}|${o.optLong("size")}"]?.firstOrNull()
                ?: byTitle["${o.optString("title").lowercase()}|${o.optString("artist").lowercase()}"]?.firstOrNull()
            if (t == null) unmatched++
            return t
        }
        var favCount = 0; var plCount = 0; var evCount = 0
        db.withTransaction {
            val favs = root.optJSONArray("favorites") ?: JSONArray()
            val favList = ArrayList<Favorite>()
            for (i in 0 until favs.length()) { val o = favs.optJSONObject(i); match(o)?.let { favList += Favorite(it.id, o.optLong("addedAt", System.currentTimeMillis())) } }
            db.favorites().addAll(favList); favCount = favList.size
            val pls = root.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until pls.length()) {
                val p = pls.optJSONObject(i) ?: continue
                val now = System.currentTimeMillis()
                val id = db.playlists().insert(Playlist(name = p.optString("name", "Playlist"), createdAt = p.optLong("createdAt", now), updatedAt = now))
                val arr = p.optJSONArray("tracks") ?: JSONArray()
                val ids = (0 until arr.length()).mapNotNull { match(arr.optJSONObject(it))?.id }
                db.playlists().insertItems(ids.mapIndexed { idx, t -> PlaylistItem(playlistId = id, trackId = t, position = idx) })
                plCount++
            }
            val evs = root.optJSONArray("events") ?: JSONArray()
            val list = ArrayList<PlayEvent>()
            for (i in 0 until evs.length()) {
                val e = evs.optJSONObject(i) ?: continue
                val t = match(e.optJSONObject("track"))
                list += PlayEvent(
                    trackId = t?.id ?: 0L, title = e.optString("title"), artist = e.optString("artist"),
                    album = e.optString("album"), genre = e.optString("genre"), startedAt = e.optLong("startedAt"),
                    listenedMs = e.optLong("listenedMs"), completed = e.optBoolean("completed"),
                )
            }
            list.chunked(500).forEach { db.stats().insertAll(it) }
            evCount = list.size
        }
        Result(plCount, favCount, evCount, unmatched)
    }
}
