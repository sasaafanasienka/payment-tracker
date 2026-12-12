package com.diy.paymenttracker.data.fx

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-26 and INV-7 made structural: one builder produces the one allowed URL, and a scan of the
 * app's own sources proves no other host or API version ever appears in it.
 */
class FrankfurterRequestTest {

    @Test
    fun `builds the exact v2 URL the policy allows`() {
        assertEquals(
            "https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD",
            FrankfurterRequest.url("BYN", listOf("USD", "RUB")),
        )
    }

    @Test
    fun `the constant is the v2 rates endpoint and nothing else`() {
        assertEquals("https://api.frankfurter.dev/v2/rates", FrankfurterV2.RATES_URL)
    }

    @Test
    fun `normalizes and sorts the quotes so the same request is always the same URL`() {
        assertEquals(
            "https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD",
            FrankfurterRequest.url(" byn ", listOf(" usd ", "RUB", "USD")),
        )
    }

    @Test
    fun `a base without quotes still asks the endpoint for it`() {
        assertEquals(
            "https://api.frankfurter.dev/v2/rates?base=BYN",
            FrankfurterRequest.url("BYN", emptyList()),
        )
    }

    @Test
    fun `a code that is not three letters never becomes a URL`() {
        assertNull(FrankfurterRequest.url("", emptyList()))
        assertNull(FrankfurterRequest.url("US", emptyList()))
        assertNull(FrankfurterRequest.url("US1", emptyList()))
        assertNull(FrankfurterRequest.url("BYN", listOf("../../etc/passwd")))
    }

    /**
     * The structural half of INV-7: with the version in one constant, no other source file can hold
     * a competing host or path. The scan reads the module's own main sources, so a copy-pasted v1
     * tutorial URL fails this test instead of shipping.
     */
    @Test
    fun `no source file in the app mentions another host or the v1 path`() {
        val mainSources = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
        val banned = listOf("frankfurter.app", "/v1/")
        val offenders = mainSources.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .flatMap { file ->
                val text = file.readText()
                banned.filter { text.contains(it, ignoreCase = true) }.map { "${file.path} contains $it" }
            }
            .toList()

        assertTrue("the v2 host must appear in the sources", mainSources.walkTopDown().any {
            it.isFile && it.extension == "kt" && it.readText().contains("api.frankfurter.dev/v2/rates")
        })
        assertFalse("no v1 host or path may exist in the app: $offenders", offenders.isNotEmpty())
    }
}
