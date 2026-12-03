package uz.dinov.auralis.domain

import java.text.Normalizer
import java.util.Locale

/** Matn bilan ishlash uchun sof (Android'ga bog'liq bo'lmagan) yordamchilar — unit testlar bilan qoplangan. */
object TextNorm {
    private val cyrToLat: Map<Char, String> = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo", 'ж' to "j",
        'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o",
        'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "x", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ъ' to "", 'ы' to "i", 'ь' to "", 'э' to "e", 'ю' to "yu",
        'я' to "ya", 'ў' to "o", 'қ' to "q", 'ғ' to "g", 'ҳ' to "h", 'і' to "i", 'ї' to "yi", 'є' to "ye",
    )
    private val combining = Regex("\\p{Mn}+")
    private val apostrophes = Regex("[ʻʼ’‘`´'ʹ]")
    private val spaces = Regex("\\s+")

    /** Qidiruv kaliti: kichik harf, kirill→lotin, diakritikasiz, apostrofsiz. "Ўзбекча" == "o'zbekcha" == "ozbekcha". */
    fun key(input: String): String {
        if (input.isEmpty()) return ""
        val lower = input.lowercase(Locale.ROOT)
        val sb = StringBuilder(lower.length + 8)
        for (ch in lower) {
            val t = cyrToLat[ch]
            if (t != null) sb.append(t) else sb.append(ch)
        }
        val decomposed = Normalizer.normalize(sb, Normalizer.Form.NFD)
        return combining.replace(decomposed, "")
            .replace(apostrophes, "")
            .replace(spaces, " ")
            .trim()
    }

    /** Saralash kaliti: "The "/"A " artikllari va boshidagi belgilar inobatga olinmaydi. */
    fun sortKey(input: String): String {
        var k = key(input)
        for (prefix in listOf("the ", "a ", "an ")) if (k.startsWith(prefix) && k.length > prefix.length) { k = k.removePrefix(prefix); break }
        return k.trimStart { !it.isLetterOrDigit() }
    }

    /** Alifbo navigatsiyasi uchun bosh harf: A–Z, raqamlar uchun "#". */
    fun indexLetter(input: String): Char {
        val k = sortKey(input)
        val c = k.firstOrNull() ?: return '#'
        return if (c in 'a'..'z') c.uppercaseChar() else '#'
    }

    fun tokens(query: String): List<String> = key(query).split(' ').filter { it.isNotBlank() }
}

object TimeFmt {
    /** 3:07, 1:02:45 */
    fun duration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
    }

    /** "2 soat 15 daqiqa" kabi umumiy vaqt (soat, daqiqa) — matn tilga qarab UI'da yig'iladi. */
    fun hoursMinutes(ms: Long): Pair<Long, Long> {
        val totalMin = ms / 60000
        return totalMin / 60 to totalMin % 60
    }

    fun fileSize(bytes: Long): String {
        if (bytes <= 0) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1) String.format(Locale.ROOT, "%.1f MB", mb) else String.format(Locale.ROOT, "%.0f KB", kb)
    }

    /** Kun vaqtiga qarab salomlashuv: 0 tong, 1 kun, 2 kech, 3 tun. */
    fun greetingSlot(hour: Int): Int = when (hour) {
        in 5..11 -> 0
        in 12..17 -> 1
        in 18..22 -> 2
        else -> 3
    }
}
