# Parser & Detection Engine

RupayFlow uses a data-driven, pure-Kotlin parsing and deduplication pipeline so bank SMS formats and app notifications can be updated cleanly without rewriting core logic.

---

## Pipeline Overview

```mermaid
flowchart LR
    SMS["Bank SMS\n(SmsReceiver)"] --> P["TransactionParser\n(parser_rules.json)"]
    NTF["App Notifications\n(UpiNotificationListener)"] --> G{"Chat app\nguard"}
    G --> P
    EML["Bank Alert Emails\n(ImapClient + MIME)"] --> P
    P --> D["TransactionDeduplicator\n(UTR + cross-source fuzzy)"]
    D --> S["SelfTransferDetector\n(own UPIs + ±5m pairs)"]
    S --> R["MerchantRuleMatcher\n& Recurring bill match"]
    R --> DB[("Room SQLite\n(on-device)")]
    DB --> UI["Floating Overlay\nor Notification fallback"]
```

---

## Supported Apps & Senders

Defined in [`app/src/main/assets/parser_rules.json`](../app/src/main/assets/parser_rules.json):

- **UPI & wallet notification apps (14):** Google Pay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, iMobile (ICICI), HDFC Bank, YONO SBI, Axis Mobile, Kotak811, Jupiter, Fi Money.
- **Bank SMS sender mappings (21):** HDFC Bank, SBI, ICICI Bank, Axis Bank, Kotak Bank, PNB, Bank of Baroda, Canara Bank, IDFC First, Federal Bank, IndusInd Bank, Yes Bank, Jupiter, Fi Money, Paytm Payments, Union Bank, Indian Overseas Bank, Indian Bank, Bank of India, Slice, OneCard.
- **Email alert sender domains (20):** Major Indian banks and UPI providers configured in `emailSenderFilters`.

---

## Safeguards Against False Positives

1. **Ignore filters:** OTPs, failed/declined messages, mandates, collect requests, loan/cashback promos, reward-point notices, telecom recharge plan promos, and call notifications are dropped immediately.
2. **Mandatory currency markers:** Notification and email parsing require an explicit `₹`, `Rs`, or `INR` marker (currency-less debit notices only match strict bank templates like SBI's `debited by 180.00`).
3. **Non-currency unit guard:** Amounts immediately followed by words like `videos`, `photos`, `messages`, `stickers`, `points`, `days`, `hours`, or `items` are rejected.
4. **Chat-app isolation (`com.whatsapp`):** Ordinary chat notifications (`CATEGORY_MESSAGE`, `CATEGORY_CALL`, `CATEGORY_SOCIAL`, or `MessagingStyle`/group chats) are dropped before parsing, and remaining alerts must match anchored WhatsApp Pay templates against the message body only.
5. **Word-bounded merchant extraction:** Uses strict `\b` boundaries around keywords like `at`, `to`, `from`, and `by` so words inside payee names never clip them.

---

## Deduplication & Self-Transfer Rules

- **Exact UTR / reference ID:** Always merges across any source and enriches missing fields (for example, keeping the cleaner merchant name from a payment app notification alongside the UTR and account suffix from a bank SMS).
- **Cross-source-only fuzzy matching:**
  - `SMS ↔ NOTIFICATION`: merges same amount + direction within **±2 minutes**.
  - `EMAIL ↔ SMS / NOTIFICATION`: merges same amount + direction within **±5 minutes**.
  - **Same source (`SMS ↔ SMS`, `NOTIFICATION ↔ NOTIFICATION`, `EMAIL ↔ EMAIL`):** never fuzzy-merged, so legitimate back-to-back ₹20 payments remain separate.
- **Self-transfer detection:** Marks internal transfers as `SELF_TRANSFER` when either:
  1. Counterparty matches one of your configured UPI IDs or another tracked account's digits, **or**
  2. A matching `DEBIT` + `CREDIT` pair of the exact same amount occurs across two different accounts within **±5 minutes**.

---

## Adding a New Bank Template

1. Add the regex template to `bankSmsTemplates` in [`app/src/main/assets/parser_rules.json`](../app/src/main/assets/parser_rules.json) using named capture groups: `(?<amount>...)`, `(?<account>...)` *(optional)*, and `(?<merchant>...)` *(optional)*.
2. Add a **redacted** regression test to [`TransactionParserTest.kt`](../app/src/test/java/com/rupayflow/app/domain/parser/TransactionParserTest.kt) (never commit real names, UTRs, or account numbers).
3. Run the unit test suite (`gradle testDebugUnitTest`).
