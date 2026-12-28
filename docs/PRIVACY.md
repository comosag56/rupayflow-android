# Privacy & Security

RupayFlow is designed so your financial history belongs strictly to you.

---

## Core Guarantees

- **No backend servers:** There is no RupayFlow cloud, account system, analytics SDK, crash tracker, or ad network anywhere in the app.
- **On-device storage only:** Transactions, categories, budgets, goals, bills, and rules live in a local Room (SQLite) database inside Android's private app sandbox.
- **No automatic data uploads:** CSV exports and JSON backups stay local on your device until you explicitly choose to share them.
- **Optional networking only:** `INTERNET` and `ACCESS_NETWORK_STATE` are used **exclusively** when you enable Email Sync — connecting directly from your phone to your chosen IMAP server over TLS. If Email Sync is off, zero network requests are ever made.

---

## Android Permissions Breakdown

| Permission | Purpose |
| --- | --- |
| `RECEIVE_SMS`, `READ_SMS` | Parse incoming bank debit/credit SMS alerts and power optional SMS history import. OTPs, promos, mandates, and failed messages are discarded before storage. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Read payment notifications strictly from supported UPI and banking package names defined in `parser_rules.json`. Chat messages on WhatsApp (`CATEGORY_MESSAGE` / `MessagingStyle`) are ignored before parsing. |
| `SYSTEM_ALERT_WINDOW` | Render the floating category picker card above other apps immediately after a payment. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Required on Android 14+ to launch the floating overlay reliably from background detection events while showing a brief silent notification. |
| `POST_NOTIFICATIONS` | Show fallback categorize notifications and budget limit alerts. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent Android from killing background payment listeners. |
| `USE_BIOMETRIC` | Optional fingerprint, face, or device-credential lock when opening RupayFlow. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Used **only** for optional IMAP Email Sync directly to your mail server over TLS (port 993). |

---

## How Email Sync Protects Your Inbox

- **Read-only access (`EXAMINE INBOX` + `BODY.PEEK`):** RupayFlow never deletes, modifies, moves, or marks any email as read.
- **Server-side sender filtering:** Uses `UID SEARCH SINCE <date> FROM "<bankDomain>"` for known bank/UPI sender domains only — personal emails are never fetched or downloaded.
- **Hardware-backed encryption:** Your App Password is encrypted at rest using an **AES-256-GCM** key held in the Android Keystore, is never written to logs, and is excluded from JSON backups and CSV exports.
- **Standard TLS verification:** Uses the system `SSLSocketFactory` with normal certificate validation.
- **Clean disconnect:** Tapping **Disconnect** cancels background sync and permanently clears stored credentials from the device.

---

## Reporting Bank SMS Formats Safely

If a bank SMS or UPI notification fails to parse correctly, please **redact all personal details** before opening a GitHub issue:

- Replace account digits with `123` / `1234`
- Replace real names with `JOHN DOE` / `SHOP NAME`
- Replace UTR / reference numbers with `000000000000`
- Replace UPI IDs with `merchant@bank`
- Replace real balances with `10,000.00`

Use the [Missed Bank SMS / UPI Notification](../.github/ISSUE_TEMPLATE/bank-sms-format.md) issue template.
