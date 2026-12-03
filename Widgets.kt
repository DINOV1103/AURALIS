@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package uz.dinov.auralis.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.media3.common.Player
import androidx.media3.session.MediaButtonReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.dinov.auralis.MainActivity
import uz.dinov.auralis.R
import uz.dinov.auralis.data.Artwork
import uz.dinov.auralis.data.ArtworkLoader
import uz.dinov.auralis.playback.MediaItems
import java.io.File

/** Vidjet holati: xizmat yozadi, vidjet o'qiydi (jarayon qayta ishga tushsa ham saqlanadi). */
data class WidgetSnapshot(val title: String, val artist: String, val playing: Boolean, val hasTrack: Boolean, val artPath: String?)

object WidgetSync {
    private const val PREFS = "auralis_widget"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var lastArtKey: String? = null

    fun read(context: Context): WidgetSnapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            title = p.getString("title", "").orEmpty(),
            artist = p.getString("artist", "").orEmpty(),
            playing = p.getBoolean("playing", false),
            hasTrack = p.getBoolean("has", false),
            artPath = p.getString("art", null),
        )
    }

    /** Xizmatdan chaqiriladi (asosiy oqimda); og'ir ish IO oqimida. */
    fun push(context: Context, player: Player) {
        val app = context.applicationContext
        val item = player.currentMediaItem
        val md = item?.mediaMetadata
        val title = md?.title?.toString().orEmpty()
        val artist = md?.artist?.toString().orEmpty()
        val playing = player.isPlaying
        val trackId = MediaItems.trackId(item)
        job?.cancel()
        job = scope.launch {
            val container = (app as? uz.dinov.auralis.AuralisApp)?.container
            val track = trackId?.let { container?.library?.snapshot?.value?.byId?.get(it) }
            val artFile = File(app.cacheDir, "widget_art.png")
            var artPath: String? = null
            if (track != null) {
                val key = Artwork.of(track).key
                if (key == lastArtKey && artFile.exists()) artPath = artFile.path
                else {
                    val bmp = ArtworkLoader.load(app, Artwork.of(track), 256)
                    if (bmp != null) {
                        runCatching { artFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                        artPath = artFile.path
                    } else artFile.delete()
                    lastArtKey = key
                }
            }
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("title", title).putString("artist", artist).putBoolean("playing", playing)
                .putBoolean("has", item != null).putString("art", artPath).apply()
            runCatching { CompactWidget().updateAll(app) }
            runCatching { PremiumWidget().updateAll(app) }
        }
    }

    fun mediaKey(context: Context, keyCode: Int): Intent =
        Intent(Intent.ACTION_MEDIA_BUTTON)
            .setComponent(ComponentName(context, MediaButtonReceiver::class.java))
            .setData(Uri.parse("auralis://widget/key/$keyCode"))
            .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))

    fun loadArt(path: String?): Bitmap? = path?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
}

private val TextPrimary = ColorProvider(Color(0xFFF5F7FA))
private val TextSecondary = ColorProvider(Color(0xFF94A3B8))

@Composable
private fun ControlButton(context: Context, icon: Int, keyCode: Int, size: Int, primary: Boolean = false) {
    Box(
        modifier = GlanceModifier.size(size.dp)
            .then(if (primary) GlanceModifier.background(ImageProvider(R.drawable.widget_btn_bg)) else GlanceModifier)
            .cornerRadius((size / 2).dp)
            .clickable(actionSendBroadcast(WidgetSync.mediaKey(context, keyCode))),
        contentAlignment = Alignment.Center,
    ) {
        Image(provider = ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size((size * 0.55f).toInt().dp))
    }
}

@Composable
private fun Art(bitmap: Bitmap?, size: Int) {
    Box(
        modifier = GlanceModifier.size(size.dp).cornerRadius(14.dp).background(ImageProvider(R.drawable.widget_art_bg)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(ImageProvider(bitmap), contentDescription = null, modifier = GlanceModifier.size(size.dp).cornerRadius(14.dp), contentScale = ContentScale.Crop)
        } else {
            Image(ImageProvider(R.drawable.ic_w_note), contentDescription = null, modifier = GlanceModifier.size((size / 2).dp))
        }
    }
}

@Composable
private fun Controls(context: Context, s: WidgetSnapshot, big: Int, small: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ControlButton(context, R.drawable.ic_w_prev, KeyEvent.KEYCODE_MEDIA_PREVIOUS, small)
        Spacer(GlanceModifier.width(6.dp))
        ControlButton(context, if (s.playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, big, primary = true)
        Spacer(GlanceModifier.width(6.dp))
        ControlButton(context, R.drawable.ic_w_next, KeyEvent.KEYCODE_MEDIA_NEXT, small)
    }
}

/** 4×1 ixcham pleer */
class CompactWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetSync.read(context)
        val art = WidgetSync.loadArt(s.artPath)
        provideContent {
            Row(
                modifier = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(24.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp).clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(art, 44)
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(s.title.ifBlank { "AURALIS" }, maxLines = 1, style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    Text(s.artist.ifBlank { "More Than Music" }, maxLines = 1, style = TextStyle(color = TextSecondary, fontSize = 12.sp))
                }
                Controls(context, s, 40, 32)
            }
        }
    }
}

/** 4×2 premium pleer */
class PremiumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetSync.read(context)
        val art = WidgetSync.loadArt(s.artPath)
        provideContent {
            Row(
                modifier = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(24.dp)
                    .padding(12.dp).clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(art, 96)
                Spacer(GlanceModifier.width(14.dp))
                Column(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (s.playing) "▶ AURALIS" else "AURALIS", style = TextStyle(color = ColorProvider(Color(0xFF00D9FF)), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(4.dp))
                    Text(s.title.ifBlank { "More Than Music" }, maxLines = 2, style = TextStyle(color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    Text(s.artist.ifBlank { "Feel Every Beat" }, maxLines = 1, style = TextStyle(color = TextSecondary, fontSize = 13.sp))
                    Spacer(GlanceModifier.height(10.dp))
                    Box(modifier = GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { Controls(context, s, 46, 36) }
                }
            }
        }
    }
}

class CompactWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CompactWidget() }
class PremiumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PremiumWidget() }
