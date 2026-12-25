# RupayFlow — Personal Android UPI Tracker & Money Manager

RupayFlow automatically detects your UPI payments via **bank SMS** and **payment app notifications** (GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED), pops up a **floating category picker overlay** right over whatever app you're using, and tracks everything in a private, offline-first money manager.

## Features
- **Dual-Engine UPI Detection:** `SmsReceiver` + `UpiNotificationListener` powered by data-driven regex rules in `app/src/main/assets/parser_rules.json` (editable right inside the app without rebuilding).
- **Floating Popup Overlay:** Android 14+ compliant `specialUse` Foreground Service (`OverlayPromptService`) with 1-tap category chips, note input, merchant auto-rules, Transfer/Ignore/Later, and interactive notification fallback.
- **Smart Deduplication:** Exact UTR match always merges; fuzzy match (±120s) **only** merges across different sources (`SMS` ↔ `NOTIFICATION`) so back-to-back ₹20 payments never collapse into one.
- **Self-Transfer Detection:** Matches your configured `Self UPI IDs`, tracked account last 4 digits, and ±5 min paired `DEBIT`/`CREDIT` transfers across different accounts.
- **Full Money Manager (5 Tabs):**
  - **Home:** Net Cash Flow, Budget progress, Uncategorized queue banner, daily spending trend, top categories, recent activity.
  - **Ledger:** Search, type/status filters, date-grouped daily totals, manual entry (`+`), edit/delete, tags & notes.
  - **Insights:** Category Donut chart, 6-month Income vs Expense bars, daily spend rhythm, top merchants, MoM stats.
  - **Plan:** Overall & per-category **Budgets** (with 80%/100% alerts), **Savings Goals**, and **Recurring Bills**.
  - **More:** Guided Permission Setup Wizard (including Android 13+ Restricted Settings), **Simulate UPI Payment**, **Historical SMS Backfill** (30/90/365 days), Accounts & Wallets, Self UPI IDs, Categories & Merchant Rules, `parser_rules.json` override editor, **CSV Export & JSON Backup/Restore**, **Biometric/PIN App Lock**, and Dark/Light/System themes.

---

## Build the APK Without Android Studio (GitHub Actions)

This repository includes `.github/workflows/build-apk.yml`, which automatically runs all JVM unit tests and builds a ready-to-install debug APK in the cloud.

1. Create a **new private repository** on GitHub (e.g., `rupayflow-android`).
2. Push this folder to GitHub:
   ```bash
   cd C:\Users\HP\.gemini\antigravity\scratch\upi-tracker
   git init
   git add .
   git commit -m "Initial RupayFlow Android app"
   git branch -M main
   git remote add origin https://github.com/<your-username>/rupayflow-android.git
   git push -u origin main
   ```
3. Open your GitHub repo → **Actions** tab → click the latest **Build RupayFlow APK** run.
4. Once it finishes (green checkmark), scroll down to **Artifacts** and download **`RupayFlow-debug-apk`**.
5. Unzip it to get `app-debug.apk`, transfer it to your Android phone, and install it.

---

## First-Time Phone Setup (Android 13–15)

Because RupayFlow is a sideloaded personal APK, follow **More → Permission Setup Wizard** in order:
1. **Allow restricted settings (Android 13+):** Tap **Open App Info** → tap `⋮` (top right) → **Allow restricted settings**.
2. Grant **SMS Read & Receive**.
3. Enable **Notification Access** for *RupayFlow UPI Detector*.
4. Enable **Display Over Other Apps** (for the floating popup).
5. Grant **Notifications** (for fallback prompts & budget alerts).
6. Set **Battery** to **Unrestricted** so Android doesn't kill background detection.
7. Tap **Simulate UPI Payment (Test Popup)** to verify the floating popup immediately!
