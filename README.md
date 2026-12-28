<div align="center">

<img src="docs/assets/hero-banner.png" alt="RupayFlow — Automatic UPI tracking for Android, kept completely local" width="100%" />

<br />

[![Latest Release](https://img.shields.io/github/v/release/comosag56/rupayflow-android?style=flat-square&color=2952CC)](https://github.com/comosag56/rupayflow-android/releases/latest)
[![Build](https://github.com/comosag56/rupayflow-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/comosag56/rupayflow-android/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9335)-16845B?style=flat-square)](https://github.com/comosag56/rupayflow-android/releases/latest)
[![Privacy](https://img.shields.io/badge/Sync-Local%20only%20%7C%20Optional%20IMAP-3B62B8?style=flat-square)](docs/PRIVACY.md)
[![License: MIT](https://img.shields.io/badge/License-MIT-525760?style=flat-square)](LICENSE)

[**Download v2.1.1 APK**](https://github.com/comosag56/rupayflow-android/releases/download/v2.1.1/RupayFlow-v2.1.1.apk) · [**Setup Guide**](docs/SETUP.md) · [**Privacy & Security**](docs/PRIVACY.md) · [**Parser Architecture**](docs/PARSERS.md)

</div>

---

RupayFlow catches incoming and outgoing UPI payments on Android the moment they happen, pops up a compact floating category picker over whatever app is open, and turns those tagged payments into budgets, savings goals, recurring bills, and interactive charts — with **no servers, no accounts, no ads, and no loan upsells**.

> **Public Beta (`v2.1.1`):** Distributed as a signed Android APK via GitHub Releases (future releases update cleanly in place).

---

## Product Tour

<p align="center">
  <img src="docs/assets/spotlight-overview.png" alt="Overview screen with interactive spending rhythm curve" width="100%" />
</p>

<p align="center">
  <img src="docs/assets/spotlight-insights.png" alt="Insights screen with tap-to-focus category donut chart" width="100%" />
</p>

<p align="center">
  <img src="docs/assets/spotlight-plan.png" alt="Plan workspace showing Budgets, Savings Goals, and Recurring Bills" width="100%" />
</p>

---

## Triple-Engine Detection

Banks and payment apps notify you in different ways. RupayFlow combines three local engines and deduplicates across them automatically — so payments are caught instantly today and stay resilient if banks stop sending SMS later.

| Engine | Speed | How it works |
| --- | --- | --- |
| **Bank SMS** | Instant (~1s) | Parses debit/credit alerts across 21 Indian bank sender IDs. Also supports 30/90/365-day history import. |
| **App Notifications** | Instant (~1s) | Reads live alerts from GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and major bank apps — with strict chat-message filtering. |
| **Email Alerts** *(optional)* | Every 15 min | Connects directly to your IMAP inbox over TLS (port 993) with an App Password encrypted in Android Keystore. Off by default. |

- **No duplicate counting:** Exact UTR/reference IDs always merge across sources; fuzzy matches merge only across *different* sources so back-to-back ₹20 payments stay separate.
- **No false WhatsApp or promo popups:** Drops OTPs, failed transactions, mandates, recharge promos, reward-point notices, and ordinary WhatsApp chats (like *"Sent 3 videos"*).
- **Self-transfer aware:** Pairs opposite-direction same-amount transactions across your own accounts within ±5 minutes and matches configured UPI IDs so internal transfers never inflate spending.

---

## Quick Start

1. Download [**`RupayFlow-v2.1.1.apk`**](https://github.com/comosag56/rupayflow-android/releases/download/v2.1.1/RupayFlow-v2.1.1.apk) from [**Releases**](https://github.com/comosag56/rupayflow-android/releases/latest) *(12.6 MB · signed release build)*.
2. Install on Android 8.0+ (allow **Install unknown apps** if prompted).
3. Open **Settings → Setup** and follow the checklist (on Android 13+, start with **Open App Info → `⋮` → Allow restricted settings** to unlock Notification Access).
4. *(Optional)* Import past bank SMS (30 / 90 days / 1 year) or enable **Email alerts (optional)** with an App Password.

See [**docs/SETUP.md**](docs/SETUP.md) for OEM battery tips (Xiaomi HyperOS, OnePlus, Samsung, Realme, Vivo) and provider-by-provider App Password steps.

---

## Documentation

| Guide | What's inside |
| --- | --- |
| [**Setup Guide**](docs/SETUP.md) | Installation, Android 13–15 Restricted Settings, OEM battery settings, IMAP App Password setup, troubleshooting |
| [**Privacy & Security**](docs/PRIVACY.md) | Permission-by-permission audit, local Room SQLite storage, Android Keystore AES-256-GCM encryption, `BODY.PEEK` read-only inbox guarantee |
| [**Parser & Engine Docs**](docs/PARSERS.md) | Architecture diagram, supported banks/apps, noise filtering, deduplication rules, adding new bank templates |

---

## Tech Stack

- **Language & Build:** Kotlin `2.0.21`, Gradle `8.9` (Version Catalog), AGP `8.7.0`, KSP `2.0.21-1.0.27`
- **UI & Motion:** Jetpack Compose (BOM `2024.12.01`), Material 3, custom interactive `Canvas` charts, system Reduce Motion support
- **Storage & Sync:** Room `2.6.1`, DataStore Preferences `1.1.1`, `kotlinx.serialization`, WorkManager `2.10.0`, custom zero-dependency TLS IMAP4rev1 client, AndroidX Biometric `1.1.0`
- **Tests & CI:** 30 JUnit 4 unit tests (parser templates, WhatsApp/promo rejection, ICICI/UTR matching, cross-source dedup, self-transfers, MIME decoding, analytics) run automatically on every push and release tag.

---

## Contributing

Missed a bank SMS format or hit a false popup? Open a [**Missed Bank SMS / UPI Notification**](.github/ISSUE_TEMPLATE/bank-sms-format.md) issue with a **redacted** sample (swap account digits, names, UTRs, UPI IDs, and balances with placeholders — see [Privacy & Security](docs/PRIVACY.md#reporting-bank-sms-formats-safely)).

<details>
<summary><strong>Building from source &amp; publishing signed releases</strong></summary>

### Build locally
```bash
git clone https://github.com/comosag56/rupayflow-android.git
cd rupayflow-android
gradle testDebugUnitTest assembleDebug
```

### Signed CI releases
Configure these repository secrets (**Settings → Secrets and variables → Actions**):
- `SIGNING_KEYSTORE_BASE64`
- `SIGNING_KEYSTORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Push a version tag to run unit tests, build a signed release APK, and publish a GitHub Release automatically:
```bash
git tag -a v2.1.2 -m "RupayFlow v2.1.2"
git push origin v2.1.2
```

</details>

---

## License

Released under the [MIT License](LICENSE).
