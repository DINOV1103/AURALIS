package uz.dinov.auralis.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.R
import uz.dinov.auralis.data.LibraryRepository
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun OnboardingScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { 3 })
    var denied by remember { mutableStateOf(false) }

    val startScan: () -> Unit = {
        scope.launch { pager.animateScrollToPage(2) }
        container.library.requestRescan()
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { container.library.startObserving(); startScan() } else denied = true
    }
    val folderPicker = rememberFolderPicker { startScan() }

    AuroraBackground(strength = 1.2f) {
        HorizontalPager(state = pager, userScrollEnabled = false, modifier = Modifier.fillMaxSize()) { page ->
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (page) {
                    0 -> {
                        Spacer(Modifier.weight(0.6f))
                        Image(painterResource(R.drawable.auralis_logo), contentDescription = "AURALIS", modifier = Modifier.size(260.dp).clip(RoundedCornerShape(36.dp)))
                        Spacer(Modifier.height(18.dp))
                        Text("More Than Music. Feel Every Beat.", style = MaterialTheme.typography.titleMedium, color = Aur.TextSecondary, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(26.dp))
                        AnimatedWaveform(Modifier.fillMaxWidth().height(70.dp))
                        Spacer(Modifier.weight(0.4f))
                        Text(s.obWelcomeTitle, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text(s.obWelcomeBody, style = MaterialTheme.typography.bodyLarge, color = Aur.TextSecondary, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(26.dp))
                        GradientButton(s.obStart, onClick = {
                            if (LibraryRepository.hasAudioPermission(context)) startScan() else scope.launch { pager.animateScrollToPage(1) }
                        }, modifier = Modifier.fillMaxWidth())
                    }
                    1 -> {
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier.size(120.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Aur.Violet.copy(alpha = 0.5f), Color.Transparent))),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Headphones, null, tint = Aur.Cyan, modifier = Modifier.size(56.dp)) }
                        Spacer(Modifier.height(24.dp))
                        Text(s.obPermTitle, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(12.dp))
                        Text(s.obPermBody, style = MaterialTheme.typography.bodyLarge, color = Aur.TextSecondary, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(18.dp))
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, null, tint = Aur.Cyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(s.obPrivacyNote, style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary)
                            }
                        }
                        if (denied) {
                            Spacer(Modifier.height(14.dp))
                            Text(s.obPermDenied, style = MaterialTheme.typography.bodyMedium, color = Aur.Magenta, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.weight(1f))
                        GradientButton(s.obPermButton, onClick = { permLauncher.launch(LibraryRepository.audioPermission()) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostButton(s.chooseFolder, onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f), icon = Icons.Rounded.FolderOpen)
                            if (denied) GhostButton(s.openSettings, onClick = { openAppSettings(context) }, modifier = Modifier.weight(1f), icon = Icons.Rounded.Settings)
                        }
                    }
                    else -> ScanPage()
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ScanPage() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scan by container.library.scanState.collectAsStateWithLifecycle()
    val lib by librarySnapshot()
    val folderPicker = rememberFolderPicker { container.library.requestRescan() }
    val count = if (scan.running) scan.found else lib.tracks.size
    val animated by animateFloatAsState(count.toFloat(), tween(600), label = "count")
    val finish: () -> Unit = { scope.launch { container.settings.setOnboardingDone(true) } }

    Spacer(Modifier.height(40.dp))
    Text(s.obScanTitle, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    Text(s.obScanBody, style = MaterialTheme.typography.bodyMedium, color = Aur.TextSecondary, textAlign = TextAlign.Center)
    val empty = !scan.running && lib.loaded && lib.tracks.isEmpty() && scan.finishedAt > 0
    Spacer(Modifier.weight(1f))
    if (!empty) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
            ScanRing(progress = if (scan.total > 0) scan.processed.toFloat() / scan.total else if (scan.running) 0f else 1f, running = scan.running, modifier = Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(animated.toInt().toString(), style = MaterialTheme.typography.displayLarge)
                Text(s.songs, style = MaterialTheme.typography.titleSmall, color = Aur.TextSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (scan.running && scan.total > 0) s.scanProgress(scan.processed, scan.total) else if (scan.running) s.scanning else s.songsFound(lib.tracks.size),
            style = MaterialTheme.typography.titleMedium, color = Aur.TextSecondary,
        )
    } else {
        EmptyState(Icons.Rounded.LibraryMusic, s.emptyLibraryTitle, s.emptyLibraryBody) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(s.rescan, { container.library.requestRescan() }, icon = Icons.Rounded.Refresh)
                GhostButton(s.chooseFolder, { folderPicker.launch(null) }, icon = Icons.Rounded.FolderOpen)
            }
            Spacer(Modifier.height(10.dp))
            GhostButton(s.permissionSettings, { openAppSettings(context) }, icon = Icons.Rounded.Settings)
        }
    }
    Spacer(Modifier.weight(1f))
    GradientButton(
        if (!scan.running && lib.tracks.isNotEmpty()) s.obContinue else s.skip,
        onClick = finish, modifier = Modifier.fillMaxWidth(),
        icon = if (!scan.running && lib.tracks.isNotEmpty()) Icons.Rounded.CheckCircle else null,
        enabled = !scan.running || scan.total > 0,
    )
    // Skanerlash tugagach va qo'shiq topilsa — avtomatik kutubxonaga o'tish
    LaunchedEffect(scan.running, scan.finishedAt) {
        if (!scan.running && scan.finishedAt > 0 && scan.found > 0) {
            kotlinx.coroutines.delay(1400)
            container.settings.setOnboardingDone(true)
        }
    }
}

