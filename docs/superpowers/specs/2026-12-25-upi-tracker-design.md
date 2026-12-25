# RupayFlow — Personal Android UPI Tracker & Money Manager Design

**Date:** 2026-12-25  
**Status:** Approved  
**Target Platform:** Android 8.0+ (API 26–35), personal sideloaded APK  
**Project Directory:** `C:\Users\HP\.gemini\antigravity\scratch\upi-tracker`

---

## 1. Intent & Why

Automatically capture every UPI payment as soon as it happens on Android, pop up a floating category picker right over whatever app is open, and turn those tagged payments into a complete, private, offline-first money management app.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
- **Zero-friction capture:** Detect UPI debit/credit events automatically via bank SMS **and** payment app notifications (GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED).
- **Instant floating popup:** Immediately display a compact floating overlay card (`SYSTEM_ALERT_WINDOW`) to pick a category, add a note, mark as transfer, or defer to an Uncategorized queue.
- **No duplicate entries:** Deduplicate when both an SMS and a notification arrive for the same payment.
- **Full-featured money management:** Dashboard, searchable ledger, budgets, savings goals, analytics, accounts/wallets, recurring bills, merchant auto-rules, historical SMS backfill, CSV export / JSON backup, and biometric app lock.
- **100% private & offline:** All financial data lives locally in Room (SQLite). No backend, no ads, no third-party analytics.
- **No local Android Studio required:** Include a GitHub Actions workflow that runs unit tests and compiles a downloadable debug `.apk` automatically.

### Non-Goals
- Play Store compliance for restricted SMS/Notification permissions (personal sideload only).
- iOS support.
- Cloud sync, bank Account Aggregator APIs, or UPI payment initiation.

### Anti-Goals
- **Annoying false-positive popups** for OTPs, promos, failed transactions, or balance-check alerts.
- **Lost transactions** if the user dismisses the popup or hasn't granted overlay permission yet (always persist to Uncategorized queue and fall back to notification).
- **Blocking the user** while checking out (popup must be small, non-modal outside its bounds, and 1-tap dismissible via "Later").

---

## 3. Approaches Considered

| Approach | Pros | Cons | Decision |
| --- | --- | --- | --- |
| **1. Native Android (Kotlin + Jetpack Compose + Room)** | Best reliability for `BroadcastReceiver`, `NotificationListenerService`, and `SYSTEM_ALERT_WINDOW` overlays even when app is closed; zero bridge overhead; smallest APK. | Needs JDK/Android SDK to compile locally (solved via GitHub Actions cloud build). | **Selected** |
| **2. Flutter + Kotlin Platform Channel** | Single UI codebase for future iOS/web. | Still requires native Kotlin for SMS/notifications/overlay + extra Flutter SDK overhead. Overkill for personal Android-only. | Rejected |
| **3. React Native + Native Kotlin Modules** | Reuses locally installed `node`/`npm`. | Still requires JDK/Android SDK to build APK; headless background listeners and overlay popups are harder to keep reliable. | Rejected |

---

## 4. Technical Architecture

### Stack
- **Language:** Kotlin 2.0+
- **UI:** Jetpack Compose + Material 3 (Dynamic/custom emerald-slate dark-first financial theme, Light/Dark/System support)
- **Persistence:** Room (SQLite) with Flow reactivity + DataStore Preferences
- **Charts:** Custom Compose `Canvas` charts (zero fragile third-party chart dependencies, smooth rendering, crisp dark-mode contrast)
- **Concurrency:** Kotlin Coroutines + `StateFlow`
- **Build & CI:** Gradle Kotlin DSL (`build.gradle.kts`) + Version Catalog (`libs.versions.toml`) + GitHub Actions workflow (`.github/workflows/build-apk.yml`) compiling APK and running JUnit tests on push / manual `workflow_dispatch`.
- **Security:** Optional `BiometricPrompt` / PIN app lock on resume.

### Detection & Overlay Pipeline
1. **Event Sources:**
   - `SmsReceiver` (`BroadcastReceiver` for `android.provider.Telephony.SMS_RECEIVED`)
   - `UpiNotificationListener` (`NotificationListenerService` matching GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, and major Indian banks)
