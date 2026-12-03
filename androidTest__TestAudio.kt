package uz.dinov.auralis

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * Test uchun audio: kod ichida generatsiya qilinadigan sinus to'lqinli WAV (litsenziya muammosi yo'q).
 * MediaStore'ga Music/AuralisTest papkasiga yoziladi — haqiqiy kashfiyot yo'li sinovdan o'tadi.
 */
object TestAudio {
    const val FOLDER = "Music/AuralisTest"

    fun wav(seconds: Double, hz: Double, sampleRate: Int = 44100): ByteArray {
        val frames = (seconds * sampleRate).toInt()
        val data = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val v = (0.5 * sin(2 * PI * hz * i / sampleRate) * 32767).toInt().toShort()
            data.putShort(v); data.putShort(v)
        }
        val pcm = data.array()
        val out = ByteArrayOutputStream()
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(2); h.putInt(sampleRate)
        h.putInt(sampleRate * 4); h.putShort(4); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(pcm.size)
        out.write(h.array()); out.write(pcm)
        return out.toByteArray()
    }

    /** Android 10+: ilova o'z faylini MediaStore orqali yozadi (ruxsatsiz). */
    fun insert(context: Context, name: String, seconds: Double, hz: Double): Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val cr = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "$name.wav")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav")
            put(MediaStore.Audio.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return null
        cr.openOutputStream(uri)?.use { it.write(wav(seconds, hz)) }
        cr.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    fun cleanup(context: Context) {
        if (Build.VERSION.SDK_INT < 29) return
        runCatching {
            context.contentResolver.delete(
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?", arrayOf("$FOLDER%"),
            )
        }
    }
}
