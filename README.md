<div align="center">

# RupayFlow

**Automatic UPI expense tracking for Android — completely offline, private, and open source.**

[![Latest Release](https://img.shields.io/github/v/release/comosag56/rupayflow-android?style=flat-square&color=2952CC)](https://github.com/comosag56/rupayflow-android/releases/latest)
[![Build](https://github.com/comosag56/rupayflow-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/comosag56/rupayflow-android/actions/workflows/build-apk.yml)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9335)-16845B?style=flat-square)](https://github.com/comosag56/rupayflow-android/releases/latest)
[![Offline](https://img.shields.io/badge/Sync-Local%20only%20%7C%20Optional%20IMAP-3B62B8?style=flat-square)](#privacy--permissions)
[![License: MIT](https://img.shields.io/badge/License-MIT-525760?style=flat-square)](LICENSE)

[**Download Latest APK**](https://github.com/comosag56/rupayflow-android/releases/latest) · [**All Releases**](https://github.com/comosag56/rupayflow-android/releases) · [**Report a Missed SMS**](.github/ISSUE_TEMPLATE/bank-sms-format.md)

</div>

---

RupayFlow detects incoming and outgoing UPI payments on your Android phone, brings up a compact floating category picker over whatever app is open, and organizes your spending into budgets, goals, bills, and interactive charts — with zero RupayFlow servers, zero accounts, and zero telemetry.

> **Status:** Public beta (`v2.1.1`). Distributed directly as a signed Android APK rather than through Google Play.

---

## Screenshots

<table align="center">
  <tr>
    <td align="center"><img src="docs/screenshots/overview.jpg" width="220" alt="Overview screen with spending rhythm curve" /><br /><sub><b>Overview</b> · Cash flow &amp; spending rhythm</sub></td>
    <td align="center"><img src="docs/screenshots/insights-donut.jpg" width="220" alt="Insights category donut chart" /><br /><sub><b>Insights</b> · Tap-to-focus breakdown</sub></td>
    <td align="center"><img src="docs/screenshots/insights-cashflow.jpg" width="220" alt="6-month cash flow grouped bars and net line" /><br /><sub><b>Cash flow</b> · 6-month bars &amp; net line</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/plan-budgets.jpg" width="220" alt="Monthly budgets progress screen" /><br /><sub><b>Budgets</b> · Monthly &amp; category caps</sub></td>
    <td align="center"><img src="docs/screenshots/plan-goals.jpg" width="220" alt="Savings goals screen with quick contributions" /><br /><sub><b>Goals</b> · Quick savings top-ups</sub></td>
    <td align="center"><img src="docs/screenshots/plan-bills.jpg" width="220" alt="Recurring bills tracker" /><br /><sub><b>Bills</b> · Recurring subscriptions &amp; dues</sub></td>
  </tr>
</table>

---

## Download & Install

1. Download the latest signed APK from [**Releases**](https://github.com/comosag56/rupayflow-android/releases/latest).
2. Open the file on your Android phone and approve **Install unknown apps** if prompted.
3. Launch RupayFlow, go to **Settings → Setup**, and enable these in order:

   | Step | Permission | Why it is needed |
   | --- | --- | --- |
   | 1 | **Allow restricted settings** *(Android 13+)* | Tap **Open App Info** → **`⋮`** (top right) → **Allow restricted settings** so Android unlocks Notification Access for sideloaded APKs. |
   | 2 | **Bank SMS access** | Detects bank debit/credit alerts and powers optional history import. |
   | 3 | **Notification access** | Reads live payment alerts from GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and bank apps — works even if banks stop sending SMS. |
   | 4 | **Display over other apps** | Draws the floating category popup right after a payment. |
   | 5 | **Notifications** | Shows fallback categorize prompts and budget limit alerts. |
   | 6 | **Unrestricted battery** | Keeps background detection from being killed by the OS. |

4. *(Optional)* Use **Settings → Import past bank SMS** (30 days, 90 days, or 1 year) to populate your history right away.

> **Coming from an older debug APK?** Export a JSON backup first, uninstall the debug build once, then install the signed Release APK. Future releases use the same signing key and update cleanly in place.

---

## Highlights

- **Triple-engine capture:** Combines bank SMS (`BroadcastReceiver`), live app notifications (`NotificationListenerService` across 14 payment and banking apps), and **optional bank alert email sync** over TLS (`IMAP + App Password`) as a future-proof fallback if banks turn off SMS alerts.
- **Built-in noise filtering:** Ignores OTPs, failed payments, mandates, collect requests, promos, reward-point messages, and ordinary WhatsApp chats (such as `"Sent 3 videos"` or messages merely mentioning rupees). Requires an explicit currency marker for notification parsing and checks `Notification.CATEGORY_MESSAGE` / `MessagingStyle` metadata before parsing chat apps.
- **Cross-source deduplication:** Exact UTR/reference matches always merge. Fuzzy matches (same amount + direction within ±120s) merge **only across different sources** (`SMS` ↔ `NOTIFICATION`), so back-to-back payments of the same amount stay separate.
- **Self-transfer detection:** Matches your configured UPI IDs, tracked account last 4 digits, and opposite-direction same-amount pairs across different accounts within ±5 minutes so internal transfers never inflate spending.
- **Floating overlay prompt:** Android 14+ compliant `specialUse` foreground service with swipe-to-dismiss, vector category chips, optional notes, merchant auto-tag rules, and quick **Transfer / Hide / Later** actions.
- **Five focused tabs:**
  - **Home:** Net cash flow readout with animated counters, monthly budget bar, interactive Bézier spending curve with daily budget pace line and touch scrubbing, category strip, and recent activity.
  - **Ledger:** Instant search, pill filters, date-grouped daily totals, manual cash/card entry, edit/delete, split notes, and tags.
  - **Insights:** Tap-to-focus donut chart, 6-month income vs. spent bars with net savings line, daily spend bars with average reference line, and top merchants.
  - **Plan:** Overall and per-category **Budgets** (with threshold alerts), **Savings Goals**, and **Recurring Bills** with auto-matching.
  - **Settings:** Guided permission setup, SMS history import, accounts and wallets, own UPI IDs, custom categories, merchant auto-tag rules, **CSV export**, **JSON backup/restore**, **biometric/screen-lock gate**, and Dark / Light / System themes.

---

## How Detection Works

```mermaid
flowchart LR
    SMS["Bank SMS\n(SmsReceiver)"] --> P["TransactionParser\n(parser_rules.json)"]
    NTF["App Notifications\n(UpiNotificationListener)"] --> G{"Chat app\nfilter"}
    G --> P
    EML["Optional Email Alerts\n(IMAP TLS + WorkManager)"] --> P
    P --> D["TransactionDeduplicator\n(UTR + cross-source fuzzy)"]
    D --> S["SelfTransferDetector\n(own UPIs + ±5m pairs)"]
    S --> R["MerchantRuleMatcher\n& Recurring bill match"]
    R --> DB[("Room SQLite\n(on-device only)")]
    DB --> UI["Floating Overlay\nor Notification fallback"]
```

---

## Privacy & Permissions

RupayFlow has **no backend server, no accounts, no ads, and no telemetry.** All financial data stays locally in Room (SQLite) unless you explicitly export a CSV or backup file.

Network permissions (`INTERNET`, `ACCESS_NETWORK_STATE`) are used **only when you turn on optional Email Sync**, connecting directly from your phone to your chosen IMAP server over TLS (port 993). Only known bank/UPI sender domains are queried on the server, messages are read with `BODY.PEEK` (your read/unread status never changes), and your App Password is encrypted with an **Android Keystore AES-256-GCM** key and excluded from backups.

| Permission | Purpose |
| --- | --- |
| `RECEIVE_SMS`, `READ_SMS` | Parse bank transaction SMS alerts and optional historical import. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Read payment notifications from supported UPI and banking apps. |
| `SYSTEM_ALERT_WINDOW` | Show the floating category picker overlay above other apps. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Required on Android 14+ while the floating popup is active. |
| `POST_NOTIFICATIONS` | Display fallback categorize notifications and budget alerts. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent aggressive background task killing. |
| `USE_BIOMETRIC` | Optional fingerprint, face, or device-credential app lock. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Used **only** for optional IMAP Email Sync (off by default). Connects directly to your own email provider over TLS. |

Supported notification packages are listed in [`app/src/main/assets/parser_rules.json`](app/src/main/assets/parser_rules.json) (GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, iMobile, HDFC Bank, YONO SBI, Axis Mobile, Kotak811, Jupiter, and Fi Money).

---

## Troubleshooting

- **Notification access is greyed out:** Android 13+ blocks sensitive access for sideloaded APKs until you open **App Info → `⋮` → Allow restricted settings**.
- **Popup didn't appear after a payment:** Confirm **Display over other apps** and **Unrestricted battery** are enabled. Payments caught while the screen is locked or overlay is blocked are still saved to your unsorted queue with a fallback notification.
- **Google Play Protect warning:** Play Protect flags unfamiliar sideloaded apps that request SMS access. Inspect the source code here or build your own APK via GitHub Actions.
- **Missing bank SMS or false popup:** Open a [parser issue](.github/ISSUE_TEMPLATE/bank-sms-format.md) with a **redacted** sample message.

---

## Tech Stack

- **Language & Build:** Kotlin `2.0.21`, Gradle `8.9` (Version Catalog), AGP `8.7.0`, KSP `2.0.21-1.0.27`
- **UI & Motion:** Jetpack Compose (BOM `2024.12.01`), Material 3, custom `Canvas` interactive charts, system Reduce Motion support
- **Data & Security:** Room `2.6.1`, DataStore Preferences `1.1.1`, `kotlinx.serialization`, AndroidX Biometric `1.1.0`
- **Testing & CI:** JUnit 4 unit tests covering parser templates, WhatsApp/media false positives, deduplication, self-transfer detection, rule matching, and analytics — run automatically on every push via GitHub Actions.

---

## Contributing

Bug reports and parser improvements are welcome. Because Indian bank SMS formats change regularly, the parser rules live in a single JSON file:

- [`app/src/main/assets/parser_rules.json`](app/src/main/assets/parser_rules.json) — sender IDs, ignore keywords, bank templates, and app package mappings.
- [`app/src/test/java/com/rupayflow/app/domain/parser/TransactionParserTest.kt`](app/src/test/java/com/rupayflow/app/domain/parser/TransactionParserTest.kt) — add a regression test for every new or fixed template.

When reporting a message format in an issue, always **redact** account numbers, UTR/reference IDs, phone numbers, UPI IDs, personal names, and real balances.

<details>
<summary><strong>Building from source & publishing releases (maintainers)</strong></summary>

### Local build (Android Studio or CLI)
```bash
git clone https://github.com/comosag56/rupayflow-android.git
cd rupayflow-android
./gradlew testDebugUnitTest assembleDebug   # or: gradle testDebugUnitTest assembleDebug
```

### Signed releases via GitHub Actions
Configure these 4 repository secrets (**Settings → Secrets and variables → Actions**):
- `SIGNING_KEYSTORE_BASE64` — base64-encoded PKCS#12 / JKS keystore
- `SIGNING_KEYSTORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Generate a keystore once (never commit `.jks` or `.keystore` files):
```bash
keytool -genkeypair -v -keystore rupayflow-release.jks -alias rupayflow \
  -keyalg RSA -keysize 2048 -validity 10000
```

Push a version tag to run tests, build a signed release APK, and publish a GitHub Release automatically:
```bash
git tag -a v2.0.1 -m "RupayFlow v2.0.1"
git push origin v2.0.1
```

</details>

---

## License

Released under the [MIT License](LICENSE).
