package com.macle.royaleassist

import com.macle.royaleassist.lookup.ApiPlayer
import com.macle.royaleassist.lookup.OfficialApi.Companion.toStats
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfficialLeagueTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun leagueComesFromPathOfLegends() {
        val p = json.decodeFromString<ApiPlayer>(
            """{"tag":"#ABC","name":"x","trophies":3000,"currentPathOfLegendSeasonResult":{"leagueNumber":5,"trophies":1938,"rank":null}}""",
        )
        assertEquals(5, p.toStats().league)
    }

    @Test
    fun missingPathResultGivesNoLeague() {
        val p = json.decodeFromString<ApiPlayer>("""{"tag":"#ABC","name":"x"}""")
        assertNull(p.toStats().league)
    }
}