2. **Parser Engine (`TransactionParser` — pure Kotlin, heavily unit-tested):**
   - Filters out OTPs, promotional spam, failed/declined messages, mandate creation notices, and low-balance warnings.
   - Extracts: `amount` (paise/BigDecimal-safe Long), `type` (`DEBIT`, `CREDIT`, `SELF_TRANSFER`), `merchant` / counterparty, `upiId`, `accountLast4`, `utrRef`, `sourceApp`, `rawText` (optional, stored locally), `timestamp`.
   - Supports Indian bank formats (HDFC, SBI, ICICI, Axis, Kotak, PNB, BOB, Canara, IDFC First, Federal, IndusInd, Yes Bank, Jupiter, Fi) and UPI app notification templates.
   - **Data-driven parser config (`assets/parser_rules.json`):** Bank sender IDs, ignore keywords, and SMS/notification regex templates live in a JSON asset (with optional user override in app storage) instead of hardcoded `when` blocks, making template updates trivial without rewriting parser logic. `TransactionParser` accepts parsed rule definitions directly so JVM unit tests run cleanly without Android context.
   - **Self-Transfer Detection:** `TransactionParser` only emits `DEBIT`/`CREDIT` from a single isolated message (unless explicitly labeled "self transfer"). A dedicated `SelfTransferDetector` then marks transactions as `SELF_TRANSFER` when either:
     1. The counterparty UPI ID matches the user's configured `selfUpiIds` list (or matches another tracked account's `last4Digits`), **or**
     2. A matching `DEBIT` + `CREDIT` pair of the exact same amount occurs across two different accounts within ±5 minutes (reversibly editable in the Ledger).
3. **Deduplication (`TransactionDeduplicator`):**
   - Exact match on `utrRef` (if present) → skip duplicate, enrich missing fields (e.g., add merchant name from notification to SMS record).
   - **Cross-source-only fuzzy match:** Same `amount` + same `type` within ±120 seconds triggers a merge **only across different sources** (`SMS` ↔ `NOTIFICATION`). Two events from the **same** source (e.g., two back-to-back ₹20 GPay payments or two separate bank SMS messages) are **never** fuzzy-merged.
4. **Smart Merchant Rules:**
   - Checks `MerchantRuleEntity` for known merchant/UPI ID.
   - Pre-selects the matching category in the popup (or auto-saves silently if the user enables "Auto-categorize" for that merchant).
