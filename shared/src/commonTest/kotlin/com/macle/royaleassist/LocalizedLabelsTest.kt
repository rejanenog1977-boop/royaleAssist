package com.macle.royaleassist

import com.macle.royaleassist.ocr.NamePicker
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalizedLabelsTest {
    @Test
    fun leagueLineIsALabelInEveryLanguage() {
        listOf("League 5", "Liga 5", "Liga5", "MLiga 5", "|Liga 5", "Ligue 3", "Lega 2", "Lig 4", "Лига 5", "リーグ5", "리그 5").forEach {
            assertTrue(NamePicker.isGameLabel(it), "should be a label: $it")
            assertTrue(NamePicker.isLeagueLabel(it), "should be a league label: $it")
        }
    }

    @Test
    fun timerAndNextLabelsAreLocalized() {
        listOf("Restante:", "Tempo restante", "Tempo extra", "Time left", "Próxima:", "Proxima", "Next", "Máx.: 10", "Max: 10", "Nível 11").forEach {
            assertTrue(NamePicker.isGameLabel(it), "should be a label: $it")
        }
    }

    @Test
    fun realNamesAreKept() {
        listOf("PF Diego!:)", "Y30", "stylebender", "Crazy", "Liga Master", "Ligando").forEach {
            assertFalse(NamePicker.isGameLabel(it), "should NOT be a label: $it")
        }
    }
}
