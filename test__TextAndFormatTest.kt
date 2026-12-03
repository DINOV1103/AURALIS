package uz.dinov.auralis.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextAndFormatTest {
    @Test fun cyrillicAndLatinNormalizeToSameKey() {
        assertEquals("shaxzoda", TextNorm.key("Шахзода"))
        assertEquals("ozbekiston", TextNorm.key("Ўзбекистон"))
        assertEquals("ozbekiston", TextNorm.key("Oʻzbekiston"))
        assertEquals("ozbekiston", TextNorm.key("O'zbekiston"))
        assertEquals("yolgiz", TextNorm.key("Yolgʻiz"))
        assertEquals("beyonce", TextNorm.key("Beyoncé"))
        assertEquals("ruki vverx", TextNorm.key("  Руки   Вверх "))
    }

    @Test fun shortIAndYoSurviveTransliteration() {
        assertEquals("moy", TextNorm.key("мой"))
        assertEquals("yolka", TextNorm.key("ёлка"))
    }

    @Test fun sortKeyIgnoresArticles() {
        assertEquals("beatles", TextNorm.sortKey("The Beatles"))
        assertEquals('B', TextNorm.indexLetter("The Beatles"))
        assertEquals('#', TextNorm.indexLetter("2Pac"))
        assertEquals('S', TextNorm.indexLetter("Севара"))
    }

    @Test fun tokensSplitQuery() {
        assertEquals(listOf("yulduz", "usmonova"), TextNorm.tokens("  Yulduz   Usmonova "))
        assertTrue(TextNorm.tokens("   ").isEmpty())
    }

    @Test fun durationFormatting() {
        assertEquals("0:00", TimeFmt.duration(0))
        assertEquals("3:07", TimeFmt.duration(187_000))
        assertEquals("1:02:45", TimeFmt.duration(3_765_000))
        assertEquals(2L to 15L, TimeFmt.hoursMinutes(135 * 60_000L))
        assertEquals("4.0 MB", TimeFmt.fileSize(4L * 1024 * 1024))
    }

    @Test fun greetingSlots() {
        assertEquals(0, TimeFmt.greetingSlot(8))
        assertEquals(1, TimeFmt.greetingSlot(13))
        assertEquals(2, TimeFmt.greetingSlot(20))
        assertEquals(3, TimeFmt.greetingSlot(2))
    }
}
