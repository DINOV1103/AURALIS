package uz.dinov.auralis.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    private val lrc = """
        [ti:Test]
        [ar:Artist]
        [offset:+200]
        [00:01.00]Birinchi qator
        [00:05.50][00:20.00]Takrorlanuvchi qator
        [00:10.123]Uchinchi qator
        [00:15]<00:15.20>So'z <00:16.00>bo'yicha
    """.trimIndent()

    @Test fun parsesTimestampsMetadataAndOffset() {
        val l = LrcParser.parse(lrc, "lrc")
        assertTrue(l.synced)
        assertEquals(200L, l.fileOffsetMs)
        assertEquals(listOf(1000L, 5500L, 10123L, 15000L, 20000L), l.lines.map { it.timeMs })
        assertEquals("Takrorlanuvchi qator", l.lines[1].text)
        assertEquals("So'z bo'yicha", l.lines[3].text)
    }

    @Test fun activeLineFollowsPositionAndOffsets() {
        val l = LrcParser.parse(lrc)
        assertEquals(-1, l.activeIndex(500, 0))       // 500+200 < 1000
        assertEquals(0, l.activeIndex(900, 0))        // 900+200 >= 1000
        assertEquals(1, l.activeIndex(5400, 0))
        assertEquals(2, l.activeIndex(10_000, 0))
        assertEquals(4, l.activeIndex(60_000, 0))
        assertEquals(1, l.activeIndex(4000, 1500))   // foydalanuvchi tuzatmasi
    }

    @Test fun plainTextIsUnsynchronized() {
        val l = LrcParser.parse("\n\nBirinchi\nIkkinchi\n\n")
        assertFalse(l.synced)
        assertEquals(listOf("Birinchi", "Ikkinchi"), l.lines.map { it.text })
        assertEquals(-1, l.activeIndex(10_000, 0))
    }

    @Test fun emptyInputIsEmpty() {
        assertTrue(LrcParser.parse("").isEmpty)
        assertTrue(LrcParser.parse("[ti:faqat meta]\n[ar:x]").isEmpty)
    }
}
