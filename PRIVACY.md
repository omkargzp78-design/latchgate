# LatchGate Privacy Policy

**Last updated:** December 30, 2026  
**Applies to:** LatchGate for Android (`com.omkar.latchgate`)

LatchGate is an offline-first focus and habit application. Your data stays on your device.

## 1. Zero Network Access & Zero Tracking

- LatchGate **removes** `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` at manifest merge time (`tools:node="remove"`), verified automatically in CI and release checks.
- No account registration is required.
- There are **no** advertising SDKs, analytics SDKs, crash-reporting SDKs, remote telemetry, cloud AI APIs, or automatic cloud backups (`android:allowBackup="false"`).
- No personal information is transmitted to the developer or any third party.

## 2. Data Stored Locally on Your Device

LatchGate stores records locally inside a **SQLCipher-encrypted Room database** (`v6`), protected by a random 256-bit key wrapped by **Android Keystore (Tink AEAD)** in encrypted DataStore:

- Habits, icons, colors, weekday schedules, completion dates, and reward groups.
- Habit reminder times, snooze/skip state, and hashed read-only NFC tag UIDs (SHA-256 hex only; never payment or identity card data).
- Focus sessions, Pomodoro cycles, optional session notes, and study subjects.
- Pass wallet ledger (earned and spent passes).
- App rules, categories, adaptive friction settings, smart app budgets, Focus Spaces, Habit Chains, Distraction Journal entries, Daily Reflections, and optional app-opening intention reasons.
- Impulse events (unlocks, short-form auto-exits, gate intercepts/bailouts/entries) subject to your configurable retention window (`7`, `30`, `90`, `180` days, or `Keep forever`).
- App preferences (accent color, display name if optionally entered, Today layout, bedtime schedule, widget privacy mode).

## 3. Data Provided by Android (Not Copied Permanently)

When you grant optional **Usage Access** (`PACKAGE_USAGE_STATS`), LatchGate queries Android's `UsageStatsManager` locally to estimate screen time, detect the foreground app during user-enabled monitoring, and show daily usage inside Reality Checks and Smart Insights. Android controls retention of those system usage logs.

## 4. Optional Permissions Explained

| Permission | Purpose | Optional? |
| --- | --- | --- |
| `PACKAGE_USAGE_STATS` | Local screen-time estimates and active foreground app rule checks | Yes |
| `SYSTEM_ALERT_WINDOW` | Show the pause gate or floating session pill above shielded apps | Yes |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep user-enabled local monitoring running while the screen is on | Yes (only while monitoring is on) |
| `POST_NOTIFICATIONS` | Focus countdown, monitoring status, and optional habit reminders | Yes |
| `BIND_ACCESSIBILITY_SERVICE` | Inspect foreground package name and targeted view IDs: short-form players (YouTube, Instagram, Snapchat) and, **only when separately opted in**, supported browser address-bar view IDs checked locally in memory against SHA-256 hashed adult domains | Yes |
| `NFC` | Optional read-only tag check-in for habits (`required="false"`) | Yes |
| `VIBRATE` | Optional haptic feedback | Yes |

When **Child Protection** is explicitly enabled (off by default, behind a separate disclosure dialog), LatchGate extracts only the hostname from supported browser address bars in memory and compares one-way SHA-256 prefixes against the offline `adult_domains.bin` database (plus any user-imported local hosts file, adult TLDs, custom blocked domains, and allowlist overrides). **Visited URLs and domains are never stored, logged, or sent off your device** — only an anonymous timestamped `ADULT_SITE_BLOCKED` count and browser package name are recorded locally. LatchGate's Accessibility service **does not** read messages, typed form text, passwords, notifications, or arbitrary screen content.

## 5. Portable Backups & Shared Images

- **Encrypted `.latchgate` backups** are created only when you explicitly export through Android's Storage Access Framework (SAF). Files are encrypted with **PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM** using your password. Android Keystore keys, raw database keys, and signing credentials are never exported. Because the developer has no server and stores no passwords, forgotten backup passwords cannot be recovered.
- **Weekly Report & Monthly Wrapped PNGs** are rendered entirely on-device into `cacheDir/reports/` (stale images are cleared before writing) and shared only when you tap Share. App names default to hidden (`hideApp = true`).

## 6. Your Control & Deletion

You can pause monitoring at any time (**Master Pause**), revoke any permission in Android Settings, selectively clear impulse history, focus history, or individual habit history inside **Settings → Privacy & Data**, or uninstall the app to remove all local app data.

## 7. Contact

For privacy or security concerns, use GitHub's private **Security → Report a vulnerability** form described in [SECURITY.md](SECURITY.md).
