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
    fun maskIsBlackTextOnWhiteWithAFrame() {
        val img = image(60, 30) { x, y -> if (x in 20..30 && y in 10..18) pink else null }
        val m = NameBand.warmMask(img, Box(0, 0, 60, 30))
        val b = NameBand.BORDER
        assertEquals(60 + 2 * b, m.width)
        assertEquals(30 + 2 * b, m.height)
        assertEquals(0xFF000000.toInt(), m.getPixel(25 + b, 14 + b))
        assertEquals(-1, m.getPixel(19 + b, 14 + b))   // not thickened
        assertEquals(-1, m.getPixel(2, 2))
    }

    @Test
    fun arenaTintIsNotNameColour() {
        // Plain orange arena tint (saturation ~0.6) behind the HUD: the old test counted it as "warm".
        val tint = 0xFFE69C5A.toInt()
        val orangeName = 0xFFFFC800.toInt()
        val frame = image(10, 10) { _, _ -> tint }
        assertEquals(0.0, com.macle.royaleassist.ocr.ColorStats.warmFraction(frame, Box(0, 0, 10, 10)), 1e-9)
        assertTrue(com.macle.royaleassist.ocr.ColorStats.isWarm(pink))
        assertTrue(com.macle.royaleassist.ocr.ColorStats.isWarm(orangeName))
        assertTrue(!com.macle.royaleassist.ocr.ColorStats.isWarm(tint))
    }
}
