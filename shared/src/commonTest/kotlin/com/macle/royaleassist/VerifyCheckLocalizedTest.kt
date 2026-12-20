package com.macle.royaleassist

import com.macle.royaleassist.lookup.VerifyCheck
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The verifier must not close on a translated Cloudflare interstitial, nor before cf_clearance exists. */
class VerifyCheckLocalizedTest {
    private val page = "https://royaleapi.com/player/search/results?q=Macle"

    @Test
    fun translatedChallengeTitlesAreNotAPassedPage() {
        for (title in listOf("Just a moment...", "Um momento…", "Un momento...", "Un instant…", "Einen Moment…", "Attention Required! | Cloudflare")) {
            assertTrue(VerifyCheck.isChallengeTitle(title), "challenge title not detected: $title")
            assertFalse(VerifyCheck.passed(title, page), "passed() accepted: $title")
        }
    }

    @Test
    fun aRealPageStillPasses() {
        assertFalse(VerifyCheck.isChallengeTitle("Search results - RoyaleAPI"))
        assertTrue(VerifyCheck.passed("Search results - RoyaleAPI", page))
    }

    @Test
    fun clearanceCookieIsRequiredByTheThreeArgumentCheck() {
        assertFalse(VerifyCheck.passed("Search results - RoyaleAPI", page, hasClearance = false))
        assertTrue(VerifyCheck.passed("Search results - RoyaleAPI", page, hasClearance = true))
        // With the cookie, a challenge title or a foreign page is still not "passed".
        assertFalse(VerifyCheck.passed("Um momento…", page, hasClearance = true))
        assertFalse(VerifyCheck.passed("Some page", "https://challenges.cloudflare.com/x", hasClearance = true))
    }
}
