package uz.dinov.auralis.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * AURALIS ma'lumotlar bazasi.
 *
 * Migratsiya siyosati: faqat aniq (explicit) migratsiyalar. fallbackToDestructiveMigration ISHLATILMAYDI —
 * pleylistlar, sevimlilar va tinglash tarixi yangilanishda hech qachon jimgina o'chmasligi kerak.
 * Yangi versiya qo'shilganda: version++ , MIGRATIONS ga Migration(n, n+1) qo'shiladi, sxema JSON
 * (schema__N.json) commit qilinadi va androidTest__MigrationTest yangilanadi.
 */
@Database(
    entities = [
        Track::class, Playlist::class, PlaylistItem::class, Favorite::class,
        PlayEvent::class, LyricsEntry::class, QueueItem::class, HiddenTrack::class,
    ],
    version = AuralisDatabase.VERSION,
    exportSchema = true,
)
abstract class AuralisDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao
    abstract fun playlists(): PlaylistDao
    abstract fun favorites(): FavoriteDao
    abstract fun stats(): StatsDao
    abstract fun lyrics(): LyricsDao
    abstract fun queue(): QueueDao
    abstract fun hidden(): HiddenDao

    companion object {
        const val VERSION = 1
        const val NAME = "auralis.db"

        /** Barcha migratsiyalar shu yerda ro'yxatga olinadi (hozircha 1-versiya — boshlang'ich sxema). */
        val MIGRATIONS: Array<Migration> = arrayOf()

        fun build(context: Context): AuralisDatabase =
            Room.databaseBuilder(context, AuralisDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
