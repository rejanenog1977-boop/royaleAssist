package com.macle.royaleassist

import com.macle.royaleassist.ocr.Box
import com.macle.royaleassist.ocr.NamePicker
import com.macle.royaleassist.ocr.OcrLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Phone scans where the short pink name "YE" was dropped and the clan line became the name. */
class LeagueAnchorTest {
    private fun l(text: String, left: Int, top: Int, right: Int, bottom: Int, conf: Float = 0.8f, warm: Double = 0.0) =
        OcrLine(text, Box(left, top, right, bottom), conf, "latin", warmth = warm)

    private val clan = l("世女一W#1Female", 68, 110, 265, 134, conf = 0.9f)
    private val league = l("Liga 5", 63, 144, 130, 168, conf = 0.9f)
    private val others = listOf(
        l("Restante:", 610, 70, 710, 95, conf = 0.95f), l("2:44", 615, 98, 700, 128, conf = 0.95f),
        l("4858", 120, 258, 180, 280, conf = 0.9f),
    )

    @Test
    fun lowConfidenceShortPinkNameIsKept() {
        val yE = l("YE", 68, 72, 112, 106, conf = 0.2f, warm = 0.35)
        val p = NamePicker.pick(listOf(yE, clan, league) + others)
        assertEquals("YE", p.name?.text)
        assertEquals("世女一W#1Female", p.clan?.text)
        assertEquals(5, p.league)
    }

    @Test
    fun clanIsNotTakenForTheNameWhenTheNameLineIsRejected() {
        // Low confidence and no colour measured: the generic filters drop it, the league anchor brings it back.
        val yE = l("YE", 68, 72, 112, 106, conf = 0.2f)
        val p = NamePicker.pick(listOf(yE, clan, league) + others)
        assertEquals("YE", p.name?.text)
        assertEquals("世女一W#1Female", p.clan?.text)
    }

    @Test
    fun normalThreeLineStackIsUnchanged() {
        val name = l("PF Diego", 68, 72, 190, 106, conf = 0.9f, warm = 0.3)
        val c = l("Ak.imp", 68, 110, 140, 134, conf = 0.9f)
        val p = NamePicker.pick(listOf(name, c, league) + others)
        assertEquals("PF Diego", p.name?.text)
        assertEquals("Ak.imp", p.clan?.text)
    }

    @Test
    fun withoutAnythingAboveTheClanLineStaysThePickForTheFallback() {
        val p = NamePicker.pick(listOf(clan, league) + others)
        assertEquals("世女一W#1Female", p.name?.text)
        assertNull(p.clan)
    }

    @Test
    fun shortPinkHangulNameBeatsTheWhiteClanLine() {
        // "품바" (pink, 2 letters, weak reading) above the clan "Mental Breaker" and "Liga 5".
        val hangul = OcrLine("품바", Box(68, 72, 122, 100), 0.4f, "korean", warmth = 0.3)
        val mb = l("Mental Breaker", 66, 110, 246, 134, conf = 0.9f)
        val withLeague = NamePicker.pick(listOf(hangul, mb, league) + others)
        assertEquals("품바", withLeague.name?.text)
        assertEquals("Mental Breaker", withLeague.clan?.text)
        // Without the league line the colour alone must keep the name.
        val noLeague = NamePicker.pick(listOf(hangul, mb) + others)
        assertEquals("품바", noLeague.name?.text)
        assertEquals("Mental Breaker", noLeague.clan?.text)
    }
}
