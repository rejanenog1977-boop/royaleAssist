package com.macle.royaleassist

import com.macle.royaleassist.lookup.StringSim
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LookalikeNameTest {
    @Test
    fun digitNameReadAsLetters() {
        // Seen on a phone: "G1137" was read as "GIB7" and the player was not found.
        assertTrue(StringSim.similarity("GIB7", "G1137") >= 0.85)
        assertTrue(StringSim.similarity("GIB7", "G1137") <= StringSim.LOOKALIKE_CAP)
    }

    @Test
    fun exactStillBeatsLookalike() {
        assertEquals(1.0, StringSim.similarity("G1137", "g1137"), 1e-9)
        assertTrue(StringSim.similarity("G1137", "G1137") > StringSim.similarity("GIB7", "G1137"))
    }

    @Test
    fun unrelatedNamesStayLow() {
        assertTrue(StringSim.similarity("Liga 5", "G1137") < 0.6)
        assertTrue(StringSim.similarity("Crazy", "cren") < 0.6)
        assertTrue(StringSim.similarity("Royale King", "Danilka") < 0.6)
    }
}
