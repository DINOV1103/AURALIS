@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.dinov.auralis.data.AppSettings
import kotlin.math.ln
import kotlin.math.roundToInt

/** Qurilma ekvalayzeri haqida haqiqiy ma'lumot (polosalar soni va chastotalari qurilmadan olinadi). */
data class EqInfo(
    val eqSupported: Boolean = false,
    val bassSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
    val bandCount: Int = 0,
    val centerFreqsHz: List<Int> = emptyList(),
    val minMb: Int = -1500,
    val maxMb: Int = 1500,
    val levelsMb: List<Int> = emptyList(),
    val sessionId: Int = 0,
    val error: String? = null,
)

/** Tayyor presetlar: mos yozuvlar chastotalarida (Hz → dB) egri chiziq; qurilma polosalariga log-interpolyatsiya qilinadi. */
object EqPresets {
    val names = listOf("balanced", "bass", "vocal", "rock", "pop", "jazz", "classical", "electronic", "acoustic", "cinematic")
    private val ref = floatArrayOf(60f, 150f, 400f, 1000f, 2400f, 6000f, 12000f)
    private val curves: Map<String, FloatArray> = mapOf(
        "balanced" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "bass" to floatArrayOf(6f, 4.5f, 1.5f, 0f, 0f, 0f, 0f),
        "vocal" to floatArrayOf(-2f, -1f, 1.5f, 3.5f, 3f, 1f, 0f),
        "rock" to floatArrayOf(4.5f, 2.5f, -1.5f, -1f, 1.5f, 3.5f, 4f),
        "pop" to floatArrayOf(-1f, 2f, 3.5f, 3f, 1f, -0.5f, -1f),
        "jazz" to floatArrayOf(3f, 2f, 1f, 1.5f, -1f, 1.5f, 3f),
        "classical" to floatArrayOf(3.5f, 2.5f, 0f, 0f, -0.5f, 2f, 3f),
        "electronic" to floatArrayOf(5f, 3.5f, 0f, -1f, 1f, 3f, 4.5f),
        "acoustic" to floatArrayOf(3f, 2f, 1f, 1f, 2f, 2f, 1f),
        "cinematic" to floatArrayOf(5f, 3f, -1f, 0f, 2f, 3f, 2f),
    )

    /** Preset qiymatlarini qurilma polosalariga moslash (millibel, diapazonga qisilgan). */
    fun levelsFor(name: String, centerFreqsHz: List<Int>, minMb: Int, maxMb: Int): List<Int> {
        val curve = curves[name] ?: curves.getValue("balanced")
        return centerFreqsHz.map { f -> (interpolate(curve, f.toFloat()) * 100f).roundToInt().coerceIn(minMb, maxMb) }
    }

    private fun interpolate(curve: FloatArray, f: Float): Float {
        if (f <= ref.first()) return curve.first()
        if (f >= ref.last()) return curve.last()
        for (i in 0 until ref.size - 1) {
            if (f <= ref[i + 1]) {
                val t = ((ln(f) - ln(ref[i])) / (ln(ref[i + 1]) - ln(ref[i])))
                return curve[i] + (curve[i + 1] - curve[i]) * t
            }
        }
        return 0f
    }

    /** Kliplanishning oldini olish: eng katta kuchaytirish qadar oldindan pasaytirish (dB, <= 0). */
    fun headroomDb(levelsMb: List<Int>): Float = -(levelsMb.maxOrNull() ?: 0).coerceAtLeast(0) / 100f

    fun encode(levels: List<Int>): String = levels.joinToString(",")
    fun decode(s: String): List<Int> = if (s.isBlank()) emptyList() else s.split(',').mapNotNull { it.trim().toIntOrNull() }

    /** Foydalanuvchi presetlari: "nom=lv1,lv2;nom2=..." */
    fun decodeUser(s: String): Map<String, List<Int>> = s.split(';').filter { '=' in it }.associate {
        it.substringBefore('=') to decode(it.substringAfter('='))
    }
    fun encodeUser(m: Map<String, List<Int>>): String = m.entries.joinToString(";") { "${it.key.replace(";", "").replace("=", "")}=${encode(it.value)}" }
}

/**
 * Android audiofx effektlarini ilovaning doimiy audio sessiyasiga ulaydi.
 * Sessiya ID ilova ishga tushganda bir marta yaratiladi va ExoPlayer'ga beriladi — shuning uchun
 * ekvalayzer ijro boshlanishidan oldin ham sozlanadi. Sessiya o'zgarsa effektlar qayta yaratiladi.
 * Qurilma effektni qo'llamasa — tegishli boshqaruv o'chirib qo'yiladi (soxta slayder yo'q).
 */