5. **Popup Prompt (`OverlayPromptService`):**
   - **Android 14+ Foreground Service compliance:** Declares `android:foregroundServiceType="specialUse"` in `AndroidManifest.xml` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` and `FOREGROUND_SERVICE_SPECIAL_USE` permission, calling `startForeground()` immediately with a brief low-importance notification while the overlay is active so background launches from `BroadcastReceiver`/`NotificationListenerService` aren't killed or blocked.
   - If `SYSTEM_ALERT_WINDOW` is granted and screen is unlocked: draws a sleek bottom-anchored floating overlay card above other apps.
   - Card contents: ₹ Amount, Debit/Credit pill, Merchant, Bank/App tag, 1-tap category chip grid (8 quick favorites + "More"), optional Note input, **Save**, **Transfer**, **Ignore**, **Later**.
   - If overlay permission is missing or blocked by OS: posts a high-priority interactive Notification with quick action chips ("Open to Categorize", "Mark Transfer", "Ignore").
   - In all cases, the transaction is **already persisted in Room** with `isCategorized = false` before showing the popup, so nothing is ever lost.

### Data Model (Room Entities)
- `TransactionEntity` — id, amountPaise, type, categoryId, accountId, merchant, upiId, utrRef, sourceApp, note, tags, timestamp, isCategorized, isIgnored, isRecurringMatch, sourceType (`SMS`/`NOTIFICATION`/`MANUAL`/`IMPORT`), rawPreview
- `CategoryEntity` — id, name, iconEmoji, colorHex, type (`EXPENSE`/`INCOME`/`BOTH`), isDefault, sortOrder
- `AccountEntity` — id, name, last4Digits, bankName, type (`BANK`/`CASH`/`CARD`/`WALLET`), openingBalancePaise, colorHex
- `MerchantRuleEntity` — id, merchantPattern, categoryId, autoSave, updatedAt
- `BudgetEntity` — id, categoryId (nullable = overall monthly budget), monthKey (`YYYY-MM`), limitPaise, alertThresholdPercent (default 80)
- `SavingsGoalEntity` — id, name, iconEmoji, targetPaise, savedPaise, targetDateMillis, colorHex
- `RecurringBillEntity` — id, name, amountPaise, categoryId, frequency (`MONTHLY`/`WEEKLY`/`YEARLY`), dayOfMonth, merchantPattern, isActive, lastPaidTimestamp

### Screens & Navigation
Bottom Navigation Bar (5 tabs):
1. **Home (Dashboard):** Greeting + month selector, Net Cash Flow card (Income / Expense / Net), Budget progress bar, Uncategorized queue banner (tap to batch-categorize), 7-day/30-day spending trend chart, Top Categories preview, Recent Transactions.
2. **Ledger (Transactions):** Search bar, filter chips (All / Debit / Credit / Transfer / Uncategorized / Account / Category), grouped by date with daily totals, manual `+` FAB (with optional Split/Tags), tap to edit/delete/create merchant rule.
3. **Insights (Analytics):** Time range switcher (This Month / Last Month / 3M / 6M / Year), Category Donut breakdown, Income vs Expense monthly bar chart, Daily spending bars, Top Merchants leaderboard, key stats (avg/day, biggest expense, MoM delta).
4. **Plan (Budgets, Goals & Bills):** Segmented tabs for **Budgets** (overall + per-category with alert bars), **Goals** (visual progress + quick "+ ₹ Add"), and **Bills** (recurring subscriptions/EMIs/rent with due dates & "Mark Paid").
5. **More (Accounts & Settings):**
   - Accounts & Wallets (running estimated balance from opening balance + transactions)
   - Permission Setup Wizard (with Android 13+ sideloaded APK **"Restricted Settings"** step: App Info → `⋮` → *Allow restricted settings*, plus a direct shortcut button before toggling Notification Access; also SMS, Overlay, Post Notifications, and Battery Unrestricted) with live granted/missing badges
   - **Self UPI IDs & Accounts** config (feeds `SelfTransferDetector`)
   - **Simulate UPI Payment** button (tests detection → deduplication → floating popup instantly!)
   - **Historical SMS Backfill** (30 / 90 / 365 days import with duplicate protection)
   - Categories & Merchant Auto-Rules managers
   - Export CSV & Backup/Restore JSON
   - App Lock (Biometric/PIN) & Theme selector

---

## 5. Verification & Build Plan

Because Android Studio is not installed locally:
- **Unit Tests (JVM, no emulator needed):** Exhaustive JUnit tests for `TransactionParser` (loading `parser_rules.json` for Indian banks + GPay/PhonePe/Paytm/BHIM + negative cases like OTPs/promos/failed txns), `TransactionDeduplicator` (including verifying two back-to-back same-source ₹20 payments do **not** merge while SMS+Notification pairs **do** merge), `SelfTransferDetector` (self UPI IDs + paired debit/credit across accounts), `AnalyticsCalculator`, and `MerchantRuleMatcher`.
- **GitHub Actions CI (`.github/workflows/build-apk.yml`):** Sets up JDK 17 + Android SDK, runs `./gradlew testDebugUnitTest assembleDebug`, and uploads `app-debug.apk` as a workflow artifact ready to download and install on Android.
- **Note on local validation:** I will write the complete Gradle + Kotlin + Compose + Room project and clearly report what could/couldn't be compiled locally in this environment (since JDK/Android SDK are absent locally), plus exact one-step instructions to push to GitHub and download the `.apk`.

---

## 6. Design Decisions Left to Builder
- Exact Material 3 hex palette & typography pairings (dark-first emerald/charcoal finance aesthetic with crisp tabular numerals).
- Default starter categories (Food, Groceries, Transport, Shopping, Bills, Entertainment, Health, Subscriptions, Transfer, Salary, Freelance, Refund, Other).
- Overlay window lifecycle/animation tuning (subtle slide-up + fade, auto-dismiss configurable).
