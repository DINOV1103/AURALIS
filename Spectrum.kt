package uz.dinov.auralis.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Haqiqiy audio spektri: dekodlangan PCM namunalaridan FFT (Hann oynasi) hisoblanadi.
 * Tasodifiy animatsiya EMAS. Sof Kotlin — JVM unit testlari bilan tekshiriladi.
 */
class SpectrumAnalyzer(val fftSize: Int = 2048, val bandCount: Int = 64) {
    init { require(fftSize >= 64 && fftSize and (fftSize - 1) == 0) { "fftSize 2 ning darajasi bo'lishi kerak" } }

    private val ring = FloatArray(fftSize)
    private var writePos = 0
    private var filled = 0
    private var sinceLast = 0
    var sampleRate = 44100
        private set
    var hop = 735
        private set

    private val re = FloatArray(fftSize)
    private val im = FloatArray(fftSize)
    private val window = FloatArray(fftSize) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / (fftSize - 1))).toFloat() }
    private val bitRev = IntArray(fftSize).also { arr ->
        val bits = Integer.numberOfTrailingZeros(fftSize)
        for (i in 0 until fftSize) arr[i] = Integer.reverse(i) ushr (32 - bits)
    }
    private val cosT = FloatArray(fftSize / 2) { cos(-2.0 * PI * it / fftSize).toFloat() }
    private val sinT = FloatArray(fftSize / 2) { sin(-2.0 * PI * it / fftSize).toFloat() }
    private var bandEdges = IntArray(bandCount + 1)
    val magnitudes = FloatArray(fftSize / 2)

    init { configure(44100) }

    fun configure(sampleRate: Int, framesPerSecond: Int = 60) {
        this.sampleRate = sampleRate
        hop = max(64, sampleRate / framesPerSecond)
        bandEdges = computeBandEdges(sampleRate)
        reset()
    }

    fun reset() { ring.fill(0f); writePos = 0; filled = 0; sinceLast = 0 }

    /** Mono namuna (-1..1). Yangi kadr tayyor bo'lsa true qaytaradi. */
    fun push(sample: Float): Boolean {
        ring[writePos] = sample
        writePos = (writePos + 1) and (fftSize - 1)
        if (filled < fftSize) filled++
        sinceLast++
        if (filled == fftSize && sinceLast >= hop) { sinceLast = 0; return true }
        return false
    }

    /** Joriy oynadan polosalar (0..1) va bass energiyasini hisoblaydi. */
    fun compute(outBands: FloatArray): Float {
        for (i in 0 until fftSize) {
            val src = ring[(writePos + i) and (fftSize - 1)]
            val j = bitRev[i]
            re[j] = src * window[i]
            im[j] = 0f
        }
        fft()
        val norm = fftSize / 4f // to'liq shkaladagi sinus amplitudasi (Hann bilan)
        for (k in 0 until fftSize / 2) magnitudes[k] = sqrt(re[k] * re[k] + im[k] * im[k]) / norm
        return bandsFromMagnitudes(magnitudes, outBands)
    }

    fun bandsFromMagnitudes(mags: FloatArray, outBands: FloatArray): Float {
        val n = minOf(bandCount, outBands.size)
        var bass = 0f; var bassN = 0
        val binHz = sampleRate.toFloat() / fftSize
        for (b in 0 until n) {
            val lo = bandEdges[b]; val hi = max(lo + 1, bandEdges[b + 1])
            var peak = 0f
            for (k in lo until minOf(hi, mags.size)) if (mags[k] > peak) peak = mags[k]
            val db = 20f * log10(peak + 1e-9f)
            val v = ((db - MIN_DB) / (MAX_DB - MIN_DB)).coerceIn(0f, 1f)
            outBands[b] = v
            if (lo * binHz < 160f) { bass += v; bassN++ }
        }
        return if (bassN > 0) bass / bassN else 0f
    }

    private fun computeBandEdges(sr: Int): IntArray {
        val nyq = sr / 2f
        val fMin = 35f
        val fMax = minOf(16000f, nyq)
        val binHz = sr.toFloat() / fftSize
        return IntArray(bandCount + 1) { i ->
            val f = fMin * (fMax / fMin).pow(i.toFloat() / bandCount)
            (f / binHz).toInt().coerceIn(1, fftSize / 2 - 1)
        }
    }

    private fun fft() {
        var size = 2
        while (size <= fftSize) {
            val half = size / 2
            val step = fftSize / size
            var start = 0
            while (start < fftSize) {
                var k = 0
                for (j in start until start + half) {
                    val wr = cosT[k]; val wi = sinT[k]
                    val l = j + half
                    val tr = wr * re[l] - wi * im[l]
                    val ti = wr * im[l] + wi * re[l]
                    re[l] = re[j] - tr; im[l] = im[j] - ti
                    re[j] += tr; im[j] += ti
                    k += step
                }
                start += size
            }
            size *= 2
        }
    }

    companion object {
        const val MIN_DB = -72f
        const val MAX_DB = -8f
    }
}

/**
 * Ijro oqimi (xizmat) va UI o'rtasidagi spektr ko'prigi. Faqat ekran ko'rinib turganda (consumer > 0)
 * FFT hisoblanadi — fon rejimida va ekran qulfda batareya sarflanmaydi.
 */
object SpectrumBus {
    const val BANDS = 64
    private const val HISTORY = 48

    @Volatile var consumers = 0
        private set

    private val lock = Any()
    private val frames = Array(HISTORY) { FloatArray(BANDS) }
    private val bass = FloatArray(HISTORY)
    private val times = LongArray(HISTORY)
    private var head = -1

    /** Audio chiqishi PCM tahlilidan taxminan shuncha kechikadi (AudioTrack buferi). */
    var outputLatencyNanos: Long = 260_000_000L

    @Synchronized fun acquire() { consumers++ }
    @Synchronized fun release() { consumers = (consumers - 1).coerceAtLeast(0) }

    fun publish(bands: FloatArray, bassLevel: Float, nanoTime: Long) = synchronized(lock) {
        head = (head + 1) % HISTORY
        System.arraycopy(bands, 0, frames[head], 0, BANDS)
        bass[head] = bassLevel
        times[head] = nanoTime
    }

    /** Hozir quloqqa yetib kelayotgan kadr. Ma'lumot yo'q yoki eskirgan bo'lsa false. */
    fun read(out: FloatArray, now: Long = System.nanoTime()): Float? = synchronized(lock) {
        if (head < 0) return null
        val target = now - outputLatencyNanos
        var best = -1
        for (i in 0 until HISTORY) {
            val idx = (head - i + HISTORY) % HISTORY
            if (times[idx] == 0L) break
            if (times[idx] <= target) { best = idx; break }
        }
        if (best < 0) return null
        if (now - times[best] > 1_000_000_000L) return null
        System.arraycopy(frames[best], 0, out, 0, BANDS)
        bass[best]
    }

    fun clear() = synchronized(lock) { head = -1; times.fill(0L) }
}

/** dB <-> chiziqli */
object Gain {
    fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
}
