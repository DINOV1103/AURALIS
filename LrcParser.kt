package uz.dinov.auralis.domain

/** Qo'shiq matni: vaqt belgili (LRC) yoki oddiy matn. Hech qachon to'qib chiqarilmaydi. */
data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val fileOffsetMs: Long = 0,
    val source: String = "",
) {
    val isEmpty: Boolean get() = lines.isEmpty() || lines.all { it.text.isBlank() }

    /** Ijro pozitsiyasiga mos faol qator indeksi (-1 = hali boshlanmagan). offsetMs musbat bo'lsa matn ertaroq ko'rinadi. */
    fun activeIndex(positionMs: Long, userOffsetMs: Long): Int {
        if (!synced || lines.isEmpty()) return -1
        val t = positionMs + userOffsetMs + fileOffsetMs
        var lo = 0; var hi = lines.size - 1; var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= t) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }
}

object LrcParser {
    private const val BOM = 0xFEFF
    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
    private val metaTag = Regex("^\\[([a-zA-Z]+):(.*)]\\s*$")
    private val enhancedWord = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")

    fun parse(raw: String, source: String = ""): Lyrics {
        val text = raw.dropWhile { it.code == BOM }.replace("\r\n", "\n").replace('\r', '\n')
        val synced = ArrayList<LyricLine>()
        var offset = 0L
        val plain = ArrayList<String>()
        for (line in text.split('\n')) {
            val trimmed = line.trim()
            val times = timeTag.findAll(trimmed).toList()
            if (times.isNotEmpty() && times.first().range.first == 0) {
                // Bir qatorda bir nechta vaqt belgisi bo'lishi mumkin: [00:12.00][01:30.50]Matn
                var lastEnd = 0
                for (m in times) { if (m.range.first == lastEnd) lastEnd = m.range.last + 1 else break }
                val content = enhancedWord.replace(trimmed.substring(lastEnd), "").trim()
                for (m in times) {
                    if (m.range.last >= lastEnd) break
                    synced += LyricLine(toMs(m), content)
                }
                continue
            }
            val meta = metaTag.find(trimmed)
            if (meta != null) {
                if (meta.groupValues[1].equals("offset", true)) offset = meta.groupValues[2].trim().toLongOrNull() ?: 0L
                continue
            }
            plain += line.trimEnd()
        }
        return if (synced.isNotEmpty()) {
            Lyrics(synced.sortedBy { it.timeMs }, synced = true, fileOffsetMs = offset, source = source)
        } else {
            val lines = plain.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
            Lyrics(lines.map { LyricLine(0, it) }, synced = false, source = source)
        }
    }

    private fun toMs(m: MatchResult): Long {
        val min = m.groupValues[1].toLong()
        val sec = m.groupValues[2].toLong()
        val fracRaw = m.groupValues[3]
        val frac = when (fracRaw.length) {
            0 -> 0L
            1 -> fracRaw.toLong() * 100
            2 -> fracRaw.toLong() * 10
            else -> fracRaw.take(3).toLong()
        }
        return min * 60_000 + sec * 1000 + frac
    }
}
