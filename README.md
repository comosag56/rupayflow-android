# RupayFlow — Personal Android UPI Tracker & Money Manager

RupayFlow automatically detects your UPI payments via **bank SMS** and **payment app notifications** (GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED), pops up a **floating category picker overlay** right over whatever app you're using, and tracks everything in a private, offline-first money manager.

## Features
- **Dual-Engine UPI Detection:** Bank SMS (`SmsReceiver`) + UPI/bank app notifications (`UpiNotificationListener` for GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and bank apps). Strict currency-symbol and chat-message filtering prevents WhatsApp false positives like `"Sent 3 videos"`.
- **Floating Popup Overlay:** Android 14+ compliant `specialUse` Foreground Service (`OverlayPromptService`) with swipe-to-dismiss gesture, category icon chips, note input, merchant auto-rules, Transfer/Hide/Later, and interactive notification fallback.
- **Smart Deduplication:** Exact UTR match always merges; fuzzy match (±120s) **only** merges across different sources (`SMS` ↔ `NOTIFICATION`) so back-to-back ₹20 payments stay separate.
- **Self-Transfer Detection:** Matches your configured UPI IDs, tracked account last 4 digits, and ±5 min paired `DEBIT`/`CREDIT` transfers across different accounts.
- **Refined 5-Tab Money Manager (Graphite Dark & Warm Paper Light):**
  - **Home:** Open net cash flow readout with rolling animated numbers, interactive Bézier spending curve with budget pace line & touch scrubbing, category strip, recent activity.
  - **Ledger:** Search, pill filters, date-grouped daily totals, manual entry (`+`), edit/delete, tags & notes.
  - **Insights:** Interactive tap-to-focus donut chart, 6-month Income vs Spent chart with net savings line overlay, daily spend bars with average reference line, top merchants.
  - **Plan:** Overall & per-category **Budgets**, **Savings Goals**, and **Recurring Bills** with animated transitions and progress bars.
  - **Settings:** Guided Permission Setup (including Android 13+ Allow restricted settings), **Import past bank SMS** (30/90/365 days), Accounts & Wallets, Your UPI IDs, Categories & Auto-tag rules, **CSV Export & Backup/Restore**, **App Lock**, and Dark/Light/System themes.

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

Because RupayFlow is a sideloaded personal APK, follow **Settings → Setup** in order:
1. **Allow restricted settings (Android 13+):** Tap **Open App Info** → tap `⋮` (top right) → **Allow restricted settings**.
2. Grant **Bank SMS access**.
3. Enable **Notification access** for *RupayFlow UPI Detector*.
4. Enable **Display over other apps** (for the floating popup).
5. Grant **Notifications** (for fallback prompts & budget alerts).
6. Set **Unrestricted battery** so Android doesn't kill background detection.
7. Optionally tap **Import past bank SMS** (30 / 90 days / 1 year) to pull in recent history right away.
