package uz.dinov.auralis.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uz.dinov.auralis.domain.SortField
import uz.dinov.auralis.domain.SortSpec

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "auralis_settings")

data class AppSettings(
    val loaded: Boolean = false,
    val language: String = "uz",
    val onboardingDone: Boolean = false,
    val amoled: Boolean = false,
    val visualizerEnabled: Boolean = true,
    /** 0 = o'chiq, 1 = past, 2 = to'liq */
    val animationLevel: Int = 2,
    val minDurationSec: Int = 30,
    val skipSystemSounds: Boolean = true,
    val showDuplicates: Boolean = false,
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val safTrees: Set<String> = emptySet(),
    val pauseOnDisconnect: Boolean = true,
    val restorePlayback: Boolean = true,
    val replayGain: Boolean = false,
    val sleepFade: Boolean = true,
    val playbackSpeed: Float = 1f,
    val eqEnabled: Boolean = false,
    val eqPreset: String = "balanced",
    /** Qurilma polosalari soniga mos millibel qiymatlari, vergul bilan. */
    val eqCustomLevels: String = "",
    val customPresets: String = "",
    val bassStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val balance: Float = 0f,
    val librarySort: SortSpec = SortSpec(),
    val libraryGrid: Boolean = false,
    val queueIndex: Int = 0,
    val queuePositionMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
)

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private val store get() = context.settingsStore

    private object K {
        val language = stringPreferencesKey("language")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val amoled = booleanPreferencesKey("amoled")
        val visualizer = booleanPreferencesKey("visualizer")
        val animation = intPreferencesKey("animation_level")
        val minDuration = intPreferencesKey("min_duration_sec")
        val skipSystem = booleanPreferencesKey("skip_system_sounds")
        val showDup = booleanPreferencesKey("show_duplicates")
        val included = stringSetPreferencesKey("included_folders")
        val excluded = stringSetPreferencesKey("excluded_folders")
        val saf = stringSetPreferencesKey("saf_trees")
        val pauseDisconnect = booleanPreferencesKey("pause_on_disconnect")
        val restore = booleanPreferencesKey("restore_playback")
        val replayGain = booleanPreferencesKey("replay_gain")
        val sleepFade = booleanPreferencesKey("sleep_fade")
        val speed = floatPreferencesKey("playback_speed")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqPreset = stringPreferencesKey("eq_preset")
        val eqCustom = stringPreferencesKey("eq_custom_levels")
        val customPresets = stringPreferencesKey("eq_user_presets")
        val bass = intPreferencesKey("bass_strength")
        val virt = intPreferencesKey("virtualizer_strength")
        val balance = floatPreferencesKey("balance")
        val sort = stringPreferencesKey("library_sort")
        val grid = booleanPreferencesKey("library_grid")
        val qIndex = intPreferencesKey("queue_index")
        val qPos = longPreferencesKey("queue_position")
        val shuffle = booleanPreferencesKey("shuffle")
        val repeat = intPreferencesKey("repeat_mode")
    }

    val settings: StateFlow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            loaded = true,
            language = p[K.language] ?: d.language,
            onboardingDone = p[K.onboarding] ?: d.onboardingDone,
            amoled = p[K.amoled] ?: d.amoled,
            visualizerEnabled = p[K.visualizer] ?: d.visualizerEnabled,
            animationLevel = p[K.animation] ?: d.animationLevel,
            minDurationSec = p[K.minDuration] ?: d.minDurationSec,
            skipSystemSounds = p[K.skipSystem] ?: d.skipSystemSounds,
            showDuplicates = p[K.showDup] ?: d.showDuplicates,
            includedFolders = p[K.included] ?: d.includedFolders,
            excludedFolders = p[K.excluded] ?: d.excludedFolders,
            safTrees = p[K.saf] ?: d.safTrees,
            pauseOnDisconnect = p[K.pauseDisconnect] ?: d.pauseOnDisconnect,
            restorePlayback = p[K.restore] ?: d.restorePlayback,
            replayGain = p[K.replayGain] ?: d.replayGain,
            sleepFade = p[K.sleepFade] ?: d.sleepFade,
            playbackSpeed = p[K.speed] ?: d.playbackSpeed,
            eqEnabled = p[K.eqEnabled] ?: d.eqEnabled,
            eqPreset = p[K.eqPreset] ?: d.eqPreset,
            eqCustomLevels = p[K.eqCustom] ?: d.eqCustomLevels,
            customPresets = p[K.customPresets] ?: d.customPresets,
            bassStrength = p[K.bass] ?: d.bassStrength,
            virtualizerStrength = p[K.virt] ?: d.virtualizerStrength,
            balance = p[K.balance] ?: d.balance,
            librarySort = parseSort(p[K.sort]),
            libraryGrid = p[K.grid] ?: d.libraryGrid,
            queueIndex = p[K.qIndex] ?: d.queueIndex,
            queuePositionMs = p[K.qPos] ?: d.queuePositionMs,
            shuffle = p[K.shuffle] ?: d.shuffle,
            repeatMode = p[K.repeat] ?: d.repeatMode,
        )
    }.stateIn(scope, SharingStarted.Eagerly, AppSettings())

    suspend fun awaitLoaded(): AppSettings = settings.first { it.loaded }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) { store.edit { it[key] = value } }

    suspend fun setLanguage(v: String) = set(K.language, v)
    suspend fun setOnboardingDone(v: Boolean) = set(K.onboarding, v)
    suspend fun setAmoled(v: Boolean) = set(K.amoled, v)
    suspend fun setVisualizer(v: Boolean) = set(K.visualizer, v)
    suspend fun setAnimationLevel(v: Int) = set(K.animation, v.coerceIn(0, 2))
    suspend fun setMinDuration(v: Int) = set(K.minDuration, v.coerceIn(0, 600))
    suspend fun setSkipSystemSounds(v: Boolean) = set(K.skipSystem, v)
    suspend fun setShowDuplicates(v: Boolean) = set(K.showDup, v)
    suspend fun setIncludedFolders(v: Set<String>) = set(K.included, v)
    suspend fun setExcludedFolders(v: Set<String>) = set(K.excluded, v)
    suspend fun setSafTrees(v: Set<String>) = set(K.saf, v)
    suspend fun setPauseOnDisconnect(v: Boolean) = set(K.pauseDisconnect, v)
    suspend fun setRestorePlayback(v: Boolean) = set(K.restore, v)
    suspend fun setReplayGain(v: Boolean) = set(K.replayGain, v)
    suspend fun setSleepFade(v: Boolean) = set(K.sleepFade, v)
    suspend fun setPlaybackSpeed(v: Float) = set(K.speed, v.coerceIn(0.5f, 2f))
    suspend fun setEqEnabled(v: Boolean) = set(K.eqEnabled, v)
    suspend fun setEqPreset(name: String, levels: String) = store.edit { it[K.eqPreset] = name; it[K.eqCustom] = levels }
    suspend fun setCustomPresets(v: String) = set(K.customPresets, v)
    suspend fun setBass(v: Int) = set(K.bass, v.coerceIn(0, 1000))
    suspend fun setVirtualizer(v: Int) = set(K.virt, v.coerceIn(0, 1000))
    suspend fun setBalance(v: Float) = set(K.balance, v.coerceIn(-1f, 1f))
    suspend fun setLibrarySort(v: SortSpec) = set(K.sort, "${v.field.name}:${if (v.ascending) 1 else 0}")
    suspend fun setLibraryGrid(v: Boolean) = set(K.grid, v)
    suspend fun setQueueState(index: Int, positionMs: Long, shuffle: Boolean, repeat: Int) = store.edit {
        it[K.qIndex] = index; it[K.qPos] = positionMs; it[K.shuffle] = shuffle; it[K.repeat] = repeat
    }
    suspend fun resetEffects() = store.edit {
        it[K.eqEnabled] = false; it[K.eqPreset] = "balanced"; it[K.eqCustom] = ""
        it[K.bass] = 0; it[K.virt] = 0; it[K.balance] = 0f
    }

    companion object {
        fun parseSort(raw: String?): SortSpec {
            if (raw.isNullOrBlank()) return SortSpec()
            val f = runCatching { SortField.valueOf(raw.substringBefore(':')) }.getOrDefault(SortField.TITLE)
            return SortSpec(f, raw.substringAfter(':', "1") != "0")
        }
    }
}
