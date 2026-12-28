package com.rupayflow.app.email

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class EmailMimeDecoderTest {

    @Test
    fun decodesRfc2047Base64AndQuotedPrintableSubjects() {
        val utf8Base64 = Base64.getEncoder().encodeToString("Alert: ₹249.50 debited".toByteArray(Charsets.UTF_8))
        assertEquals(
            "Alert: ₹249.50 debited",
            EmailMimeDecoder.decodeHeaderWord("=?UTF-8?B?$utf8Base64?=")
        )
        assertEquals(
            "UPI Txn Alert",
            EmailMimeDecoder.decodeHeaderWord("=?UTF-8?Q?UPI_Txn_Alert?=")
        )
    }

    @Test
    fun extractsPlainTextFromMultipartAlternativeAndDecodesHtmlFallback() {
        val headers = "Content-Type: multipart/alternative; boundary=\"b123\"\r\n"
        val body = """
            --b123
            Content-Type: text/plain; charset="UTF-8"
            Content-Transfer-Encoding: quoted-printable

            Sent Rs.249.50 from HDFC Bank A/c XX4821 to SWIGGY on 25/12/26.=0D=0AUPI Ref 436012345678.
            --b123
            Content-Type: text/html; charset="UTF-8"

            <html><body><p>Ignored HTML part</p></body></html>
            --b123--
        """.trimIndent()

        val text = EmailMimeDecoder.extractBestText(headers, body)
        assertTrue(text.contains("Rs.249.50"))
        assertTrue(text.contains("SWIGGY"))
        assertTrue(!text.contains("Ignored HTML"))
    }

    @Test
    fun stripsHtmlAndDecodesRupeeEntityForHtmlOnlyBankEmails() {
        val headers = "Content-Type: text/html; charset=UTF-8\r\n"
        val html = """
            <html><head><style>body{color:red;}</style></head>
            <body><p>Dear Customer, &#8377;1,250.00 debited from A/c XX9988 to Amazon.</p></body></html>
        """.trimIndent()

        val cleaned = EmailMimeDecoder.extractBestText(headers, html)
        assertTrue(cleaned.contains("₹1,250.00"))
        assertTrue(cleaned.contains("Amazon"))
        assertTrue(!cleaned.contains("color:red"))
    }

    @Test
    fun parsesRfc2822DateWithTimezoneComment() {
        val ms = EmailMimeDecoder.parseDateMillis("Mon, 28 Dec 2026 10:15:30 +0530 (IST)")
        assertTrue(ms > 1_700_000_000_000L)
    }
}
