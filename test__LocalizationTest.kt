package uz.dinov.auralis.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uch tilning barcha matnlari to'ldirilganini va standart til o'zbekcha ekanini tekshiradi. */
class LocalizationTest {
    private val getters = AppStrings::class.java.methods.filter { it.parameterCount == 0 && it.returnType == String::class.java }

    @Test fun allLanguagesFillEveryString() {
        for (lang in allLanguages) {
            for (m in getters) {
                val v = m.invoke(lang) as String
                assertTrue("${lang.langCode}.${m.name} bo'sh", v.isNotBlank())
            }
            assertEquals(7, lang.weekdaysShort.size)
            assertTrue(lang.songsCount(3).contains("3"))
            assertTrue(lang.presetLabel("bass").isNotBlank())
        }
    }

    @Test fun defaultLanguageIsUzbekLatin() {
        assertEquals("uz", stringsFor("anything").langCode)
        assertEquals("Bosh sahifa", StringsUz.navHome)
        assertEquals("Musiqalar", StringsUz.songs)
        assertEquals("Albomlar", StringsUz.albums)
        assertEquals("Ijrochilar", StringsUz.artists)
        assertEquals("Papkalar", StringsUz.folders)
        assertEquals("Sevimlilar", StringsUz.favorites)
        assertEquals("Pleylistlar", StringsUz.playlists)
        assertEquals("Hozir ijro etilmoqda", StringsUz.nowPlaying)
        assertEquals("Qoʻshiq matni", StringsUz.lyrics)
        assertEquals("Ekvalayzer", StringsUz.equalizer)
        assertEquals("Uyqu taymeri", StringsUz.sleepTimer)
        assertEquals("Sozlamalar", StringsUz.navSettings)
        assertEquals("Qayta skanerlash", StringsUz.rescan)
    }

    @Test fun languagesDiffer() {
        assertNotEquals(StringsUz.navHome, StringsEn.navHome)
        assertNotEquals(StringsEn.navHome, StringsRu.navHome)
        assertEquals(listOf("uz", "en", "ru"), allLanguages.map { it.langCode })
    }

    @Test fun uzbekUsesProperOkinaCharacter() {
        // oʻ/gʻ uchun U+02BB ishlatiladi (oddiy apostrof emas)
        assertTrue(StringsUz.lyrics.contains('ʻ'))
        assertTrue(getters.none { (it.invoke(StringsUz) as String).contains("o'") })
    }
}
