package uz.dinov.auralis.probe

// VAQTINCHALIK: CI'da kutubxona API'larini erta tekshirish uchun. Keyingi commit'da o'chiriladi.
import android.content.Context
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.Metadata
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.common.MediaItem
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.nio.ByteBuffer

class ProbeProcessor : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat = inputAudioFormat
    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        out.put(inputBuffer); out.flip()
    }
}

class ProbeRenderers(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
        DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf<AudioProcessor>(ProbeProcessor())).build()
}

fun probeMetadata(m: Metadata): String {
    val sb = StringBuilder()
    for (i in 0 until m.length()) {
        when (val e = m.get(i)) {
            is TextInformationFrame -> sb.append(e.id).append(e.description).append(e.values.joinToString())
            is BinaryFrame -> sb.append(e.id).append(e.data.size)
            is VorbisComment -> sb.append(e.key).append(e.value)
        }
    }
    return sb.toString()
}

class ProbeCallback : MediaSession.Callback {
    override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
        Futures.immediateFuture(mediaItems)
    override fun onPlaybackResumption(mediaSession: MediaSession, controller: MediaSession.ControllerInfo): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
        Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L))
}

fun probeNotif(context: Context) = DefaultMediaNotificationProvider.Builder(context).setChannelName(android.R.string.ok).build()
