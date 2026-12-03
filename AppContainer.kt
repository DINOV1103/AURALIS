package uz.dinov.auralis

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import uz.dinov.auralis.data.AuralisDatabase
import uz.dinov.auralis.data.BackupManager
import uz.dinov.auralis.data.LibraryRepository
import uz.dinov.auralis.data.LyricsRepository
import uz.dinov.auralis.data.PlaylistRepository
import uz.dinov.auralis.data.SettingsRepository
import uz.dinov.auralis.data.StatsRepository
import uz.dinov.auralis.playback.AudioEffectsController
import uz.dinov.auralis.playback.DspParams
import uz.dinov.auralis.playback.PlayerConnection
import uz.dinov.auralis.playback.SleepTimer

/** Qo'lda bog'liqlik konteyneri (DI kutubxonasiz — APK ixcham qoladi). */
class AppContainer(context: Context) {
    val app: Context = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: AuralisDatabase by lazy { AuralisDatabase.build(app) }
    val settings = SettingsRepository(app, appScope)
    val library by lazy { LibraryRepository(app, db, settings, appScope) }
    val playlists by lazy { PlaylistRepository(app, db, library.snapshot, appScope) }
    val stats by lazy { StatsRepository(db, appScope) }
    val lyrics by lazy { LyricsRepository(app, db) }
    val backup by lazy { BackupManager(app, db) }
    val effects by lazy { AudioEffectsController(app) }
    val sleepTimer by lazy { SleepTimer(appScope) }
    val player by lazy { PlayerConnection(app, appScope, db, settings) }

    /** UI uchun qisqa xabarlar (Snackbar). */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    fun message(text: String) { messages.tryEmit(text) }

    fun start() {
        // Effekt sozlamalari o'zgarganda darhol haqiqiy audio effektlarga qo'llanadi
        appScope.launch {
            settings.settings.distinctUntilChanged { a, b ->
                a.eqEnabled == b.eqEnabled && a.eqPreset == b.eqPreset && a.eqCustomLevels == b.eqCustomLevels &&
                    a.bassStrength == b.bassStrength && a.virtualizerStrength == b.virtualizerStrength && a.balance == b.balance &&
                    a.loaded == b.loaded
            }.collect { if (it.loaded) effects.apply(it) }
        }
        appScope.launch {
            settings.settings.collect { DspParams.analysisEnabled = it.visualizerEnabled && it.animationLevel > 0 }
        }
    }
}
