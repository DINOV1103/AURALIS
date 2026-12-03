package uz.dinov.auralis.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import uz.dinov.auralis.domain.LibrarySnapshot
import uz.dinov.auralis.domain.M3u

data class PlaylistWithTracks(val playlist: Playlist, val tracks: List<Track>, val missing: Int)

class PlaylistRepository(
    private val context: Context,
    private val db: AuralisDatabase,
    library: StateFlow<LibrarySnapshot>,
    scope: CoroutineScope,
) {
    private val dao = db.playlists()

    val playlists: StateFlow<List<PlaylistWithTracks>> = combine(dao.observePlaylists(), dao.observeAllItems(), library) { lists, items, lib ->
        val grouped = items.groupBy { it.playlistId }
        lists.map { p ->
            val ids = grouped[p.id].orEmpty().sortedBy { it.position }.map { it.trackId }
            val tracks = ids.mapNotNull { lib.byId[it] }
            PlaylistWithTracks(p, tracks, ids.size - tracks.size)
        }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())

    suspend fun create(name: String, trackIds: List<Long> = emptyList()): Long {
        val now = System.currentTimeMillis()
        val id = dao.insert(Playlist(name = name.trim().ifBlank { "Playlist" }, createdAt = now, updatedAt = now))
        if (trackIds.isNotEmpty()) addTracks(id, trackIds)
        return id
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim(), System.currentTimeMillis())

    /** Faqat pleylist o'chiriladi — audio fayllarga tegilmaydi. */
    suspend fun delete(id: Long) {
        dao.clearItems(id)
        dao.deletePlaylist(id)
    }

    suspend fun addTracks(id: Long, trackIds: List<Long>) {
        val start = dao.maxPosition(id) + 1
        dao.insertItems(trackIds.mapIndexed { i, t -> PlaylistItem(playlistId = id, trackId = t, position = start + i) })
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun setOrder(id: Long, trackIds: List<Long>) {
        dao.replaceItems(id, trackIds)
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun removeAt(id: Long, index: Int) {
        val ids = dao.items(id).map { it.trackId }.toMutableList()
        if (index in ids.indices) { ids.removeAt(index); setOrder(id, ids) }
    }

    suspend fun exportM3u(p: PlaylistWithTracks, target: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(target, "wt")?.use { it.write(M3u.write(p.playlist.name, p.tracks).toByteArray()) } != null
        }.getOrDefault(false)
    }

    /** M3U import: faqat kutubxonada mavjud fayllar qo'shiladi. Natija: (pleylist id, topilgan, jami). */
    suspend fun importM3u(source: Uri, name: String, library: List<Track>): Triple<Long, Int, Int>? = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(source)?.use { s -> s.readBytes().take(2_000_000).toByteArray().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return@withContext null
        val entries = M3u.parse(text)
        val matched = M3u.match(entries, library)
        val id = create(name, matched.map { it.id })
        Triple(id, matched.size, entries.size)
    }
}
