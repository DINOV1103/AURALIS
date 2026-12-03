package uz.dinov.auralis.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.dinov.auralis.domain.LibrarySnapshot

data class ScanState(
    val running: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0,
    val found: Int = 0,
    val finishedAt: Long = 0,
    val added: Int = 0,
    val removed: Int = 0,
    val error: String? = null,
)

class LibraryRepository(
    private val context: Context,
    private val db: AuralisDatabase,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val scanner = MediaScanner(context)
    private val _scan = MutableStateFlow(ScanState())
    val scanState: StateFlow<ScanState> = _scan.asStateFlow()
    private val mutex = Mutex()

    val snapshot: StateFlow<LibrarySnapshot> = combine(
        db.tracks().observeAll(),
        db.hidden().observe(),
        settings.settings.map { it.showDuplicates }.distinctUntilChanged(),
    ) { all, hidden, showDup ->
        LibrarySnapshot.build(all, hidden.mapTo(HashSet()) { it.trackId }, showDup)
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, LibrarySnapshot())

    val favoriteIds: StateFlow<Set<Long>> = db.favorites().observe()
        .map { list -> list.mapTo(LinkedHashSet()) { it.trackId } }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    fun hasAudioPermission(): Boolean = hasAudioPermission(context)

    /** Qayta skanerlash: faqat o'zgargan yozuvlar yangilanadi, yo'qolgan fayllar o'chiriladi. */
    suspend fun rescan(): ScanState = mutex.withLock {
        val s = settings.awaitLoaded()
        _scan.value = ScanState(running = true)
        try {
            val previousList = db.tracks().getAll()
            val previous = previousList.associateBy { it.uri }
            val options = MediaScanner.Options(
                minDurationMs = s.minDurationSec * 1000L,
                skipSystemSounds = s.skipSystemSounds,
                includedFolders = s.includedFolders,
                excludedFolders = s.excludedFolders,
                safTrees = s.safTrees.toList(),
            )
            val scanned = if (hasAudioPermission() || s.safTrees.isNotEmpty()) {
                scanner.scan(options, previous) { p -> _scan.value = _scan.value.copy(processed = p.processed, total = p.total, found = p.found) }
            } else emptyList()
            val newIds = scanned.mapTo(HashSet()) { it.id }
            val oldById = previousList.associateBy { it.id }
            val toDelete = previousList.filter { it.id !in newIds }.map { it.id }
            val toUpsert = scanned.filter { oldById[it.id] != it }
            db.withTransaction {
                toDelete.chunked(500).forEach { db.tracks().deleteIds(it) }
                toUpsert.chunked(300).forEach { db.tracks().upsertAll(it) }
            }
            val added = scanned.count { it.id !in oldById }
            val result = ScanState(
                running = false, processed = _scan.value.total, total = _scan.value.total,
                found = scanned.count { !it.isDuplicate }, finishedAt = System.currentTimeMillis(),
                added = added, removed = toDelete.size,
            )
            _scan.value = result
            result
        } catch (e: Exception) {
            Log.e("AuralisLibrary", "Skanerlash xatosi", e)
            val r = _scan.value.copy(running = false, error = e.message ?: e.javaClass.simpleName, finishedAt = System.currentTimeMillis())
            _scan.value = r
            r
        }
    }

    fun requestRescan(): Job = scope.launch { rescan() }

    // ---- MediaStore o'zgarishlarini kuzatish (yangi yuklangan / o'chirilgan fayllar) ----
    private var observer: ContentObserver? = null
    private var pending: Job? = null

    fun startObserving() {
        if (observer != null || !hasAudioPermission()) return
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                pending?.cancel()
                pending = scope.launch { delay(2500); rescan() }
            }
        }
        val uri = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        try {
            context.contentResolver.registerContentObserver(uri, true, obs)
            observer = obs
        } catch (e: SecurityException) {
            Log.w("AuralisLibrary", "Kuzatuvchini ulab bo'lmadi", e)
        }
    }

    suspend fun toggleFavorite(trackId: Long) {
        if (db.favorites().isFavorite(trackId)) db.favorites().remove(trackId)
        else db.favorites().add(Favorite(trackId, System.currentTimeMillis()))
    }

    suspend fun setFavorite(trackId: Long, fav: Boolean) {
        if (fav) db.favorites().add(Favorite(trackId, System.currentTimeMillis())) else db.favorites().remove(trackId)
    }

    suspend fun hide(trackId: Long) = db.hidden().hide(HiddenTrack(trackId, System.currentTimeMillis()))
    suspend fun unhideAll() = db.hidden().clear()

    /** Fayl tizim tomonidan o'chirilgandan keyin bazadan darhol olib tashlash. */
    suspend fun removeDeleted(ids: List<Long>) = db.tracks().deleteIds(ids)

    companion object {
        fun audioPermission(): String =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

        fun hasAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, audioPermission()) == PackageManager.PERMISSION_GRANTED
    }
}
