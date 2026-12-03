package uz.dinov.auralis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.R
import uz.dinov.auralis.playback.EqPresets
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val info by container.effects.info.collectAsStateWithLifecycle()
    val accent = LocalAccent.current
    val levels = remember { mutableStateListOf<Int>() }
    LaunchedEffect(info.bandCount, settings.eqPreset, settings.eqCustomLevels) {
        levels.clear(); levels.addAll(container.effects.currentLevels(settings, info))
    }
    var bass by remember { mutableFloatStateOf(settings.bassStrength.toFloat()) }
    var virt by remember { mutableFloatStateOf(settings.virtualizerStrength.toFloat()) }
    var bal by remember { mutableFloatStateOf(settings.balance) }
    var saving by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    val userPresets = remember(settings.customPresets) { EqPresets.decodeUser(settings.customPresets) }
    val isCustom = settings.eqCustomLevels.isNotBlank()

    fun live(newLevels: List<Int>) = container.effects.apply(settings.copy(eqEnabled = true, eqPreset = "custom", eqCustomLevels = EqPresets.encode(newLevels)))
    fun persistLevels() = scope.launch {
        if (!settings.eqEnabled) container.settings.setEqEnabled(true)
        container.settings.setEqPreset("custom", EqPresets.encode(levels.toList()))
    }

    AuroraBackground(strength = 1.1f) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            TopBar(s.audioExperience, onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                // Hero
                Box(
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(accent.secondary.copy(alpha = 0.55f), Color(0xFF1A1440), accent.primary.copy(alpha = 0.35f)))),
                ) {
                    Image(painterResource(R.drawable.auralis_logo_small), null, Modifier.align(Alignment.CenterEnd).padding(14.dp).size(118.dp).clip(RoundedCornerShape(22.dp)))
                    Column(Modifier.align(Alignment.CenterStart).padding(20.dp).fillMaxWidth(0.62f)) {
                        Text(s.eqHeroTitle.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(s.audioExperience, style = MaterialTheme.typography.headlineSmall)
                        Text(s.eqHeroBody, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.equalizer, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(s.eqEnabled, style = MaterialTheme.typography.labelLarge, color = Aur.TextSecondary)
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.eqEnabled, onCheckedChange = { v -> scope.launch { container.settings.setEqEnabled(v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = accent.primary, checkedThumbColor = Aur.TextPrimary, uncheckedTrackColor = Color(0x22FFFFFF)),
                    )
                }

                if (!info.eqSupported) {
                    Text(s.eqUnsupported, style = MaterialTheme.typography.bodyMedium, color = Aur.Magenta, modifier = Modifier.padding(20.dp))
                } else {
                    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.height(210.dp).padding(end = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Text("+${info.maxMb / 100}", style = MaterialTheme.typography.labelSmall, color = Aur.TextTertiary)
                                Text("0 dB", style = MaterialTheme.typography.labelSmall, color = Aur.TextTertiary)
                                Text("${info.minMb / 100}", style = MaterialTheme.typography.labelSmall, color = Aur.TextTertiary)
                            }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                                levels.forEachIndexed { band, mb ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        VerticalBandSlider(
                                            value = mb, min = info.minMb, max = info.maxMb, enabled = settings.eqEnabled,
                                            onChange = { v -> levels[band] = v; live(levels.toList()) },
                                            onFinished = { persistLevels() },
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(freqLabel(info.centerFreqsHz.getOrElse(band) { 0 }), style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                SectionHeader(s.soundMode)
                FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EqPresets.names.forEach { key ->
                        PillChip(s.presetLabel(key), !isCustom && settings.eqPreset == key, {
                            scope.launch { if (!settings.eqEnabled) container.settings.setEqEnabled(true); container.settings.setEqPreset(key, "") }
                        })
                    }
                    userPresets.forEach { (name, lv) ->
                        PillChip(name, isCustom && settings.eqCustomLevels == EqPresets.encode(lv), {
                            scope.launch { if (!settings.eqEnabled) container.settings.setEqEnabled(true); container.settings.setEqPreset("custom", EqPresets.encode(lv)) }
                        })
                    }
                    if (isCustom && userPresets.values.none { EqPresets.encode(it) == settings.eqCustomLevels }) PillChip(s.custom, true, {})
                }
                Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(s.savePreset, { saving = true }, icon = Icons.Rounded.Save)
                    if (userPresets.isNotEmpty()) GhostButton(s.delete, {
                        val current = userPresets.entries.firstOrNull { EqPresets.encode(it.value) == settings.eqCustomLevels }?.key
                        if (current != null) scope.launch { container.settings.setCustomPresets(EqPresets.encodeUser(userPresets - current)) }
                    }, icon = Icons.Rounded.Delete)
                }

                GlassCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    EffectSlider(s.bassBoost, bass, info.bassSupported, settings.eqEnabled, "${(bass / 10).roundToInt()}%",
                        onChange = { bass = it; container.effects.apply(settings.copy(bassStrength = it.roundToInt())) },
                        onDone = { scope.launch { container.settings.setBass(bass.roundToInt()) } })
                    Spacer(Modifier.height(10.dp))
                    EffectSlider(s.virtualizer, virt, info.virtualizerSupported, settings.eqEnabled, "${(virt / 10).roundToInt()}%",
                        onChange = { virt = it; container.effects.apply(settings.copy(virtualizerStrength = it.roundToInt())) },
                        onDone = { scope.launch { container.settings.setVirtualizer(virt.roundToInt()) } })
                    Spacer(Modifier.height(10.dp))
                    Text(s.balance, style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.left, style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                        Slider(
                            value = bal, onValueChange = { bal = (it * 20).roundToInt() / 20f; container.effects.apply(settings.copy(balance = bal)) },
                            onValueChangeFinished = { scope.launch { container.settings.setBalance(bal) } },
                            valueRange = -1f..1f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = accent.primary, activeTrackColor = accent.secondary, inactiveTrackColor = accent.secondary.copy(alpha = 0.25f)),
                        )
                        Text(s.right, style = MaterialTheme.typography.labelSmall, color = Aur.TextSecondary)
                    }
                }
                SettingRow(s.sleepTimer, { showTimer = true }, icon = Icons.Rounded.Bedtime)
                SettingRow(s.resetEffects, {
                    bass = 0f; virt = 0f; bal = 0f
                    scope.launch { container.settings.resetEffects() }
                }, icon = Icons.Rounded.RestartAlt)
                Text(s.eqNote, style = MaterialTheme.typography.bodySmall, color = Aur.TextTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), textAlign = TextAlign.Start)
            }
        }
    }
    if (saving) TextInputDialog(s.savePreset, s.presetName, "", onDismiss = { saving = false }) { name ->
        saving = false
        scope.launch {
            val lv = levels.toList()
            container.settings.setCustomPresets(EqPresets.encodeUser(userPresets + (name to lv)))
            container.settings.setEqPreset("custom", EqPresets.encode(lv))
        }
    }
    if (showTimer) SleepTimerSheet(onDismiss = { showTimer = false })
}

