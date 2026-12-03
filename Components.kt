package uz.dinov.auralis.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import uz.dinov.auralis.data.Artwork
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.domain.TimeFmt

/** Aurora fon: toʻq obsidian ustida yumshoq sian/binafsha/magenta yorugʻlik. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, strength: Float = 1f, content: @Composable BoxScope.() -> Unit) {
    val accent = LocalAccent.current
    val flags = LocalThemeFlags.current
    Box(
        modifier = modifier.fillMaxSize().drawBehind {
            drawRect(flags.background)
            val w = size.width; val h = size.height
            drawRect(Brush.radialGradient(listOf(accent.secondary.copy(alpha = 0.28f * strength), Color.Transparent), center = Offset(w * 0.95f, h * 0.02f), radius = w * 0.95f))
            drawRect(Brush.radialGradient(listOf(accent.primary.copy(alpha = 0.16f * strength), Color.Transparent), center = Offset(w * 0.0f, h * 0.38f), radius = w * 0.8f))
            drawRect(Brush.radialGradient(listOf(Aur.Magenta.copy(alpha = 0.10f * strength), Color.Transparent), center = Offset(w * 0.7f, h * 1.0f), radius = w * 0.9f))
        },
        content = content,
    )
}

val GlassBorder = Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0AFFFFFF), Color(0x1AFFFFFF)))

fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), alpha: Float = 0.06f): Modifier =
    this.clip(shape).background(Color.White.copy(alpha = alpha)).border(1.dp, GlassBorder, shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.glass(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(contentPadding),
        content = content,
    )
}

/** Muqova: mavjud bo'lsa haqiqiy rasm, aks holda brend gradiyenti va nota belgisi. */
@Composable
fun ArtworkImage(track: Track?, modifier: Modifier = Modifier, corner: Dp = 14.dp, sizeHint: Dp = 96.dp, shape: Shape = RoundedCornerShape(corner)) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { sizeHint.roundToPx() }
    val seed = ((track?.albumId ?: 0L) % 4).toInt()
    val colors = when (seed) {
        0 -> listOf(Color(0xFF1B2551), Color(0xFF3A1E6E))
        1 -> listOf(Color(0xFF0F3550), Color(0xFF2B1E5C))
        2 -> listOf(Color(0xFF2D1650), Color(0xFF52164F))
        else -> listOf(Color(0xFF13294A), Color(0xFF173A5A))
    }
    Box(modifier.clip(shape).background(Brush.linearGradient(colors)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.fillMaxSize(0.38f))
        if (track != null) {
            val req = remember(track.id, px) { ImageRequest.Builder(context).data(Artwork.of(track)).size(px).crossfade(true).build() }
            AsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (action != null && onAction != null) {
            Text(
                "$action ›", style = MaterialTheme.typography.labelLarge, color = Aur.TextSecondary,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onAction).padding(6.dp),
            )
        }
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val s = LocalStrings.current
    Row(modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, s.back) }
        } else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun PillChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(50)
    val bg = if (selected) Brush.horizontalGradient(listOf(accent.primary.copy(alpha = 0.30f), accent.secondary.copy(alpha = 0.38f)))
    else Brush.horizontalGradient(listOf(Color(0x12FFFFFF), Color(0x0DFFFFFF)))
    val border = if (selected) Brush.horizontalGradient(listOf(accent.primary, accent.secondary)) else GlassBorder
    Row(
        modifier.clip(shape).background(bg).border(1.dp, border, shape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp), tint = if (selected) Aur.TextPrimary else Aur.TextSecondary); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) Aur.TextPrimary else Aur.TextSecondary, maxLines = 1)
    }
}

