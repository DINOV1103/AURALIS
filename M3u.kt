package uz.dinov.auralis.domain

import uz.dinov.auralis.data.Track

/** M3U / M3U8 pleylist import va eksporti (SAF orqali). */
object M3u {
    data class Entry(val location: String, val title: String?, val durationSec: Int?)

    fun parse(text: String): List<Entry> {
        val out = ArrayList<Entry>()
        var pendingTitle: String? = null
        var pendingDur: Int? = null
        for (raw in text.dropWhile { it.code == 0xFEFF }.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val body = line.substringAfter(':')
                pendingDur = body.substringBefore(',').trim().toIntOrNull()
                pendingTitle = body.substringAfter(',', "").trim().ifBlank { null }
                continue
            }
            if (line.startsWith("#")) continue
            out += Entry(line, pendingTitle, pendingDur)
            pendingTitle = null; pendingDur = null
        }
        return out
    }

    fun write(name: String, tracks: List<Track>): String = buildString {
        append("#EXTM3U\n")
        append("#PLAYLIST:").append(name).append('\n')
        for (t in tracks) {
            val dur = (t.durationMs / 1000).toInt()
            val label = if (t.artist.isNotBlank()) "${t.artist} - ${t.title}" else t.title
            append("#EXTINF:").append(dur).append(',').append(label).append('\n')
            append(t.path.ifBlank { t.fileName }).append('\n')
        }
    }

    /**
     * Yozuvni kutubxonadagi haqiqiy faylga moslash: to'liq yo'l → fayl nomi → "Ijrochi - Sarlavha".
     * Mos kelmagan yozuvlar tashlab ketiladi (soxta trek yaratilmaydi).
     */
    fun match(entries: List<Entry>, library: List<Track>): List<Track> {
        val byPath = library.filter { it.path.isNotBlank() }.associateBy { it.path.lowercase() }
        val byName = library.groupBy { it.fileName.lowercase() }
        val byLabel = library.groupBy { TextNorm.key("${it.artist} - ${it.title}") }
        val byTitle = library.groupBy { TextNorm.key(it.title) }
        val out = ArrayList<Track>()
        for (e in entries) {
            val loc = e.location.replace('\\', '/')
            val name = loc.substringAfterLast('/').lowercase()
            val hit = byPath[loc.lowercase()]
                ?: library.firstOrNull { it.path.isNotBlank() && loc.lowercase().endsWith(it.path.lowercase().substringAfter("/storage/emulated/0/")) && it.path.contains('/') && loc.contains('/') }
                ?: byName[name]?.firstOrNull()
                ?: e.title?.let { byLabel[TextNorm.key(it)]?.firstOrNull() ?: byTitle[TextNorm.key(it)]?.firstOrNull() }
            if (hit != null) out += hit
        }
        return out
    }
}
