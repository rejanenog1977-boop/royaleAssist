package com.macle.royaleassist

import com.macle.royaleassist.ocr.Box
import com.macle.royaleassist.ocr.CaseFix
import kotlin.test.Test
import kotlin.test.assertEquals

class CaseFixTest {
    /** One glyph per char: [tops] are the top y of each, baseline at 32. */
    private fun g(vararg tops: Int) = tops.mapIndexed { i, t -> Box(i * 20, t, i * 20 + 15, 32) }

    @Test
    fun finalCapitalNIsRestored() {
        // "GentlemaN" measured on a phone: G5 e10 n10 t6 l5 e10 m10 a11 N5
        assertEquals("GentlemaN", CaseFix.fix("Gentleman", g(5, 10, 10, 6, 5, 10, 10, 11, 5)))
    }

    @Test
    fun capitalSInTheMiddleIsRestored() {
        // "OlivierSimons": O5 l6 i6 v10 i6 e9 r9 S5 i6 m9 o10 n10 s9
        assertEquals("OlivierSimons", CaseFix.fix("Oliviersimons", g(5, 6, 6, 10, 6, 9, 9, 5, 6, 9, 10, 10, 9)))
    }

    @Test
    fun wrongCapitalIsLowered() {
        // "Som" read as "SOM": S is tall, O and M are x-height. (a/A differ in shape, so they are never touched.)
        assertEquals("Som", CaseFix.fix("SOM", g(5, 10, 10)))
        // A capital that is really short ("sOs" -> "sos"): O10 sits at x-height like its neighbours.
        assertEquals("Sos", CaseFix.fix("SOs", g(5, 10, 10)))
    }

    @Test
    fun noInformationLeavesTheTextAlone() {
        assertEquals("name", CaseFix.fix("name", g(10, 10, 10, 10)))
        assertEquals("NAME", CaseFix.fix("NAME", g(5, 5, 5, 5)))
    }

    @Test
    fun glyphCountMismatchLeavesTheTextAlone() {
        assertEquals("Gentleman", CaseFix.fix("Gentleman", g(5, 10, 10, 6)))
        assertEquals("Timuçin", CaseFix.fix("Timuçin", g(5, 10, 10, 6, 5, 10, 10)))
    }
}