/** Asosiy CTA: brend gradiyentli tugma. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.heightIn(min = 52.dp).clip(shape)
            .background(Brush.horizontalGradient(listOf(accent.primary, Aur.Blue, accent.secondary)), alpha = if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = Aur.Obsidian, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, color = Aur.Obsidian, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier.heightIn(min = 48.dp).glass(RoundedCornerShape(16.dp), 0.07f).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp, tint: Color = Aur.TextPrimary, glassy: Boolean = true) {
    Box(
        modifier.size(size).then(if (glassy) Modifier.glass(CircleShape, 0.07f) else Modifier.clip(CircleShape)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

/** "Hozir ijro etilmoqda" belgisi (holat ko'rsatkichi; spektr da'vo qilmaydi). */
@Composable
fun PlayingBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = LocalAccent.current.primary) {
    if (playing && LocalThemeFlags.current.animations) AnimatedBars(modifier, color) else BarsCanvas(modifier, color, 0f, false)
}

@Composable
private fun AnimatedBars(modifier: Modifier, color: Color) {
    val t = rememberInfiniteTransition(label = "bars")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "p")
    BarsCanvas(modifier, color, phase, true)
}

@Composable
private fun BarsCanvas(modifier: Modifier, color: Color, phase: Float, animate: Boolean) {
    Canvas(modifier.size(16.dp)) {
        val bw = size.width / 5f
        for (i in 0 until 3) {
            val v = if (animate) 0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin((phase + i * 0.33f) * Math.PI.toFloat())) else STATIC_BARS[i]
            val hgt = size.height * v
            drawRoundRect(color, Offset(bw * (i * 2), size.height - hgt), Size(bw, hgt), CornerRadius(bw / 2))
        }
    }
}

private val STATIC_BARS = floatArrayOf(0.5f, 0.9f, 0.65f)

@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    Row(
        modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onMore).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(10.dp)) }
        Box {
            ArtworkImage(track, Modifier.size(52.dp), corner = 12.dp, sizeHint = 52.dp)
            if (isCurrent) Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x99080B14)), contentAlignment = Alignment.Center) { PlayingBars(isPlaying) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isCurrent) accent.primary else Aur.TextPrimary)
            Text(
                listOf(track.artist.ifBlank { s.unknownArtist }, TimeFmt.duration(track.durationMs)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) trailing()
        IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, s.more, tint = Aur.TextSecondary) }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, actions: @Composable ColumnScope.() -> Unit = {}) {
    val accent = LocalAccent.current
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(Brush.radialGradient(listOf(accent.secondary.copy(alpha = 0.45f), Color.Transparent))),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = accent.primary, modifier = Modifier.size(38.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        actions()
    }
}

@Composable
fun SettingSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, icon: ImageVector? = null, enabled: Boolean = true) {
    val accent = LocalAccent.current
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = accent.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedThumbColor = Aur.TextPrimary, checkedTrackColor = accent.primary.copy(alpha = 0.85f), uncheckedTrackColor = Color(0x22FFFFFF), uncheckedBorderColor = Color(0x33FFFFFF), uncheckedThumbColor = Aur.TextSecondary),
        )
    }
}

@Composable
fun SettingRow(title: String, onClick: () -> Unit, subtitle: String? = null, icon: ImageVector? = null, trailing: (@Composable () -> Unit)? = null) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = accent.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
        }
        if (trailing != null) trailing() else Text("›", style = MaterialTheme.typography.titleLarge, color = Aur.TextTertiary)
    }
}

/** Gradiyentli progress chizig'i (mini-pleer va ro'yxatlar uchun). */
@Composable
fun GradientProgress(fraction: Float, modifier: Modifier = Modifier, height: Dp = 3.dp) {
    val accent = LocalAccent.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawLine(Color(0x22FFFFFF), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, StrokeCap.Round)
        val x = size.width * fraction.coerceIn(0f, 1f)
        if (x > 0f) drawLine(Brush.horizontalGradient(listOf(accent.primary, accent.secondary)), Offset(0f, size.height / 2), Offset(x, size.height / 2), size.height, StrokeCap.Round)
    }
}

@Composable
fun SmallTextButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = LocalAccent.current.primary, style = MaterialTheme.typography.labelLarge) }
}

fun Track.artistOr(s: AppStrings): String = artist.ifBlank { s.unknownArtist }
fun Track.albumOr(s: AppStrings): String = album.ifBlank { s.unknownAlbum }