class AudioEffectsController(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    var sessionId: Int = audioManager.generateAudioSessionId()
        private set

    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var virt: Virtualizer? = null
    private var last: AppSettings? = null

    private val _info = MutableStateFlow(EqInfo())
    val info: StateFlow<EqInfo> = _info.asStateFlow()

    init { create() }

    @Synchronized
    private fun create() {
        var error: String? = null
        eq = try { Equalizer(0, sessionId) } catch (e: Throwable) { Log.w(TAG, "Equalizer yo'q", e); error = e.message; null }
        bass = try { BassBoost(0, sessionId) } catch (e: Throwable) { Log.w(TAG, "BassBoost yo'q", e); null }
        virt = try { Virtualizer(0, sessionId) } catch (e: Throwable) { Log.w(TAG, "Virtualizer yo'q", e); null }
        val e = eq
        _info.value = if (e != null) {
            val n = e.numberOfBands.toInt()
            val range = e.bandLevelRange
            EqInfo(
                eqSupported = true,
                bassSupported = bass?.strengthSupported == true,
                virtualizerSupported = virt?.strengthSupported == true,
                bandCount = n,
                centerFreqsHz = (0 until n).map { e.getCenterFreq(it.toShort()) / 1000 },
                minMb = range[0].toInt(), maxMb = range[1].toInt(),
                levelsMb = (0 until n).map { e.getBandLevel(it.toShort()).toInt() },
                sessionId = sessionId,
            )
        } else EqInfo(
            bassSupported = bass?.strengthSupported == true,
            virtualizerSupported = virt?.strengthSupported == true,
            sessionId = sessionId, error = error,
        )
    }

    /** ExoPlayer boshqa sessiya ID olgan bo'lsa effektlar yangi sessiyaga qayta ulanadi. */
    @Synchronized
    fun rebind(newSessionId: Int) {
        if (newSessionId == 0 || newSessionId == sessionId) return
        releaseEffects()
        sessionId = newSessionId
        create()
        last?.let { apply(it) }
    }

    /** Sozlamalarni haqiqiy effektlarga qo'llaydi. Kuzatilgan darajalarni qaytaradi. */
    @Synchronized
    fun apply(s: AppSettings) {
        last = s
        val i = _info.value
        val on = s.eqEnabled
        var levels: List<Int> = emptyList()
        eq?.let { e ->
            try {
                levels = currentLevels(s, i)
                levels.forEachIndexed { band, mb -> e.setBandLevel(band.toShort(), mb.toShort()) }
                e.enabled = on
            } catch (t: Throwable) { Log.w(TAG, "EQ qo'llanmadi", t) }
        }
        bass?.let { b ->
            try {
                if (b.strengthSupported) b.setStrength(s.bassStrength.coerceIn(0, 1000).toShort())
                b.enabled = on && s.bassStrength > 0
            } catch (t: Throwable) { Log.w(TAG, "BassBoost qo'llanmadi", t) }
        }
        virt?.let { v ->
            try {
                if (v.strengthSupported) v.setStrength(s.virtualizerStrength.coerceIn(0, 1000).toShort())
                v.enabled = on && s.virtualizerStrength > 0
            } catch (t: Throwable) { Log.w(TAG, "Virtualizer qo'llanmadi", t) }
        }
        DspParams.balance = s.balance.coerceIn(-1f, 1f)
        DspParams.preGainDb = if (on && levels.isNotEmpty()) EqPresets.headroomDb(levels) else 0f
        if (levels.isNotEmpty()) _info.value = i.copy(levelsMb = levels)
    }

    fun currentLevels(s: AppSettings, i: EqInfo = _info.value): List<Int> {
        if (i.bandCount == 0) return emptyList()
        val custom = EqPresets.decode(s.eqCustomLevels)
        return if (custom.size == i.bandCount) custom.map { it.coerceIn(i.minMb, i.maxMb) }
        else EqPresets.levelsFor(s.eqPreset, i.centerFreqsHz, i.minMb, i.maxMb)
    }

    @Synchronized
    private fun releaseEffects() {
        listOf(eq, bass, virt).forEach { try { it?.release() } catch (_: Throwable) {} }
        eq = null; bass = null; virt = null
    }

    companion object { private const val TAG = "AuralisEffects" }
}
