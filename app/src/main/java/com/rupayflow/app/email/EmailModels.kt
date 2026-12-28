package com.rupayflow.app.email

enum class EmailProviderPreset(
    val id: String,
    val label: String,
    val host: String,
    val port: Int,
    val appPasswordHint: String
) {
    GMAIL(
        id = "gmail",
        label = "Gmail",
        host = "imap.gmail.com",
        port = 993,
        appPasswordHint = "Google Account → Security → 2-Step Verification → App passwords"
    ),
    OUTLOOK(
        id = "outlook",
        label = "Outlook",
        host = "outlook.office365.com",
        port = 993,
        appPasswordHint = "Microsoft Account → Security → App passwords"
    ),
    YAHOO(
        id = "yahoo",
        label = "Yahoo",
        host = "imap.mail.yahoo.com",
        port = 993,
        appPasswordHint = "Yahoo Account Security → Generate app password"
    ),
    ZOHO(
        id = "zoho",
        label = "Zoho",
        host = "imap.zoho.in",
        port = 993,
        appPasswordHint = "Zoho Security → App-Specific Passwords"
    ),
    ICLOUD(
        id = "icloud",
        label = "iCloud",
        host = "imap.mail.me.com",
        port = 993,
        appPasswordHint = "appleid.apple.com → Sign-In & Security → App-Specific Passwords"
    ),
    CUSTOM(
        id = "custom",
        label = "Custom",
        host = "",
        port = 993,
        appPasswordHint = "Use an IMAP app password (TLS port 993 recommended)"
    );

    companion object {
        fun fromId(id: String?): EmailProviderPreset =
            entries.firstOrNull { it.id == id } ?: GMAIL
    }
}

data class ImapConfig(
    val host: String,
    val port: Int,
    val email: String,
    val appPassword: String
)

data class FetchedEmail(
    val uid: Long,
    val from: String,
    val subject: String,
    val body: String,
    val timestamp: Long
)

data class ImapFetchResult(
    val emails: List<FetchedEmail>,
    val highestUid: Long,
    val matchedTotal: Int
)
