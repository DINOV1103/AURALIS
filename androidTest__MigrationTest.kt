package uz.dinov.auralis

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.dinov.auralis.data.AuralisDatabase

/**
 * Sxema migratsiyalari: eksport qilingan JSON sxema bilan haqiqiy bazani taqqoslaydi.
 * Har yangi versiyada shu yerga "createDatabase(n) -> runMigrationsAndValidate(n+1)" qo'shiladi.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AuralisDatabase::class.java)

    @Test fun currentSchemaMatchesExportedJson() {
        helper.createDatabase(name, AuralisDatabase.VERSION).use { db ->
            db.execSQL("INSERT INTO favorites(track_id, added_at) VALUES (42, 1)")
        }
        val db = helper.runMigrationsAndValidate(name, AuralisDatabase.VERSION, true, *AuralisDatabase.MIGRATIONS)
        db.query("SELECT COUNT(*) FROM favorites").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
    }
}
