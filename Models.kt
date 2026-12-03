package uz.dinov.auralis.domain

import uz.dinov.auralis.data.Track

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val tracks: List<Track>,
) {
    val durationMs: Long get() = tracks.sumOf { it.durationMs }
    val coverTrack: Track get() = tracks.first()
    val key: String get() = "album:$id"
}

data class Artist(
    val name: String,
    val tracks: List<Track>,
    val albumCount: Int,
) {
    val coverTrack: Track get() = tracks.first()
}

data class FolderInfo(val path: String, val name: String, val tracks: List<Track>)
data class GenreInfo(val name: String, val tracks: List<Track>)

enum class SortField { TITLE, ARTIST, ALBUM, DURATION, DATE_ADDED }

data class SortSpec(val field: SortField = SortField.TITLE, val ascending: Boolean = true)

data class LibrarySnapshot(
    val tracks: List<Track> = emptyList(),
    val byId: Map<Long, Track> = emptyMap(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<FolderInfo> = emptyList(),
    val genres: List<GenreInfo> = emptyList(),
    val duplicateCount: Int = 0,
    val loaded: Boolean = false,
) {
    companion object {
        /** Kutubxona ko'rinishini quradi (sof funksiya, testlanadi). */
        fun build(all: List<Track>, hidden: Set<Long>, showDuplicates: Boolean): LibrarySnapshot {
            val visible = all.asSequence()
                .filter { it.id !in hidden }
                .filter { showDuplicates || !it.isDuplicate }
                .sortedBy { it.titleKey }
                .toList()
            val byId = HashMap<Long, Track>(all.size * 2)
            all.forEach { byId[it.id] = it }
            val albums = visible.groupBy { it.albumId }.map { (id, list) ->
                val sorted = list.sortedWith(compareBy<Track>({ it.discNumber }, { it.trackNumber }, { it.titleKey }))
                val artist = sorted.map { it.albumArtist.ifBlank { it.artist } }.groupingBy { it }.eachCount()
                    .maxByOrNull { it.value }?.key.orEmpty()
                Album(id, sorted.first().album, artist, sorted.maxOf { it.year }, sorted)
            }.sortedBy { TextNorm.sortKey(it.title) }
            val artists = visible.groupBy { it.artist }.map { (name, list) ->
                Artist(name, list.sortedBy { it.titleKey }, list.map { it.albumId }.distinct().size)
            }.sortedBy { TextNorm.sortKey(it.name) }
            val folders = visible.groupBy { it.folder }.map { (path, list) ->
                FolderInfo(path, path.trimEnd('/').substringAfterLast('/').ifBlank { path }, list)
            }.sortedBy { it.path.lowercase() }
            val genres = visible.filter { it.genre.isNotBlank() }.groupBy { it.genre.trim() }
                .map { (g, list) -> GenreInfo(g, list) }.sortedByDescending { it.tracks.size }
            return LibrarySnapshot(
                tracks = visible, byId = byId, albums = albums, artists = artists, folders = folders,
                genres = genres, duplicateCount = all.count { it.isDuplicate }, loaded = true,
            )
        }
    }
}

object LibraryOps {
    fun sort(tracks: List<Track>, spec: SortSpec): List<Track> {
        val cmp: Comparator<Track> = when (spec.field) {
            SortField.TITLE -> compareBy { it.titleKey }
            SortField.ARTIST -> compareBy<Track>({ TextNorm.sortKey(it.artist) }, { it.titleKey })
            SortField.ALBUM -> compareBy<Track>({ TextNorm.sortKey(it.album) }, { it.discNumber }, { it.trackNumber })
            SortField.DURATION -> compareBy { it.durationMs }
            SortField.DATE_ADDED -> compareBy { it.dateAddedSec }
        }
        return tracks.sortedWith(if (spec.ascending) cmp else cmp.reversed())
    }

    /** Alifbo bo'yicha birinchi uchrash indekslari (harf -> ro'yxatdagi indeks). */
    fun letterIndex(tracks: List<Track>, field: SortField): Map<Char, Int> {
        val map = LinkedHashMap<Char, Int>()
        tracks.forEachIndexed { i, t ->
            val src = when (field) {
                SortField.ARTIST -> t.artist
                SortField.ALBUM -> t.album
                else -> t.title
            }
            val c = TextNorm.indexLetter(src)
            if (c !in map) map[c] = i
        }
        return map
    }

    /**
     * Dublikatlarni aniqlash: bir xil sarlavha + ijrochi + davomiylik (±2 s) + fayl hajmi.
     * Har guruhdan bittasi asosiy qoladi (Music papkasidagisi yoki eng avval qo'shilgani).
     */
    fun markDuplicates(tracks: List<Track>): List<Track> {
        val groups = tracks.groupBy { dupKey(it) }
        val dupIds = HashSet<Long>()
        for ((_, g) in groups) {
            if (g.size < 2) continue
            val keep = g.minWith(compareBy<Track>({ if (it.folder.startsWith("Music", ignoreCase = true)) 0 else 1 }, { it.source }, { it.dateAddedSec }, { it.id }))
            g.forEach { if (it.id != keep.id) dupIds += it.id }
        }
        return tracks.map { t -> val d = t.id in dupIds; if (t.isDuplicate == d) t else t.copy(isDuplicate = d) }
    }

    fun dupKey(t: Track): String =
        "${TextNorm.key(t.title)}|${TextNorm.key(t.artist)}|${(t.durationMs + 1000) / 2000}|${t.sizeBytes}"

    /** Mahalliy qidiruv: barcha so'zlar mos kelishi kerak; sarlavhadagi moslik yuqoriroq turadi. */
    fun search(tracks: List<Track>, query: String, limit: Int = 200): List<Track> {
        val tokens = TextNorm.tokens(query)
        if (tokens.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<Int, Track>>()
        for (t in tracks) {
            if (tokens.all { t.searchKey.contains(it) }) {
                val title = t.titleKey
                val q = tokens.joinToString(" ")
                val score = when {
                    title.startsWith(q) -> 0
                    title.contains(q) -> 1
                    TextNorm.key(t.artist).startsWith(q) -> 2
                    else -> 3
                }
                scored += score to t
            }
        }
        return scored.sortedWith(compareBy({ it.first }, { it.second.titleKey })).take(limit).map { it.second }
    }

    fun buildSearchKey(title: String, artist: String, album: String, genre: String, folder: String, fileName: String): String =
        TextNorm.key("$title $artist $album $genre $folder $fileName")
}
