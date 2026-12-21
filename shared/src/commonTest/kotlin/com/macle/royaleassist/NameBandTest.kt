package com.macle.royaleassist

import com.macle.royaleassist.image.ArgbImage
import com.macle.royaleassist.ocr.Box
import com.macle.royaleassist.ocr.NameBand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NameBandTest {
    private val pink = 0xFFFF3CA0.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val gray = 0xFF808080.toInt()

    private fun image(w: Int, h: Int, paint: (Int, Int) -> Int?) =
        ArgbImage(w, h, IntArray(w * h) { i -> paint(i % w, i / w) ?: gray })

    @Test
    fun findsThePinkNameAndIgnoresStrayPixelsAndWhiteText() {
        val img = image(140, 90) { x, y ->
            when {
                x in 30..69 && y in 20..39 -> pink          // the name
                x in 30..90 && y in 44..55 -> white         // the clan line (white text)
                x == 120 && y == 75 -> pink                 // a stray warm pixel
                else -> null
            }
        }
        val b = assertNotNull(NameBand.find(img, Box(0, 0, 140, 90)))
        assertTrue(b.left in 26..30 && b.right in 70..74, "columns ${b.left}..${b.right}")
        assertTrue(b.top in 16..20 && b.bottom in 40..44, "rows ${b.top}..${b.bottom}")
    }

    @Test
    fun nothingPinkGivesNull() {
        val img = image(100, 60) { x, y -> if (x in 10..50 && y in 10..20) white else null }
        assertNull(NameBand.find(img, Box(0, 0, 100, 60)))
    }

    @Test
    fun maskIsBlackTextOnWhite() {
        val img = image(60, 30) { x, y -> if (x in 20..30 && y in 10..18) pink else null }
        val m = NameBand.warmMask(img, Box(0, 0, 60, 30))
        assertEquals(60, m.width)
        assertEquals(0xFF000000.toInt(), m.getPixel(25, 14))
        assertEquals(-1, m.getPixel(2, 2))
        assertEquals(-1, m.getPixel(55, 25))
    }
}
