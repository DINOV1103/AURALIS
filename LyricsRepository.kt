package uz.dinov.auralis.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.dinov.auralis.domain.LrcParser
import uz.dinov.auralis.domain.Lyrics
import java.io.File

/**
 * Qo'shiq matni manbalari (ustuvorlik tartibida):
 *  1) foydalanuvchi qo'lda import qilgan matn (Room);
 *  2) yonidagi .lrc fayl (o'qishga ruxsat bo'lsa: Android 8–9 yoki SAF papka);
 *  3) faylga joylangan matn (ID3 USLT / Vorbis LYRICS / MP4 ©lyr) — ijro xizmati Media3 orqali o'qiydi.
 * Internetdan yuklanmaydi va matn to'qib chiqarilmaydi.
 */
class LyricsRepository(private val context: Context, private val db: AuralisDatabase) {
    private val dao = db.lyrics()

    fun observeEntry(trackId: Long) = dao.observe(trackId)

    suspend fun loadLocal(track: Track): Lyrics? = withContext(Dispatchers.IO) {
        val imported = dao.get(track.id)
        if (imported != null && imported.text.isNotBlank()) {
            val l = LrcParser.parse(imported.text, "imported")
            if (!l.isEmpty) return@withContext l
        }
        readSidecar(track)?.let { LrcParser.parse(it, "lrc") }?.takeIf { !it.isEmpty }
    }

    private fun readSidecar(track: Track): String? {
        if (track.path.isNotBlank()) {
            val base = track.path.substringBeforeLast('.')
            for (ext in listOf(".lrc", ".LRC", ".txt")) {
                val f = File(base + ext)
                try {
                    if (f.exists() && f.canRead() && f.length() in 1..1_000_000) return f.readText()
                } catch (_: SecurityException) {
                } catch (_: Exception) {
                }
            }
        }
        if (track.isFromSaf) {
            // ExternalStorageProvider hujjat ID: "primary:Music/Qo'shiq.mp3" -> "primary:Music/Qo'shiq.lrc"
            try {
                val uri = Uri.parse(track.uri)
                val docId = DocumentsContract.getDocumentId(uri)
                val treeId = DocumentsContract.getTreeDocumentId(uri)
                val lrcId = docId.substringBeforeLast('.') + ".lrc"
                val treeUri = DocumentsContract.buildTreeDocumentUri(uri.authority, treeId)
                val lrcUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, lrcId)
                context.contentResolver.openInputStream(lrcUri)?.use { return it.readBytes().take(1_000_000).toByteArray().toString(Charsets.UTF_8) }
            } catch (_: Exception) {
            }
        }
        return null
    }

    /** .lrc yoki .txt faylni qo'lda import qilish. Muvaffaqiyatli bo'lsa true. */
    suspend fun import(trackId: Long, source: Uri): Boolean = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(source)?.use { it.readBytes().take(1_000_000).toByteArray().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return@withContext false
        if (LrcParser.parse(text).isEmpty) return@withContext false
        val old = dao.get(trackId)
        dao.upsert(LyricsEntry(trackId, text, old?.offsetMs ?: 0L, "imported", System.currentTimeMillis()))
        true
    }

    suspend fun setOffset(trackId: Long, offsetMs: Long) {
        val old = dao.get(trackId)
        if (old == null) dao.upsert(LyricsEntry(trackId, "", offsetMs, "offset", System.currentTimeMillis()))
        else dao.setOffset(trackId, offsetMs)
    }

    suspend fun removeImported(trackId: Long) {
        val old = dao.get(trackId) ?: return
        if (old.offsetMs == 0L) dao.delete(trackId) else dao.upsert(old.copy(text = "", source = "offset"))
    }
}
