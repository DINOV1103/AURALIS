@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Xizmat va sozlamalar o'rtasida bo'lishiladigan DSP parametrlari. */
object DspParams {
    /** -1 (chap) .. 0 .. +1 (o'ng). Faqat susaytiradi — hech qachon kuchaytirmaydi. */
    @Volatile var balance: Float = 0f
    /** Ekvalayzer kuchaytirganda kliplanmasligi uchun oldindan pasaytirish (dB, <= 0). */
    @Volatile var preGainDb: Float = 0f
    @Volatile var analysisEnabled: Boolean = true
}

/**
 * ExoPlayer audio zanjiridagi o'tkazuvchi protsessor:
 *  - balans (L/R) va kliplanishga qarshi zaxira (pre-gain) — faqat susaytirish;
 *  - spektr tahlili uchun PCM namunalarini SpectrumAnalyzer'ga uzatish (faqat UI ko'rinib turganda).
 * 16-bit PCM bilan ishlaydi (DefaultAudioSink float chiqishsiz rejimda shu formatni beradi);
 * boshqa formatlarda nofaol bo'ladi va audio o'zgarmasdan o'tadi.
 */
class AuralisAudioProcessor : BaseAudioProcessor() {
    private val analyzer = SpectrumAnalyzer(2048, SpectrumBus.BANDS)
    private val bands = FloatArray(SpectrumBus.BANDS)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        analyzer.configure(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val out = replaceOutputBuffer(size)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bal = DspParams.balance
        val pre = if (DspParams.preGainDb < 0f) Gain.dbToLinear(DspParams.preGainDb) else 1f
        val gl = pre * (if (channels == 2 && bal > 0f) 1f - bal else 1f)
        val gr = pre * (if (channels == 2 && bal < 0f) 1f + bal else 1f)
        val scale = gl != 1f || gr != 1f
        val analyze = DspParams.analysisEnabled && SpectrumBus.consumers > 0
        while (input.remaining() >= 2 * channels) {
            var mono = 0f
            for (c in 0 until channels) {
                val s = input.short
                val v: Short = if (scale) {
                    val g = if (channels == 2) (if (c == 0) gl else gr) else gl
                    (s * g).toInt().coerceIn(-32768, 32767).toShort()
                } else s
                out.putShort(v)
                if (analyze) mono += v / 32768f
            }
            if (analyze && analyzer.push(mono / channels)) {
                val bass = analyzer.compute(bands)
                SpectrumBus.publish(bands, bass, System.nanoTime())
            }
        }
        // To'liq bo'lmagan kadr qoldig'i (amalda bo'lmaydi) — o'zgarishsiz o'tkaziladi
        while (input.hasRemaining()) out.put(input.get())
        out.flip()
    }

    override fun onFlush() { analyzer.reset() }
    override fun onReset() { analyzer.reset(); SpectrumBus.clear() }
}
