# Setup Guide

Complete installation and configuration instructions for **RupayFlow** on Android 8.0–15.

---

## 1. Install the APK

1. Download the latest signed APK from [**GitHub Releases**](https://github.com/comosag56/rupayflow-android/releases/latest).
2. Open the downloaded `.apk` on your phone.
3. If prompted, allow **Install unknown apps** for your browser or Files app.
4. Google Play Protect may display an *"Unrecognized app"* prompt because RupayFlow is sideloaded and requests SMS access. You can inspect the full source code in this repository or build the APK yourself from GitHub Actions.

> **Upgrading from an early debug build?** Export a JSON backup first, uninstall the old debug APK once, and install the signed Release APK. Every release from `v2.0.0` onward shares the same signing key and updates cleanly in place without losing data.

---

## 2. First-Time Permissions (Android 13–15)

Open **RupayFlow → Settings → Setup** and work through the list in order:

1. **Allow restricted settings** *(Android 13+ sideloaded APKs only)*  
   Tap **Open App Info** → tap the **`⋮`** menu at the top right → select **Allow restricted settings**. Without this step, Android greys out the Notification Access toggle.
2. **Bank SMS access**  
   Allows detecting bank debit/credit SMS alerts and optional historical import.
3. **Notification access**  
   Enable **RupayFlow UPI Detector** so the app can read live payment alerts from GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and banking apps — even if your bank stops sending SMS.
4. **Display over other apps**  
   Lets RupayFlow draw the floating category popup over whichever app is open.
5. **Notifications**  
   Used for fallback categorization prompts (when the screen is locked or overlay is blocked) and budget threshold alerts.
6. **Unrestricted battery**  
   Prevents Android from putting background listeners to sleep.

*(Optional)* Tap **Settings → Import past bank SMS** and pick **30 days**, **90 days**, or **1 year** to pull in recent bank history right away.

---

## 3. OEM Battery Tips (Keeping Background Detection Alive)

Some Android skins aggressively terminate background services even after granting **Unrestricted battery**:

| Phone brand | Recommended setting |
| --- | --- |
| **Xiaomi / Redmi / POCO (MIUI / HyperOS)** | App Info → **Autostart** (On) · **Battery saver** → *No restrictions* · Lock RupayFlow in Recents |
| **OnePlus / OPPO / Realme (OxygenOS / ColorOS)** | App Info → **Battery usage** → Enable *Allow background activity* & *Allow auto-launch* |
| **Samsung (One UI)** | Settings → Device care → Battery → **Background usage limits** → Add RupayFlow to *Never auto sleeping apps* |
| **Vivo / iQOO (FuntouchOS)** | App Info → **Battery** → *High background power usage* · Enable *Autostart* |

---

## 4. Optional: Connect Email Alerts (IMAP + App Password)

Email Sync is **off by default**. Turning it on adds a 3rd safety-net engine that catches bank alert emails every 15 minutes over TLS (port 993) — ideal if your bank limits SMS alerts.

1. Generate an **App Password** (do **not** use your main email password):
   - **Gmail:** Google Account → Security → enable *2-Step Verification* → **App passwords** → create one for *RupayFlow*.
   - **Outlook:** Microsoft Account → Security → Advanced security options → **App passwords**.
   - **Yahoo:** Account Info → Account Security → **Generate app password**.
   - **Zoho:** My Account → Security → **App-Specific Passwords**.
   - **iCloud:** appleid.apple.com → Sign-In & Security → **App-Specific Passwords**.
2. In **RupayFlow → Settings → Email alerts (optional)**, tap **Connect email**.
3. Pick your provider preset (host and port auto-fill), paste your email and 16-character App Password, and tap **Connect & test**.
4. Tap **Sync now** anytime for an immediate check, or **Disconnect** to wipe your encrypted credentials and stop background sync.

---

## 5. Troubleshooting

- **Floating popup didn't appear:** Confirm **Display over other apps** and **Unrestricted battery** are enabled. If your screen was locked, the payment is still saved and you'll get a fallback notification to categorize it later.
- **Notification access is greyed out:** Repeat Step 1 (**App Info → `⋮` → Allow restricted settings**).
- **Email login failed:** Make sure you used a generated **App Password** (spaces are automatically stripped), 2-Step Verification is enabled, and IMAP is enabled in your email provider's settings.
- **Bank SMS missed or wrong merchant:** Open a redacted [parser issue](../.github/ISSUE_TEMPLATE/bank-sms-format.md).
