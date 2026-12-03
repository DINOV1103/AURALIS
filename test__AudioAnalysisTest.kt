@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin

/** FFT spektri haqiqiy signalga mos kelishini tekshiradi (tasodifiy animatsiya emasligi isboti). */
class AudioAnalysisTest {
    private fun feedSine(a: SpectrumAnalyzer, hz: Double, amp: Double = 0.8, seconds: Double = 0.2): FloatArray {
        val out = FloatArray(a.bandCount)
        var bass = 0f
        val n = (a.sampleRate * seconds).toInt()
        for (i in 0 until n) {
            if (a.push((amp * sin(2 * PI * hz * i / a.sampleRate)).toFloat())) bass = a.compute(out)
        }
        return out.also { lastBass = bass }
    }
    private var lastBass = 0f

    private fun peakBand(bands: FloatArray) = bands.indices.maxBy { bands[it] }

    @Test fun silenceProducesNoBars() {
        val a = SpectrumAnalyzer(2048, 64).apply { configure(44100) }
        val out = FloatArray(64)
        repeat(4096) { a.push(0f) }
        a.compute(out)
        assertTrue(out.all { it == 0f })
    }

    @Test fun sinePeaksInMatchingBand() {
        val a = SpectrumAnalyzer(2048, 64).apply { configure(44100) }
        val low = peakBand(feedSine(a, 100.0))
        a.reset()
        val mid = peakBand(feedSine(a, 1000.0))
        a.reset()
        val high = peakBand(feedSine(a, 8000.0))
        assertTrue("past < o'rta < yuqori: $low $mid $high", low < mid && mid < high)
        // log-shkala: 35 Hz..16 kHz, 64 polosa
        val expectedMid = (64 * log10(1000.0 / 35) / log10(16000.0 / 35)).toInt()
        assertTrue("1 kHz polosasi $mid ~ $expectedMid", abs(mid - expectedMid) <= 2)
    }

    @Test fun bassEnergyReactsToLowFrequencies() {
        val a = SpectrumAnalyzer(2048, 64).apply { configure(48000) }
        feedSine(a, 60.0)
        val bassLow = lastBass
        a.reset()
        feedSine(a, 5000.0)
        val bassHigh = lastBass
        assertTrue("bass $bassLow > $bassHigh", bassLow > bassHigh + 0.2f)
    }

    @Test fun louderSignalGivesHigherLevel() {
        val a = SpectrumAnalyzer(2048, 64).apply { configure(44100) }
        val quiet = feedSine(a, 440.0, amp = 0.05)
        a.reset()
        val loud = feedSine(a, 440.0, amp = 0.9)
        val i = peakBand(loud)
        assertTrue(loud[i] > quiet[i])
    }

    @Test fun eqPresetsInterpolateAndClamp() {
        val freqs = listOf(60, 230, 910, 3600, 14000)
        val bass = EqPresets.levelsFor("bass", freqs, -1500, 1500)
        assertEquals(600, bass[0])
        assertTrue(bass[0] > bass[2] && bass[2] >= bass[4])
        val clamped = EqPresets.levelsFor("bass", freqs, -300, 300)
        assertTrue(clamped.all { it in -300..300 })
        assertTrue(EqPresets.levelsFor("balanced", freqs, -1500, 1500).all { it == 0 })
        EqPresets.names.forEach { assertEquals(freqs.size, EqPresets.levelsFor(it, freqs, -1500, 1500).size) }
    }

    @Test fun headroomPreventsClipping() {
        assertEquals(-6f, EqPresets.headroomDb(listOf(600, 200, -300)), 0.001f)
        assertEquals(0f, EqPresets.headroomDb(listOf(-200, -100)), 0.001f)
    }

    @Test fun presetEncoding() {
        val lv = listOf(300, -150, 0, 1200, -1500)
        assertEquals(lv, EqPresets.decode(EqPresets.encode(lv)))
        val user = mapOf("Mening" to lv, "Kecha" to listOf(0, 0, 0, 0, 0))
        assertEquals(user, EqPresets.decodeUser(EqPresets.encodeUser(user)))
    }

    @Test fun replayGainParsingAndUslt() {
        assertEquals(-6.48f, MetadataParser.parseDb("-6.48 dB")!!, 0.001f)
        assertEquals(2.5f, MetadataParser.parseDb("+2,5 dB")!!, 0.001f)
        assertNull(MetadataParser.parseDb("none"))
        val text = "Birinchi qator\nIkkinchi qator"
        val utf8 = byteArrayOf(3) + "uzb".toByteArray() + byteArrayOf(0) + text.toByteArray(Charsets.UTF_8)
        assertEquals(text, MetadataParser.decodeUslt(utf8))
        val utf16 = byteArrayOf(1) + "eng".toByteArray() + "d".toByteArray(Charsets.UTF_16) + byteArrayOf(0, 0) + text.toByteArray(Charsets.UTF_16)
        assertEquals(text, MetadataParser.decodeUslt(utf16))
        assertNotNull(MetadataParser.decodeUslt(byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "a".toByteArray()))
    }

    @Test fun gainConversion() {
        assertEquals(1f, Gain.dbToLinear(0f), 0.0001f)
        assertEquals(0.5012f, Gain.dbToLinear(-6f), 0.001f)
    }
}
