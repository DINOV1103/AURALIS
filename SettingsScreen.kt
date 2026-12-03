package uz.dinov.auralis.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.dinov.auralis.BuildConfig
import uz.dinov.auralis.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val scan by container.library.scanState.collectAsStateWithLifecycle()
    val lib by librarySnapshot()
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    val folderPicker = rememberFolderPicker { container.library.requestRescan() }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch { container.message(if (container.backup.export(uri)) s.backupDone else s.backupFailed) }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val r = container.backup.import(uri)
            container.message(if (r != null) s.restoreDone(r.playlists, r.favorites, r.events) else s.restoreFailed)
        }
    }
    fun set(block: suspend () -> Unit) { scope.launch { block() } }

    AuroraBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = BottomContentPadding)) {
            TopBar(s.navSettings, onBack = null)

            Group(s.language, Icons.Rounded.Language) {
                FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allLanguages.forEach { l -> PillChip(l.langName, settings.language == l.langCode, { set { container.settings.setLanguage(l.langCode) } }) }
                }
            }
            Group(s.theme, Icons.Rounded.Palette) {
                FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip(s.themeObsidian, !settings.amoled, { set { container.settings.setAmoled(false) } })
                    PillChip(s.themeAmoled, settings.amoled, { set { container.settings.setAmoled(true) } })
                }
            }
            Group(s.visualization, Icons.Rounded.GraphicEq) {
                SettingSwitch(s.visualizerToggle, settings.visualizerEnabled, { v -> set { container.settings.setVisualizer(v) } }, subtitle = s.visualizerDesc)
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Animation, null, tint = LocalAccent.current.primary, modifier = Modifier.size(20.dp))
                    Text("  ${s.animationIntensity}", style = MaterialTheme.typography.titleSmall)
                }
                FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to s.animOff, 1 to s.animLow, 2 to s.animFull).forEach { (v, l) -> PillChip(l, settings.animationLevel == v, { set { container.settings.setAnimationLevel(v) } }) }
                }
                Spacer(Modifier.height(6.dp))
            }
            Group(s.scanSettings, Icons.Rounded.Refresh) {
                val last = if (scan.finishedAt > 0) " · " + SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(scan.finishedAt)) else ""
                SettingRow(
                    s.rescan, { container.library.requestRescan() },
                    subtitle = if (scan.running) (if (scan.total > 0) s.scanProgress(scan.processed, scan.total) else s.scanning) else s.lastScan(lib.tracks.size) + last,
                    icon = Icons.Rounded.Refresh,
                )
                Text(s.minDuration, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 30, 60, 120).forEach { v -> PillChip(s.seconds(v), settings.minDurationSec == v, { set { container.settings.setMinDuration(v); container.library.rescan() } }) }
                }
                SettingSwitch(s.skipSystemSounds, settings.skipSystemSounds, { v -> set { container.settings.setSkipSystemSounds(v); container.library.rescan() } })
                SettingSwitch(
                    s.showDuplicates, settings.showDuplicates, { v -> set { container.settings.setShowDuplicates(v) } },
                    subtitle = if (lib.duplicateCount > 0 && !settings.showDuplicates) s.duplicatesHidden(lib.duplicateCount) else null, icon = Icons.Rounded.ContentCopy,
                )
                SettingRow(
                    s.manageFolders, { nav.go(Routes.FOLDERS) },
                    subtitle = "${s.includedFolders}: ${settings.includedFolders.size.takeIf { it > 0 } ?: s.allFolders} · ${s.excludedFolders}: ${settings.excludedFolders.size}",
                    icon = Icons.Rounded.Folder,
                )
                SettingRow(s.addFolder, { folderPicker.launch(null) }, subtitle = "${s.safFolders}: ${settings.safTrees.size}", icon = Icons.Rounded.CreateNewFolder)
                SettingRow(s.permissionSettings, { openAppSettings(context) }, icon = Icons.Rounded.PrivacyTip)
            }
            Group(s.playback, Icons.Rounded.Headphones) {
                SettingSwitch(s.pauseOnDisconnect, settings.pauseOnDisconnect, { v -> set { container.settings.setPauseOnDisconnect(v) } }, icon = Icons.Rounded.Headphones)
                SettingSwitch(s.playbackRestore, settings.restorePlayback, { v -> set { container.settings.setRestorePlayback(v) } }, subtitle = s.restoreDesc, icon = Icons.Rounded.Restore)
                SettingSwitch(s.replayGain, settings.replayGain, { v -> set { container.settings.setReplayGain(v) } }, subtitle = s.replayGainDesc, icon = Icons.AutoMirrored.Rounded.VolumeUp)
                SettingRow(s.equalizerPrefs, { nav.go(Routes.EQUALIZER) }, icon = Icons.Rounded.GraphicEq)
                SettingSwitch(s.fadeOut, settings.sleepFade, { v -> set { container.settings.setSleepFade(v) } }, subtitle = s.sleepPrefs, icon = Icons.Rounded.Bedtime)
            }
            Group(s.audioQuality, Icons.Rounded.HighQuality) {
                Text(s.audioQualityDesc, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
            Group(s.data, Icons.Rounded.Backup) {
                SettingRow(s.statistics, { nav.go(Routes.STATS) }, icon = Icons.Rounded.Timer)
                SettingRow(s.backup, { backupLauncher.launch("auralis-backup-${SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())}.json") }, icon = Icons.Rounded.Backup)
                SettingRow(s.restore, { restoreLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }, icon = Icons.Rounded.SettingsBackupRestore)
                SettingRow(s.showHidden, { set { container.library.unhideAll(); container.message(s.hiddenRestored) } }, icon = Icons.Rounded.Visibility)
                SettingRow(s.clearHistory, { confirmClear = true }, icon = Icons.Rounded.DeleteSweep)
            }
            Group(s.about, Icons.Rounded.Info) {
                SettingRow(s.about, { nav.go(Routes.ABOUT) }, subtitle = "${s.version} ${BuildConfig.VERSION_NAME} · ${s.offlineBadge}", icon = Icons.Rounded.Info)
                SettingRow(s.privacyPolicy, { nav.go(Routes.PRIVACY) }, icon = Icons.Rounded.PrivacyTip)
            }
        }
    }
    if (confirmClear) ConfirmDialog(s.clearHistory, s.clearHistoryConfirm, s.delete, onDismiss = { confirmClear = false }, danger = true) {
        confirmClear = false
        scope.launch { container.stats.clear(); container.message(s.historyCleared) }
    }
}