private fun freqLabel(hz: Int): String = when {
    hz >= 1000 -> { val k = hz / 1000f; if (k >= 10 || k % 1f == 0f) "${k.roundToInt()}K" else String.format(java.util.Locale.ROOT, "%.1fK", k) }
    else -> hz.toString()
}

@Composable
private fun EffectSlider(title: String, value: Float, supported: Boolean, enabled: Boolean, label: String, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val s = LocalStrings.current
    val accent = LocalAccent.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(if (supported) label else s.notSupported, style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary)
    }
    Slider(
        value = value, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = 0f..1000f, enabled = supported && enabled,
        colors = SliderDefaults.colors(thumbColor = accent.primary, activeTrackColor = accent.primary, inactiveTrackColor = Color(0x22FFFFFF)),
    )
}

/** Vertikal polosa slayderi (haqiqiy Equalizer polosasini boshqaradi). */
@Composable
private fun VerticalBandSlider(value: Int, min: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit, onFinished: () -> Unit) {
    val accent = LocalAccent.current
    fun valueAt(y: Float, h: Float): Int {
        val f = 1f - (y / h.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val raw = min + f * (max - min)
        return ((raw / 50f).roundToInt() * 50).coerceIn(min, max)
    }
    Canvas(
        Modifier.width(34.dp).height(210.dp)
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { o -> onChange(valueAt(o.y, size.height.toFloat())) },
                    onDragEnd = onFinished,
                    onDragCancel = onFinished,
                ) { change, _ -> change.consume(); onChange(valueAt(change.position.y, size.height.toFloat())) }
            },
    ) {
        val cx = size.width / 2
        val trackW = 5.dp.toPx()
        drawLine(Color(0x22FFFFFF), Offset(cx, 0f), Offset(cx, size.height), trackW, StrokeCap.Round)
        val frac = (value - min).toFloat() / (max - min).coerceAtLeast(1)
        val zeroFrac = (0 - min).toFloat() / (max - min).coerceAtLeast(1)
        val y = size.height * (1f - frac)
        val y0 = size.height * (1f - zeroFrac)
        val brush = Brush.verticalGradient(listOf(Aur.Magenta, accent.secondary, accent.primary), 0f, size.height)
        drawLine(brush, Offset(cx, y0), Offset(cx, y), trackW, StrokeCap.Round, alpha = if (enabled) 1f else 0.4f)
        drawCircle(Brush.radialGradient(listOf(accent.primary.copy(alpha = 0.5f), Color.Transparent), center = Offset(cx, y), radius = 18.dp.toPx()), 18.dp.toPx(), Offset(cx, y), alpha = if (enabled) 1f else 0.3f)
        drawCircle(Color.White, 8.dp.toPx(), Offset(cx, y), alpha = if (enabled) 1f else 0.5f)
        drawRoundRect(Color(0x10FFFFFF), Offset(cx - 10.dp.toPx(), y0 - 0.5.dp.toPx()), Size(20.dp.toPx(), 1.dp.toPx()), CornerRadius(1f))
    }
}
