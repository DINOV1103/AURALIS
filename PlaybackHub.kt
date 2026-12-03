@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.Charset

/** Dekoderdan olingan haqiqiy format ma'lumoti. Noma'lum qiymatlar null — taxmin qilinmaydi. */
data class AudioInfo(
    val mediaId: String,
    val codec: String,
    val sampleRateHz: Int?,
    val channels: Int?,
    val bitrateBps: Int?,
    val bitsPerSample: Int?,
)

data class EmbeddedMeta(val mediaId: String, val lyrics: String?, val replayGainDb: Float?)

/**
 * Bir jarayon ichidagi ijro markazi: xizmat (PlaybackService) va UI o'rtasida MediaController
 * uzatmaydigan ma'lumotlar (format, joylangan matn, ReplayGain, xatolar) shu yerda.
 */
object PlaybackHub {
    @Volatile var player: ExoPlayer? = null
        private set

    private val _audioInfo = MutableStateFlow<AudioInfo?>(null)
    val audioInfo: StateFlow<AudioInfo?> = _audioInfo.asStateFlow()

    private val _embedded = MutableStateFlow<EmbeddedMeta?>(null)
    val embedded: StateFlow<EmbeddedMeta?> = _embedded.asStateFlow()

    private val _events = MutableSharedFlow<HubEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HubEvent> = _events.asSharedFlow()

    /** Ovoz ko'paytuvchilari: ReplayGain (<=1) va uyqu taymeri so'nishi. Natija player.volume ga yoziladi. */
    @Volatile var replayGainVolume = 1f
    @Volatile var fadeVolume = 1f

    fun attach(p: ExoPlayer) { player = p }
    fun detach(p: ExoPlayer) { if (player === p) player = null }

    fun applyVolume() { player?.volume = (replayGainVolume * fadeVolume).coerceIn(0f, 1f) }

    fun emit(e: HubEvent) { _events.tryEmit(e) }

    fun onTracks(mediaId: String, tracks: Tracks) {
        var info: AudioInfo? = null
        var meta = EmbeddedMeta(mediaId, null, null)
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val f = group.getTrackFormat(i)
                info = formatInfo(mediaId, f)
                f.metadata?.let { meta = MetadataParser.parse(mediaId, it, meta) }
            }
        }
        _audioInfo.value = info
        _embedded.value = meta
    }

    fun clearTrackInfo() { _audioInfo.value = null; _embedded.value = null }

    private fun formatInfo(mediaId: String, f: Format): AudioInfo {
        val mime = f.sampleMimeType ?: f.containerMimeType ?: ""
        val codec = when (mime) {
            MimeTypes.AUDIO_MPEG -> "MP3"
            MimeTypes.AUDIO_FLAC -> "FLAC"
            MimeTypes.AUDIO_AAC -> "AAC"
            MimeTypes.AUDIO_OPUS -> "OPUS"
            MimeTypes.AUDIO_VORBIS -> "VORBIS"
            MimeTypes.AUDIO_RAW, MimeTypes.AUDIO_WAV -> "WAV"
            MimeTypes.AUDIO_ALAC -> "ALAC"
            MimeTypes.AUDIO_AC3 -> "AC-3"
            MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
            MimeTypes.AUDIO_AMR_NB, MimeTypes.AUDIO_AMR_WB -> "AMR"
            else -> mime.substringAfter('/').uppercase().ifBlank { "AUDIO" }
        }
        val bits = when (f.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
            C.ENCODING_PCM_8BIT -> 8
            else -> null
        }
        val bitrate = listOf(f.averageBitrate, f.bitrate, f.peakBitrate).firstOrNull { it != Format.NO_VALUE && it > 0 }
        return AudioInfo(
            mediaId = mediaId, codec = codec,
            sampleRateHz = f.sampleRate.takeIf { it != Format.NO_VALUE && it > 0 },
            channels = f.channelCount.takeIf { it != Format.NO_VALUE && it > 0 },
            bitrateBps = bitrate, bitsPerSample = bits,
        )
    }
}

sealed interface HubEvent {
    data class Skipped(val title: String) : HubEvent
    data object SleepTimerFinished : HubEvent
}

/** Faylga joylangan metama'lumotdan qo'shiq matni va ReplayGain qiymatini ajratish. */
object MetadataParser {
    private val dbRegex = Regex("([-+]?\\d+(?:[.,]\\d+)?)")

    fun parse(mediaId: String, m: Metadata, base: EmbeddedMeta = EmbeddedMeta(mediaId, null, null)): EmbeddedMeta {
        var lyrics = base.lyrics
        var rg = base.replayGainDb
        for (i in 0 until m.length()) {
            when (val e = m.get(i)) {
                is TextInformationFrame -> {
                    if (e.id == "USLT" || e.id == "©lyr") lyrics = lyrics ?: e.values.joinToString("\n").ifBlank { null }
                    if (e.id == "TXXX" && e.description.equals("REPLAYGAIN_TRACK_GAIN", true)) rg = rg ?: parseDb(e.values.firstOrNull())
                    if (e.id == "TXXX" && (e.description.equals("LYRICS", true) || e.description.equals("UNSYNCEDLYRICS", true))) lyrics = lyrics ?: e.values.joinToString("\n").ifBlank { null }
                }
                is BinaryFrame -> if (e.id == "USLT") lyrics = lyrics ?: decodeUslt(e.data)
                is VorbisComment -> {
                    val k = e.key.uppercase()
                    if (k == "LYRICS" || k == "UNSYNCEDLYRICS") lyrics = lyrics ?: e.value.ifBlank { null }
                    if (k == "REPLAYGAIN_TRACK_GAIN") rg = rg ?: parseDb(e.value)
                }
            }
        }
        return EmbeddedMeta(mediaId, lyrics, rg)
    }

    fun parseDb(s: String?): Float? = s?.let { dbRegex.find(it)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull() }

    /** ID3v2 USLT: [kodlash 1][til 3][tavsif\0][matn] */
    fun decodeUslt(data: ByteArray): String? {
        if (data.size < 5) return null
        val enc = data[0].toInt()
        val charset: Charset = when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        val wide = enc == 1 || enc == 2
        var p = 4
        if (wide) {
            while (p + 1 < data.size && !(data[p].toInt() == 0 && data[p + 1].toInt() == 0)) p += 2
            p += 2
        } else {
            while (p < data.size && data[p].toInt() != 0) p++
            p += 1
        }
        if (p >= data.size) return null
        val text = String(data, p, data.size - p, charset).trimEnd('\u0000').trim()
        return text.ifBlank { null }
    }
}
