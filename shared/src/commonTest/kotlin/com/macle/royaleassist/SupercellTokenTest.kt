@file:OptIn(ExperimentalEncodingApi::class)

package com.macle.royaleassist

import com.macle.royaleassist.lookup.OfficialApi
import com.macle.royaleassist.lookup.SupercellToken
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Token cleaning and the 403 diagnosis shown in the debug log. */
class SupercellTokenTest {
    private val proxyIp = OfficialApi.PROXY_IP

    /** A JWT shaped like the ones developer.clashroyale.com issues (the IP list sits in the payload). */
    private fun jwt(vararg cidrs: String): String {
        val enc = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
        val header = enc.encode("""{"typ":"JWT","alg":"HS512"}""".encodeToByteArray())
        val list = cidrs.joinToString(",") { "\"$it\"" }
        val payload = enc.encode(
            ("""{"iss":"supercell","scopes":["royale"],"limits":""" +
                """[{"tier":"developer/silver","type":"throttling"},{"cidrs":[$list],"type":"client"}]}""")
                .encodeToByteArray(),
        )
        return "$header.$payload.c2lnbmF0dXJl"
    }

    @Test
    fun sanitizeRemovesWhitespaceInvisiblesAndPrefix() {
        val good = jwt(proxyIp)
        assertEquals(good, SupercellToken.sanitize(good))
        assertEquals(good, SupercellToken.sanitize(good.substring(0, 30) + "\r\n" + good.substring(30)))
        assertEquals(good, SupercellToken.sanitize("  " + good.substring(0, 20) + " \t " + good.substring(20) + "  "))
        assertEquals(good, SupercellToken.sanitize("\uFEFF" + good.substring(0, 25) + "\u200B\u00A0" + good.substring(25) + "\u200D"))
        assertEquals(good, SupercellToken.sanitize("Bearer $good"))
        assertEquals(good, SupercellToken.sanitize("bearer:  $good"))
        assertEquals(good, SupercellToken.sanitize("\u201C$good\u201D"))
        assertEquals("", SupercellToken.sanitize(null))
        assertEquals("", SupercellToken.sanitize("  \n "))
    }

    @Test
    fun allowedIpsAreReadFromTheTokenPayload() {
        assertEquals(listOf(proxyIp), SupercellToken.allowedIps(jwt(proxyIp)))
        assertEquals(listOf("177.12.34.56"), SupercellToken.allowedIps(jwt("177.12.34.56/32")))
        assertEquals(listOf("1.1.1.1", proxyIp), SupercellToken.allowedIps(jwt("1.1.1.1", proxyIp)))
        assertTrue(SupercellToken.allowedIps("not.a.jwt").isEmpty())
        assertTrue(SupercellToken.allowedIps("").isEmpty())
    }

    @Test
    fun diagnosisNamesTheMissingProxyIp() {
        val wrong = SupercellToken.diagnose403(jwt("177.12.34.56"), proxyIp, "177.12.34.56")
        assertContains(wrong, "NAO permite $proxyIp")
        assertContains(wrong, "177.12.34.56")

        val right = SupercellToken.diagnose403(jwt(proxyIp), proxyIp, null)
        assertTrue(right.startsWith("token permite $proxyIp"), right)

        assertTrue(SupercellToken.diagnose403("  ", proxyIp, null).startsWith("token vazio"))
        assertContains(SupercellToken.diagnose403("abc", proxyIp, null), "formato inválido")
        // A token pasted with line breaks is cleaned before it is diagnosed.
        assertTrue(SupercellToken.diagnose403("Bearer\n${jwt(proxyIp)}\n", proxyIp, null).startsWith("token permite"))
        // HttpStatusException keeps 200 characters: the diagnosis has to fit.
        assertTrue(wrong.length <= 200 && right.length <= 200)
    }
}
