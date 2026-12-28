package com.rupayflow.app.email

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale

/**
 * Pure-Kotlin MIME, RFC 2047, Quoted-Printable, Base64, HTML-to-text, and RFC 2822 date decoder.
 * Zero Android dependencies so it runs cleanly in JVM unit tests.
 */
object EmailMimeDecoder {

    private val encodedWordRegex = Regex("=\\?([^?]+)\\?([BbQq])\\?([^?]+)\\?=")
    private val rfcDateFormatters = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.US),
        DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss Z", Locale.US),
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss z", Locale.US)
    )

    fun decodeHeaderWord(raw: String): String {
        val unfolded = raw.replace(Regex("\\r?\\n[ \\t]+"), " ").trim()
        return encodedWordRegex.replace(unfolded) { match ->
            val charsetName = match.groupValues[1]
            val encoding = match.groupValues[2].uppercase(Locale.US)
            val payload = match.groupValues[3]
            val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
            runCatching {
                when (encoding) {
                    "B" -> String(Base64.getMimeDecoder().decode(payload), charset)
                    "Q" -> decodeQuotedPrintable(payload.replace('_', ' '), charset)
                    else -> match.value
                }
            }.getOrDefault(match.value)
        }
    }

    fun parseHeaderField(rawHeaders: String, fieldName: String): String {
        val unfolded = rawHeaders.replace(Regex("\\r?\\n[ \\t]+"), " ")
        val prefix = "$fieldName:"
        val line = unfolded.lines().firstOrNull { it.startsWith(prefix, ignoreCase = true) } ?: return ""
        return decodeHeaderWord(line.substring(prefix.length).trim())
    }

    fun parseDateMillis(rawDate: String, fallbackMs: Long = System.currentTimeMillis()): Long {
        val cleaned = rawDate.trim()
            // Strip trailing "(IST)" / "(UTC)" comments that RFC 1123 parser rejects
            .replace(Regex("\\s*\\([^)]*\\)\\s*$"), "")
            .replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return fallbackMs
        for (fmt in rfcDateFormatters) {
            runCatching {
                return ZonedDateTime.parse(cleaned, fmt).toInstant().toEpochMilli()
            }
        }
        return fallbackMs
    }

    /**
     * Extracts readable plain text from raw MIME headers + body (supports single-part,
     * multipart/alternative, base64, quoted-printable, and HTML-only bank alert emails).
     */
    fun extractBestText(rawHeaders: String, rawBody: String): String {
        val contentType = parseHeaderField(rawHeaders, "Content-Type").lowercase(Locale.US)
        val boundaryMatch = Regex("boundary=\"?([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
            .find(rawHeaders.replace(Regex("\\r?\\n[ \\t]+"), " "))

        if (contentType.contains("multipart/") && boundaryMatch != null) {
            val boundary = boundaryMatch.groupValues[1].trim()
            val parts = splitMultipart(rawBody, boundary)
            var plainText: String? = null
            var htmlText: String? = null

            for (part in parts) {
                val sep = findHeaderBodySplit(part)
                if (sep < 0) continue
                val pHeaders = part.substring(0, sep)
                val pBody = part.substring(sep).trimStart('\r', '\n')
                val pType = parseHeaderField(pHeaders, "Content-Type").lowercase(Locale.US)
                if (pType.contains("multipart/")) {
                    val nested = extractBestText(pHeaders, pBody)
                    if (nested.isNotBlank() && plainText == null) plainText = nested
                } else if (pType.contains("text/plain") || pType.isBlank()) {
                    val decoded = decodeSinglePart(pHeaders, pBody)
                    if (decoded.isNotBlank() && plainText == null) plainText = decoded
                } else if (pType.contains("text/html") && htmlText == null) {
                    htmlText = stripHtml(decodeSinglePart(pHeaders, pBody))
                }
            }
            return (plainText ?: htmlText ?: "").trim()
        }

        val decoded = decodeSinglePart(rawHeaders, rawBody)
        return if (contentType.contains("text/html") || looksLikeHtml(decoded)) {
            stripHtml(decoded)
        } else {
            decoded.trim()
        }
    }

    private fun decodeSinglePart(headers: String, body: String): String {
        val transferEncoding = parseHeaderField(headers, "Content-Transfer-Encoding").lowercase(Locale.US)
        val charset = Regex("charset=\"?([^\";\\s]+)\"?", RegexOption.IGNORE_CASE)
            .find(headers)?.groupValues?.get(1)
            ?.let { runCatching { Charset.forName(it) }.getOrNull() }
            ?: Charsets.UTF_8

        return when {
            transferEncoding.contains("base64") -> runCatching {
                val compact = body.replace(Regex("\\s+"), "")
                String(Base64.getMimeDecoder().decode(compact), charset)
            }.getOrDefault(body)
            transferEncoding.contains("quoted-printable") -> decodeQuotedPrintable(body, charset)
            else -> body
        }
    }

    fun decodeQuotedPrintable(input: String, charset: Charset = Charsets.UTF_8): String {
        val softJoined = input.replace(Regex("=\\r?\\n"), "")
        val out = ByteArrayOutputStream(softJoined.length)
        var i = 0
        while (i < softJoined.length) {
            val ch = softJoined[i]
            if (ch == '=' && i + 2 < softJoined.length) {
                val hex = softJoined.substring(i + 1, i + 3)
                val byteVal = hex.toIntOrNull(16)
                if (byteVal != null && hex.all { it in '0'..'9' || it in 'A'..'F' || it in 'a'..'f' }) {
                    out.write(byteVal)
                    i += 3
                    continue
                }
            }
            out.write(ch.code)
            i++
        }
        return String(out.toByteArray(), charset)
    }

    fun stripHtml(html: String): String {
        val withoutBlocks = html
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<!--[\\s\\S]*?-->"), " ")
            .replace(Regex("<(?:br|p|div|tr|li|h[1-6])[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")

        return decodeHtmlEntities(withoutBlocks)
            .replace(Regex("[ \\t\\r]+"), " ")
            .replace(Regex("\\n\\s*\\n+"), "\n")
            .trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&#8377;", "₹")
            .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
                val cp = m.groupValues[1].toIntOrNull(16)
                if (cp != null) String(Character.toChars(cp)) else m.value
            }
            .replace(Regex("&#([0-9]+);")) { m ->
                val cp = m.groupValues[1].toIntOrNull()
                if (cp != null) String(Character.toChars(cp)) else m.value
            }
    }

    private fun splitMultipart(body: String, boundary: String): List<String> {
        val delimiter = "--$boundary"
        val rawParts = body.split(delimiter)
        return rawParts.drop(1)
            .takeWhile { !it.startsWith("--") }
            .map { it.trimStart('\r', '\n') }
            .filter { it.isNotBlank() }
    }

    private fun findHeaderBodySplit(part: String): Int {
        val crlf = part.indexOf("\r\n\r\n")
        if (crlf >= 0) return crlf
        return part.indexOf("\n\n")
    }

    private fun looksLikeHtml(text: String): Boolean {
        return text.contains("<html", ignoreCase = true) ||
            text.contains("<body", ignoreCase = true) ||
            text.contains("<table", ignoreCase = true)
    }
}
