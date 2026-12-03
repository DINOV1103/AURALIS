@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.dinov.auralis.data.MediaScanner
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.playback.MediaItems
import uz.dinov.auralis.playback.PlaybackService
import java.util.concurrent.TimeUnit

/**
 * Haqiqiy qurilma/emulator testlari: MediaStore kashfiyoti, o'chirilgan fayllarni aniqlash va
 * Media3 xizmati orqali ijro (play/pause, seek, next/prev, shuffle, repeat, navbat saqlanishi, audio fokus).
 */
@RunWith(AndroidJUnit4::class)
class DiscoveryAndPlaybackTest {
    @get:Rule
    val permission: GrantPermissionRule = if (Build.VERSION.SDK_INT >= 33)
        GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO) else GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE)

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val instr get() = InstrumentationRegistry.getInstrumentation()

    @Before fun setUp() { assumeTrue(Build.VERSION.SDK_INT >= 29); TestAudio.cleanup(context) }
    @After fun tearDown() = TestAudio.cleanup(context)

    private fun scanTestFolder(): List<Track> = runBlocking {
        MediaScanner(context).scan(MediaScanner.Options(minDurationMs = 0, skipSystemSounds = false), emptyMap()) {}
            .filter { it.folder.startsWith(TestAudio.FOLDER) }
    }

    private fun waitFor(timeoutMs: Long = 15_000, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) { if (cond()) return true; Thread.sleep(200) }
        return cond()
    }

    @Test fun discoversRealFilesWithMetadataAndDetectsRemoval() {
        val a = TestAudio.insert(context, "Auralis Test A", 3.0, 440.0)
        val b = TestAudio.insert(context, "Auralis Test B", 4.0, 660.0)
        assertNotNull(a); assertNotNull(b)
        var found = emptyList<Track>()
        assertTrue("MediaStore fayllarni indekslamadi", waitFor { found = scanTestFolder(); found.size == 2 && found.all { it.durationMs > 0 } })
        val byTitle = found.associateBy { it.title }
        val ta = byTitle.getValue("Auralis Test A")
        assertTrue(ta.durationMs in 2_500..3_500)
        assertEquals("audio/x-wav", ta.mimeType)
        assertTrue(ta.uri.startsWith("content://media/"))
        assertTrue(ta.sizeBytes > 0)
        assertEquals("", ta.artist) // <unknown> -> bo'sh (UI'da "Noma'lum ijrochi")
        // Minimal davomiylik filtri qisqa yozuvlarni chiqaradi
        val filtered = runBlocking { MediaScanner(context).scan(MediaScanner.Options(minDurationMs = 30_000), emptyMap()) {} }
        assertTrue(filtered.none { it.folder.startsWith(TestAudio.FOLDER) })
        // O'chirilgan fayl keyingi skanerlashda yo'qoladi
        context.contentResolver.delete(a!!, null, null)
        assertTrue(waitFor { scanTestFolder().map { it.title } == listOf("Auralis Test B") })
    }

    @Test fun playbackThroughMediaSessionService() {
        TestAudio.insert(context, "Play 1", 6.0, 330.0)
        TestAudio.insert(context, "Play 2", 6.0, 550.0)
        TestAudio.insert(context, "Play 3", 6.0, 880.0)
        var tracks = emptyList<Track>()
        assertTrue(waitFor { tracks = scanTestFolder().sortedBy { it.title }; tracks.size == 3 && tracks.all { it.durationMs > 0 } })
        val items = tracks.map { MediaItems.from(it) }

        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val c = future.get(15, TimeUnit.SECONDS)
        fun <T> main(block: () -> T): T { var r: T? = null; instr.runOnMainSync { r = block() }; @Suppress("UNCHECKED_CAST") return r as T }
        try {
            main { c.setMediaItems(items); c.prepare(); c.play() }
            assertTrue("ijro boshlanmadi", waitFor { main { c.isPlaying } })
            Thread.sleep(1500)
            assertTrue("pozitsiya oshmadi", main { c.currentPosition } > 500)

            main { c.pause() }
            assertTrue(waitFor { !main { c.isPlaying } })
            main { c.seekTo(3_000) }
            assertTrue(waitFor { main { c.currentPosition } in 2_900..3_500 })

            main { c.seekToNextMediaItem() }
            assertTrue(waitFor { main { c.currentMediaItemIndex } == 1 })
            assertEquals(tracks[1].id.toString(), main { c.currentMediaItem?.mediaId })
            main { c.seekToPreviousMediaItem() }
            assertTrue(waitFor { main { c.currentMediaItemIndex } == 0 })

            main { c.shuffleModeEnabled = true; c.repeatMode = Player.REPEAT_MODE_ONE }
            assertTrue(waitFor { main { c.shuffleModeEnabled && c.repeatMode == Player.REPEAT_MODE_ONE } })
            main { c.shuffleModeEnabled = false; c.repeatMode = Player.REPEAT_MODE_ALL }
            assertTrue(waitFor { main { c.repeatMode == Player.REPEAT_MODE_ALL } })

            // Navbat bazaga saqlanadi (ilova qayta ochilganda tiklash uchun)
            val app = context as AuralisApp
            assertTrue("navbat saqlanmadi", waitFor(8_000) { runBlocking { app.container.db.queue().getAll().map { it.trackId } } == tracks.map { it.id } })

            // Audio fokus: boshqa ilova qisqa fokus olsa — pauza, qaytarsa — davom etadi
            main { c.play() }
            assertTrue(waitFor { main { c.isPlaying } })
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build()).build()
            val granted = am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (granted) {
                assertTrue("fokus yo'qolganda pauza bo'lmadi", waitFor(5_000) { !main { c.isPlaying } })
                am.abandonAudioFocusRequest(req)
                assertTrue("fokus qaytganda davom etmadi", waitFor(5_000) { main { c.isPlaying } })
            }
            main { c.stop(); c.clearMediaItems() }
            assertFalse(main { c.isPlaying })
        } finally {
            instr.runOnMainSync { MediaController.releaseFuture(future) }
        }
    }
}