@Composable
private fun Group(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Aur.TextSecondary, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().glass(RoundedCornerShape(22.dp), 0.05f).padding(vertical = 4.dp), content = content)
}

/** Papkalarni kiritish/chiqarish va SAF papkalarini boshqarish. O'zgarishdan keyin qayta skanerlanadi. */
@Composable
fun FoldersSettingsScreen() {
    val container = LocalContainer.current
    val s = LocalStrings.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val lib by librarySnapshot()
    val context = LocalContext.current
    val folderPicker = rememberFolderPicker { container.library.requestRescan() }
    val all = remember(lib.folders, settings.includedFolders, settings.excludedFolders) {
        (lib.folders.map { it.path } + settings.includedFolders + settings.excludedFolders).filter { !it.startsWith("primary") }.distinct().sorted()
    }
    fun update(path: String, mode: Int) = scope.launch {
        val inc = settings.includedFolders - path
        val exc = settings.excludedFolders - path
        container.settings.setIncludedFolders(if (mode == 1) inc + path else inc)
        container.settings.setExcludedFolders(if (mode == 2) exc + path else exc)
        container.library.rescan()
    }
    AuroraBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
            item { TopBar(s.manageFolders, onBack = { nav.popBackStack() }) }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    GhostButton(s.addFolder, { folderPicker.launch(null) }, icon = Icons.Rounded.CreateNewFolder)
                }
            }
            if (settings.safTrees.isNotEmpty()) {
                item { SectionHeader(s.safFolders) }
                items(settings.safTrees.toList(), key = { "saf$it" }) { uri ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Folder, null, tint = LocalAccent.current.primary)
                        Text(Uri.decode(Uri.parse(uri).lastPathSegment ?: uri), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = {
                            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            scope.launch { container.settings.setSafTrees(settings.safTrees - uri); container.library.rescan() }
                        }) { Icon(Icons.Rounded.Close, s.delete) }
                    }
                }
            }
            item { SectionHeader(s.folders) }
            items(all, key = { "f$it" }) { path ->
                val mode = when (path) { in settings.includedFolders -> 1; in settings.excludedFolders -> 2; else -> 0 }
                val count = lib.folders.firstOrNull { it.path == path }?.tracks?.size ?: 0
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(path, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(s.songsCount(count), style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillChip(s.folderNeutral, mode == 0, { update(path, 0) })
                        PillChip(s.folderInclude, mode == 1, { update(path, 1) })
                        PillChip(s.folderExclude, mode == 2, { update(path, 2) })
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen() {
    val s = LocalStrings.current
    val nav = LocalNav.current
    AuroraBackground {
        Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            TopBar(s.about, onBack = { nav.popBackStack() })
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.auralis_logo), contentDescription = "AURALIS", modifier = Modifier.size(240.dp).clip(RoundedCornerShape(34.dp)))
                Spacer(Modifier.height(16.dp))
                Text("${s.version} ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = Aur.TextSecondary)
                Spacer(Modifier.height(6.dp))
                PillChip(s.offlineBadge, true, {})
                Spacer(Modifier.height(18.dp))
                Text(s.aboutBody, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(s.licenses, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(s.fontsLicense, style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                    Text("AndroidX Media3 / ExoPlayer, Jetpack Compose, Room, DataStore, Glance, Coil — Apache License 2.0", style = MaterialTheme.typography.bodySmall, color = Aur.TextSecondary)
                }
                Spacer(Modifier.height(12.dp))
                GhostButton(s.privacyPolicy, { nav.go(Routes.PRIVACY) }, icon = Icons.Rounded.PrivacyTip)
            }
        }
    }
}

@Composable
fun PrivacyScreen() {
    val s = LocalStrings.current
    val nav = LocalNav.current
    AuroraBackground {
        Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            TopBar(s.privacyPolicy, onBack = { nav.popBackStack() })
            GlassCard(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(s.privacyBody, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
