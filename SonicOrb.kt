package uz.dinov.auralis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import uz.dinov.auralis.data.Track
import uz.dinov.auralis.playback.SpectrumBus
import kotlin.math.cos
import kotlin.math.sin

/**
 * AURALIS SONIC ORB — Now Playing markazi.
 *  - Aylana spektr: SpectrumBus'dan kelgan HAQIQIY FFT polosalari (ijro etilayotgan PCM'dan). Ma'lumot bo'lmasa chizilmaydi.
 *  - Bass energiyasi aurora porlashini va halqani proporsional kattalashtiradi.
 *  - Vinil va muqova ijro paytida sekin aylanadi; pauzada aylanish to'xtaydi, spektr tabiiy so'nadi va
 *    so'ngach chizish butunlay to'xtaydi. Ekran ko'rinmasa (fon/qulf) kadr sikli to'xtaydi.
 */
@Composable
fun SonicOrb(track: Track?, isPlaying: Boolean, reactive: Boolean, animationLevel: Int, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val bands = remember { FloatArray(SpectrumBus.BANDS) }
    val smooth = remember { FloatArray(SpectrumBus.BANDS) }
    var frame by remember { mutableIntStateOf(0) }
    var bass by remember { mutableFloatStateOf(0f) }
    var angle by remember { mutableFloatStateOf(0f) }
    val rotate = animationLevel > 0
    val amp = if (animationLevel >= 2) 1f else 0.6f

    LaunchedEffect(isPlaying, reactive, animationLevel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val useSpectrum = reactive && animationLevel > 0
            if (useSpectrum) SpectrumBus.acquire()
            try {
                var last = 0L
                while (true) {
                    var settled = false
                    withFrameNanos { now ->
                        val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                        last = now
                        if (isPlaying && rotate) angle = (angle + dt * (if (animationLevel >= 2) 16f else 8f)) % 360f
                        val got = if (useSpectrum && isPlaying) SpectrumBus.read(bands) else null
                        var maxV = 0f
                        for (i in smooth.indices) {
                            val target = if (got != null) bands[i] * amp else 0f
                            val k = if (target > smooth[i]) 0.55f else 0.12f // tez ko'tarilish, sekin so'nish
                            smooth[i] += (target - smooth[i]) * k
                            if (smooth[i] > maxV) maxV = smooth[i]
                        }
                        val bTarget = (got ?: 0f) * amp
                        bass += (bTarget - bass) * (if (bTarget > bass) 0.5f else 0.1f)
                        frame++
                        settled = !isPlaying && maxV < 0.005f && bass < 0.005f
                    }
                    if (settled) { smooth.fill(0f); bass = 0f; frame++; break }
                }
            } finally {
                if (useSpectrum) SpectrumBus.release()
            }
        }
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Canvas(Modifier.fillMaxSize()) {
            frame // kadr hisoblagichini o'qish — faqat chizish bosqichi qayta ishlaydi (recomposition yo'q)
            val c = center
            val r = size.minDimension / 2f
            val vinylR = r * 0.66f
            val pulse = 1f + bass * 0.10f

            // 1) Aurora porlashi (bass bilan)
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.secondary.copy(alpha = 0.55f + bass * 0.3f), accent.primary.copy(alpha = 0.18f), Color.Transparent),
                    center = c, radius = r * 1.02f * pulse,
                ),
                radius = r * 1.02f * pulse, center = c,
            )

            // 2) Haqiqiy aylana spektr (64 polosa, simmetrik 128 chiziq)
            val n = SpectrumBus.BANDS
            val inner = vinylR * 1.07f
            val maxLen = r * 0.30f
            val sw = (2f * Math.PI.toFloat() * inner / (n * 2)) * 0.42f
            val spectrumBrush = Brush.sweepGradient(listOf(accent.primary, Aur.Blue, accent.secondary, Aur.Magenta, accent.secondary, Aur.Blue, accent.primary), c)
            for (i in 0 until n * 2) {
                val bi = if (i < n) i else (n * 2 - 1 - i)
                val v = smooth[bi]
                if (v < 0.01f) continue
                val a = (i.toFloat() / (n * 2)) * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f
                val len = maxLen * v
                val ca = cos(a); val sa = sin(a)
                drawLine(spectrumBrush, Offset(c.x + ca * inner, c.y + sa * inner), Offset(c.x + ca * (inner + len), c.y + sa * (inner + len)), sw, StrokeCap.Round, alpha = 0.55f + 0.45f * v)
            }

            // 3) Metall halqalar (sekin aylanadi)
            rotate(angle * 0.6f, c) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color(0x66FFFFFF), Color(0x10FFFFFF), accent.primary.copy(alpha = 0.6f), Color(0x10FFFFFF), Color(0x66FFFFFF)), c),
                    radius = vinylR * 1.03f * pulse, center = c, style = Stroke(1.6.dp.toPx()),
                )
            }
            rotate(-angle * 0.4f, c) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color(0x14FFFFFF), accent.secondary.copy(alpha = 0.55f), Color(0x14FFFFFF), Color(0x40FFFFFF), Color(0x14FFFFFF)), c),
                    radius = r * 0.97f, center = c, style = Stroke(1.dp.toPx()),
                )
            }

            // 4) Vinil disk va ariqchalar
            drawCircle(Color(0xFF07090F), vinylR, c)
            var g = vinylR * 0.98f
            while (g > vinylR * 0.64f) { drawCircle(Color(0x0DFFFFFF), g, c, style = Stroke(0.7.dp.toPx())); g -= vinylR * 0.035f }
            rotate(angle, c) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color.Transparent, Color(0x22FFFFFF), Color.Transparent, Color.Transparent, Color(0x18FFFFFF), Color.Transparent), c),
                    vinylR, c,
                )
            }
            drawCircle(Brush.sweepGradient(listOf(accent.primary, accent.secondary, Aur.Magenta, accent.primary), c), vinylR, c, style = Stroke(1.2.dp.toPx()), alpha = 0.7f)
        }
        // 5) Muqova (tanib bo'ladigan holda), vinil bilan birga aylanadi
        ArtworkImage(
            track,
            Modifier.size(side * 0.66f * 0.60f).graphicsLayer { rotationZ = angle },
            shape = CircleShape, sizeHint = 360.dp,
        )
        // 6) Markaziy o'q
        Canvas(Modifier.size(14.dp)) {
            drawCircle(Color(0xFF07090F))
            drawCircle(Color(0x88FFFFFF), radius = size.minDimension / 4f)
        }
    }
}