@Composable
private fun ScanRing(progress: Float, running: Boolean, modifier: Modifier) {
    val accent = LocalAccent.current
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "ring")
    val t = rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "a")
    Canvas(modifier) {
        val stroke = 10.dp.toPx()
        val r = size.minDimension / 2 - stroke
        drawCircle(Color(0x1AFFFFFF), r, style = Stroke(stroke))
        val brush = Brush.sweepGradient(listOf(accent.primary, Aur.Blue, accent.secondary, Aur.Magenta, accent.primary))
        drawArc(brush, -90f, 360f * p, false, topLeft = Offset(center.x - r, center.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        if (running) drawArc(accent.primary.copy(alpha = 0.5f), angle, 40f, false, topLeft = Offset(center.x - r - stroke * 1.6f, center.y - r - stroke * 1.6f), size = androidx.compose.ui.geometry.Size((r + stroke * 1.6f) * 2, (r + stroke * 1.6f) * 2), style = Stroke(stroke / 3, cap = StrokeCap.Round))
    }
}

/** Dekorativ brend to'lqini (onboarding) — audio tahlil sifatida ko'rsatilmaydi. */
@Composable
fun AnimatedWaveform(modifier: Modifier) {
    val accent = LocalAccent.current
    val animate = LocalThemeFlags.current.animations
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "ph")
    Canvas(modifier) {
        val ph = if (animate) phase else 0f
        val brush = Brush.horizontalGradient(listOf(accent.primary, Aur.Blue, accent.secondary, Aur.Magenta))
        for (layer in 0 until 3) {
            val path = Path()
            val amp = size.height * (0.32f - layer * 0.08f)
            val freq = 2.2f + layer * 0.9f
            for (x in 0..size.width.toInt() step 4) {
                val nx = x / size.width
                val env = sin(nx * PI).toFloat()
                val y = size.height / 2 + amp * env * sin(nx * freq * 2 * PI.toFloat() + ph * (1 + layer * 0.4f))
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            drawPath(path, brush, alpha = 0.9f - layer * 0.25f, style = Stroke(width = (3 - layer).dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** SAF papka tanlash: doimiy o'qish ruxsati olinadi va sozlamalarga yoziladi. */
@Composable
fun rememberFolderPicker(onAdded: () -> Unit): androidx.activity.result.ActivityResultLauncher<Uri?> {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                val cur = container.settings.settings.value.safTrees
                container.settings.setSafTrees(cur + uri.toString())
                onAdded()
            }
        }
    }
}

fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
