package com.rupayflow.app.email

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Minimal, zero-dependency pure-Kotlin IMAP4rev1-over-TLS client.
 *
 * Security & privacy guarantees:
 * - Standard TLS certificate verification via system [SSLSocketFactory.getDefault].
 * - Server-side `UID SEARCH SINCE <date> FROM "<bankDomain>"` so personal mail is never downloaded.
 * - Uses `BODY.PEEK[...]` so read/unread status in the user's inbox is never modified.
 * - Credentials are never logged.
 */
class ImapClient(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
    private val maxMessagesPerSync: Int = 40
) {
    private val imapDateFmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.US)

    /** Verifies TLS login and returns the count of matching bank alert emails over the last 7 days. */
    fun testConnection(config: ImapConfig, senderDomains: List<String>): Result<Int> {
        return runCatching {
            val sinceMs = System.currentTimeMillis() - (7L * 86_400_000L)
            withSession(config) { session ->
                session.searchBankUids(senderDomains, sinceMs).size
            }
        }
    }

    /** Fetches unread/read matching bank alert emails without altering their inbox state. */
    fun fetchBankAlertEmails(
        config: ImapConfig,
        senderDomains: List<String>,
        sinceDateMs: Long,
        minExclusiveUid: Long = 0L
    ): Result<ImapFetchResult> {
        return runCatching {
            withSession(config) { session ->
                val allMatched = session.searchBankUids(senderDomains, sinceDateMs)
                    .distinct()
                    .sorted()
                val newUids = allMatched
                    .filter { it > minExclusiveUid }
                    .takeLast(maxMessagesPerSync)

                val fetched = newUids.mapNotNull { uid ->
                    session.fetchEmail(uid)
                }
                ImapFetchResult(
                    emails = fetched,
                    highestUid = allMatched.maxOrNull() ?: minExclusiveUid,
                    matchedTotal = allMatched.size
                )
            }
        }
    }

    private fun <T> withSession(config: ImapConfig, block: (ImapSession) -> T): T {
        val cleanHost = config.host.trim()
        require(cleanHost.isNotEmpty()) { "IMAP host is required" }
        require(config.port in 1..65535) { "Invalid IMAP port" }
        require(config.email.isNotBlank()) { "Email address is required" }
        require(config.appPassword.isNotBlank()) { "App password is required" }

        val socket = SSLSocketFactory.getDefault().createSocket() as SSLSocket
        socket.use { tls ->
            tls.connect(InetSocketAddress(cleanHost, config.port), connectTimeoutMs)
            tls.soTimeout = readTimeoutMs
            tls.startHandshake()

            val session = ImapSession(tls, imapDateFmt)
            try {
                session.readGreeting()
                session.login(config.email.trim(), config.appPassword.replace(" ", "").trim())
                session.selectInboxReadOnly()
                return block(session)
            } finally {
                runCatching { session.logout() }
            }
        }
    }

    private class ImapSession(
        socket: SSLSocket,
        private val imapDateFmt: DateTimeFormatter
    ) {
        private val input = BufferedInputStream(socket.inputStream, 16_384)
        private val writer = OutputStreamWriter(socket.outputStream, StandardCharsets.US_ASCII)
        private var tagCounter = 0

        fun readGreeting() {
            val line = readRawLine() ?: error("Server closed connection before greeting")
            if (!line.startsWith("* OK", ignoreCase = true) && !line.startsWith("* PREAUTH", ignoreCase = true)) {
                error("Unexpected IMAP greeting")
            }
        }

        fun login(user: String, pass: String) {
            val res = sendCommand("LOGIN ${quote(user)} ${quote(pass)}")
            if (!res.ok) error("Login failed. Check your email and App Password.")
        }

        fun selectInboxReadOnly() {
            val res = sendCommand("EXAMINE INBOX")
            if (!res.ok) error("Could not open INBOX")
        }

        fun searchBankUids(domains: List<String>, sinceMs: Long): List<Long> {
            val sinceStr = Instant.ofEpochMilli(sinceMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(imapDateFmt)

            val uids = LinkedHashSet<Long>()
            for (domain in domains) {
                val clean = domain.trim()
                if (clean.isEmpty()) continue
                val res = sendCommand("UID SEARCH SINCE $sinceStr FROM ${quote(clean)}")
                if (!res.ok) continue
                for (line in res.untaggedLines) {
                    if (line.startsWith("* SEARCH", ignoreCase = true)) {
                        line.substringAfter("SEARCH", "")
                            .trim()
                            .split(Regex("\\s+"))
                            .mapNotNullTo(uids) { it.toLongOrNull() }
                    }
                }
            }
            return uids.toList()
        }

        fun fetchEmail(uid: Long): FetchedEmail? {
            val cmd = "UID FETCH $uid (BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE CONTENT-TYPE CONTENT-TRANSFER-ENCODING)] BODY.PEEK[TEXT])"
            val res = sendCommand(cmd)
            if (!res.ok || res.namedLiterals.isEmpty()) return null

            val headers = res.namedLiterals["header"].orEmpty()
            val body = res.namedLiterals["text"].orEmpty()
            if (headers.isBlank() && body.isBlank()) return null

            val from = EmailMimeDecoder.parseHeaderField(headers, "From")
            val subject = EmailMimeDecoder.parseHeaderField(headers, "Subject")
            val dateRaw = EmailMimeDecoder.parseHeaderField(headers, "Date")
            val timestamp = EmailMimeDecoder.parseDateMillis(dateRaw)
            val cleanBody = EmailMimeDecoder.extractBestText(headers, body)

            return FetchedEmail(
                uid = uid,
                from = from,
                subject = subject,
                body = cleanBody,
                timestamp = timestamp
            )
        }

        fun logout() {
            sendCommand("LOGOUT")
        }

        private data class CommandResult(
            val ok: Boolean,
            val untaggedLines: List<String>,
            val namedLiterals: Map<String, String>
        )

        private fun classifyLiteralKey(metaLine: String): String {
            return when {
                metaLine.contains("HEADER", ignoreCase = true) -> "header"
                metaLine.contains("TEXT", ignoreCase = true) -> "text"
                else -> "part"
            }
        }

        private fun sendCommand(command: String): CommandResult {
            val tag = "A${++tagCounter}"
            writer.write("$tag $command\r\n")
            writer.flush()

            val untagged = mutableListOf<String>()
            val namedLiterals = linkedMapOf<String, String>()

            while (true) {
                var line = readRawLine() ?: break
                if (line.startsWith("$tag ", ignoreCase = true)) {
                    val ok = line.startsWith("$tag OK", ignoreCase = true)
                    return CommandResult(ok, untagged, namedLiterals)
                }
                untagged += line

                // Handle one or more consecutive `{byteCount}` literals in any order.
                while (true) {
                    val literalMatch = LITERAL_REGEX.find(line) ?: break
                    val byteCount = literalMatch.groupValues[1].toIntOrNull() ?: 0
                    val key = classifyLiteralKey(line)
                    if (byteCount in 0..MAX_LITERAL_BYTES) {
                        val data = readExactBytes(byteCount)
                        namedLiterals[key] = String(data, StandardCharsets.UTF_8)
                    }
                    line = readRawLine() ?: break
                    if (line.startsWith("$tag ", ignoreCase = true)) {
                        val ok = line.startsWith("$tag OK", ignoreCase = true)
                        return CommandResult(ok, untagged, namedLiterals)
                    }
                }
            }
            return CommandResult(false, untagged, namedLiterals)
        }

        private fun readRawLine(): String? {
            val buf = ByteArrayOutputStream(128)
            while (true) {
                val b = input.read()
                if (b == -1) {
                    return if (buf.size() == 0) null else String(buf.toByteArray(), StandardCharsets.ISO_8859_1)
                }
                if (b == '\n'.code) break
                if (b != '\r'.code) buf.write(b)
            }
            return String(buf.toByteArray(), StandardCharsets.ISO_8859_1)
        }

        private fun readExactBytes(count: Int): ByteArray {
            val out = ByteArray(count)
            var offset = 0
            while (offset < count) {
                val read = input.read(out, offset, count - offset)
                if (read == -1) break
                offset += read
            }
            return if (offset == count) out else out.copyOf(offset)
        }

        private fun quote(value: String): String {
            val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
            return "\"$escaped\""
        }

        companion object {
            private val LITERAL_REGEX = Regex("\\{([0-9]+)\\}$")
            private const val MAX_LITERAL_BYTES = 2 * 1024 * 1024 // 2 MB cap per email part
        }
    }
}
