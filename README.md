# RupayFlow

A private, offline-first Android app (Kotlin + Jetpack Compose + Room) that detects UPI payments automatically, pops up a quick floating category picker over whatever app you're using, and turns your tagged history into a clean personal money manager.

> **Beta notice:** RupayFlow is currently in public beta as a sideloaded Android APK (not on the Play Store). Expect occasional missed bank SMS templates as Indian banks update their wording — please open a redacted [parser issue](.github/ISSUE_TEMPLATE/bank-sms-format.md) if yours misses.

## Features
- **Dual-Engine UPI Detection:** Bank SMS (`SmsReceiver`) + UPI/bank app notifications (`UpiNotificationListener` for GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and bank apps). Strict currency-symbol and chat-message filtering blocks non-payment noise like WhatsApp `"Sent 3 videos"`.
- **Floating Category Popup:** Android 14+ compliant `specialUse` Foreground Service (`OverlayPromptService`) with swipe-to-dismiss, category icon chips, quick note, merchant auto-rules, Transfer/Hide/Later, and interactive notification fallback.
- **Smart Deduplication:** Exact UTR match always merges; fuzzy match (±120s) **only** merges across different sources (`SMS` ↔ `NOTIFICATION`) so back-to-back ₹20 payments never collapse into one.
- **Self-Transfer Detection:** Matches your configured UPI IDs, tracked account last 4 digits, and ±5 min paired `DEBIT`/`CREDIT` transfers across different accounts.
- **5-Tab Money Manager (Graphite Dark & Warm Paper Light):**
  - **Home:** Open net cash flow readout with animated rolling numbers, interactive Bézier spending curve with budget pace line & touch scrubbing, category strip, recent activity.
  - **Ledger:** Search, pill filters, date-grouped daily totals, manual entry (`+`), edit/delete, tags & notes.
  - **Insights:** Tap-to-focus donut chart, 6-month Income vs Spent chart with net savings line overlay, daily spend bars with average reference line, top merchants.
  - **Plan:** Overall & per-category **Budgets**, **Savings Goals**, and **Recurring Bills** with smooth transitions and animated progress bars.
  - **Settings:** Guided setup, **Import past bank SMS** (30/90/365 days), Accounts & Wallets, Your UPI IDs, Categories & Auto-tag rules, **CSV Export & Backup/Restore**, **App Lock**, and Dark/Light/System themes.

---

## Privacy & Data
- **100% local & offline:** Every transaction, category, budget, and note is stored exclusively on your device in Room (SQLite).
- **No servers, no accounts, no ads, no analytics.** RupayFlow does not request `INTERNET` permission.
- **Backups & exports:** CSV exports and JSON backups stay on your device until you explicitly choose to share them.

---

## Install (Beta APK)
1. Download the latest `.apk` directly from the **[Releases](../../releases/latest)** page (no GitHub login required once published).
2. On Android, tap the `.apk` to install (allow *"Install unknown apps"* if prompted).
3. Open **RupayFlow → Settings → Setup** and enable in order:
   1. **Android 13+ sideload step:** Tap **Open App Info** → **`⋮`** (top right) → **Allow restricted settings**.
   2. **Bank SMS access**
   3. **Notification access** (*RupayFlow UPI Detector*)
   4. **Display over other apps** (for the floating popup)
   5. **Notifications** (for fallback prompts & budget alerts)
   6. **Unrestricted battery** (so Android doesn't kill background detection)
4. *(Optional)* Tap **Import past bank SMS** (30 / 90 days / 1 year) to pull in recent history immediately.

> **Upgrading from an early debug build?** If Android shows *"conflicts with an existing package"*, export a JSON backup first, uninstall the old debug build once, then install the signed Release APK so all future updates install cleanly in place.

---

## Contributing & Reporting Bugs
- Missed bank SMS or false popup? Use the **[Missed Bank SMS / UPI Notification](.github/ISSUE_TEMPLATE/bank-sms-format.md)** issue template and **redact all personal details** (account numbers, UTRs, UPI IDs, phone numbers, real balances).
- Bank/app regex templates live in [`app/src/main/assets/parser_rules.json`](app/src/main/assets/parser_rules.json) and are covered by JVM unit tests in `TransactionParserTest.kt`.

---

## Maintainer: Persistent Signing & Publishing a Release

To ensure testers get seamless **in-place APK updates** (no uninstalling on each release):

1. Generate a keystore once (on any machine with Java installed, e.g. locally or in Cloud Shell):
   ```bash
   keytool -genkeypair -v -keystore rupayflow-release.jks -alias rupayflow -keyalg RSA -keysize 2048 -validity 10000
   ```
   *(Store this `.jks` file and passwords somewhere safe — never commit it to Git!)*
2. Add these 4 GitHub Repository Secrets (**Settings → Secrets and variables → Actions**):
   - `SIGNING_KEYSTORE_BASE64` — base64-encoded contents of `rupayflow-release.jks`
   - `SIGNING_KEYSTORE_PASSWORD`
   - `SIGNING_KEY_ALIAS` (`rupayflow`)
   - `SIGNING_KEY_PASSWORD`
3. Push a version tag to trigger tests, build the signed release APK, and publish a public **GitHub Release** automatically:
   ```bash
   git tag v2.0.0
   git push origin v2.0.0
   ```

## License
[MIT](LICENSE)
