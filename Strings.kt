package uz.dinov.auralis.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Interfeys matnlari. Har bir til barcha maydonlarni to'ldirishi shart — tarjima tushib qolsa loyiha
 * kompilyatsiya bo'lmaydi. Qo'shiq nomi, ijrochi va qo'shiq matnlari tarjima qilinmaydi.
 */
interface AppStrings {
    val langCode: String
    val langName: String

    // Navigatsiya va umumiy
    val navHome: String; val navLibrary: String; val navPlayer: String; val navSearch: String; val navSettings: String
    val back: String; val more: String; val close: String; val cancel: String; val ok: String; val save: String
    val delete: String; val rename: String; val create: String; val done: String; val reset: String; val seeAll: String
    val play: String; val pause: String; val next: String; val previous: String

    // Onboarding
    val obWelcomeTitle: String; val obWelcomeBody: String; val obStart: String
    val obPermTitle: String; val obPermBody: String; val obPermButton: String; val obPermDenied: String; val obPrivacyNote: String
    val openSettings: String; val chooseFolder: String
    val obScanTitle: String; val obScanBody: String; val obContinue: String; val skip: String
    fun songsFound(n: Int): String
    fun scanProgress(done: Int, total: Int): String

    // Bo'sh holatlar
    val emptyLibraryTitle: String; val emptyLibraryBody: String; val rescan: String; val permissionSettings: String
    val nothingYet: String

    // Bosh sahifa
    val greetingMorning: String; val greetingDay: String; val greetingEvening: String; val greetingNight: String
    val homeSubtitle: String; val searchHint: String
    val continueListening: String; val recentlyPlayed: String; val mostPlayed: String; val recentlyAdded: String
    val favorites: String; val albums: String; val artists: String; val playlists: String; val folders: String
    val songs: String; val genres: String; val forYou: String; val forYouHint: String; val forgotten: String
    val shuffleAll: String; val playAll: String; val resume: String

    // Kutubxona
    val library: String; val allSongs: String; val sortBy: String
    val sortTitle: String; val sortArtist: String; val sortAlbum: String; val sortDuration: String; val sortDate: String
    val ascending: String; val descending: String; val listView: String; val gridView: String
    fun songsCount(n: Int): String
    fun albumsCount(n: Int): String
    val unknownArtist: String; val unknownAlbum: String
    val newPlaylist: String; val playlistName: String; val importM3u: String; val exportM3u: String
    val playlistEmpty: String; val exported: String; val exportFailed: String
    fun deletePlaylistConfirm(name: String): String
    fun missingTracks(n: Int): String
    fun importResult(found: Int, total: Int): String

    // Trek menyusi
    val playNext: String; val addToQueue: String; val addToPlaylist: String; val addToFavorites: String
    val removeFromFavorites: String; val trackInfo: String; val share: String; val hideFromLibrary: String
    val deleteFile: String; val goToAlbum: String; val goToArtist: String; val removeFromPlaylist: String
    val deleteConfirmTitle: String
    fun deleteConfirmBody(name: String): String
    val deleted: String; val deleteFailed: String; val hiddenMsg: String; val addedToQueue: String; val playingNext: String
    fun addedToPlaylist(name: String): String
    val infoTitle: String; val infoArtist: String; val infoAlbum: String; val infoGenre: String; val infoDuration: String
    val infoTrackNo: String; val infoYear: String; val infoFormat: String; val infoSize: String; val infoBitrate: String
    val infoPath: String; val infoDateAdded: String; val infoMime: String; val infoSampleRate: String; val infoChannels: String
    val infoSource: String; val sourceMediaStore: String; val sourceSaf: String

    // Hozir ijro etilmoqda
    val nowPlaying: String; val queue: String; val lyrics: String; val equalizer: String; val sleepTimer: String; val speed: String
    val shuffle: String; val repeatOff: String; val repeatAll: String; val repeatOne: String
    val nothingPlaying: String; val nothingPlayingBody: String; val visualizerOff: String
    fun skippedUnavailable(title: String): String
    val clearQueue: String; val queueEmpty: String; val upNext: String; val dragToReorder: String

    // Qo'shiq matni
    val lyricsEmptyTitle: String; val lyricsEmptyBody: String; val importLyrics: String; val lyricsOffset: String
    val lyricsSourceImported: String; val lyricsSourceLrc: String; val lyricsSourceEmbedded: String; val lyricsUnsynced: String
    val lyricsImportFailed: String; val lyricsImported: String; val removeLyrics: String; val tapLineToSeek: String

    // Ekvalayzer
    val audioExperience: String; val eqHeroTitle: String; val eqHeroBody: String; val eqEnabled: String
    val bassBoost: String; val virtualizer: String; val balance: String; val left: String; val right: String
    val presets: String; val custom: String; val savePreset: String; val presetName: String; val resetEffects: String
    val eqUnsupported: String; val notSupported: String; val eqNote: String; val soundMode: String
    fun presetLabel(key: String): String

    // Uyqu taymeri
    fun minutes(n: Int): String
    val customDuration: String; val endOfTrack: String; val cancelTimer: String; val timerRemaining: String
    val fadeOut: String; val timerSet: String; val timerFinished: String; val stopsAfterTrack: String; val off: String

    // Statistika
    val statistics: String; val totalTime: String; val today: String; val thisWeek: String; val songsPlayed: String
    fun plays(n: Int): String
    val topSongs: String; val topArtists: String; val topGenres: String; val history: String
    val clearHistory: String; val clearHistoryConfirm: String; val statsEmpty: String; val historyCleared: String
    fun hoursMinutes(h: Long, m: Long): String
    val weekdaysShort: List<String>

    // Qidiruv
    val searchEmpty: String; val searchPrompt: String

    // Sozlamalar
    val language: String; val theme: String; val themeObsidian: String; val themeAmoled: String
    val visualization: String; val visualizerToggle: String; val visualizerDesc: String
    val animationIntensity: String; val animOff: String; val animLow: String; val animFull: String
    val scanSettings: String; val minDuration: String
    fun seconds(n: Int): String
    val skipSystemSounds: String; val showDuplicates: String
    fun duplicatesHidden(n: Int): String
    val includedFolders: String; val excludedFolders: String; val allFolders: String; val safFolders: String; val addFolder: String
    val manageFolders: String; val folderInclude: String; val folderExclude: String; val folderNeutral: String
    fun lastScan(found: Int): String
    val audioQuality: String; val audioQualityDesc: String; val equalizerPrefs: String; val sleepPrefs: String
    val headphones: String; val pauseOnDisconnect: String; val playbackRestore: String; val restoreDesc: String
    val replayGain: String; val replayGainDesc: String; val playback: String
    val data: String; val backup: String; val restore: String; val backupDone: String; val backupFailed: String
    fun restoreDone(playlists: Int, favorites: Int, events: Int): String
    val restoreFailed: String; val showHidden: String; val hiddenRestored: String
    val about: String; val privacyPolicy: String; val version: String; val aboutBody: String; val privacyBody: String
    val licenses: String; val fontsLicense: String; val offlineBadge: String
    val scanning: String; fun scanDone(added: Int, removed: Int): String
}

val LocalStrings = staticCompositionLocalOf<AppStrings> { StringsUz }

fun stringsFor(code: String): AppStrings = when (code) {
    "en" -> StringsEn
    "ru" -> StringsRu
    else -> StringsUz
}

val allLanguages: List<AppStrings> get() = listOf(StringsUz, StringsEn, StringsRu)
