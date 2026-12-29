# LatchGate v1.0 · Beta 7

## Highlights

- **Encrypted Local Backup & Restore (`.latchgate`):** Portable password-protected backups saved through Android's Storage Access Framework using PBKDF2-HMAC-SHA256 (210k rounds) and AES-256-GCM authenticated encryption. Includes optional impulse history toggle, decrypt preview with record counts, explicit confirmation before replacing data, and transactional SQLite rollback on failure. Keystore keys, raw DB keys, and signing credentials are never exported.
- **Privacy & Data Management Dashboard:** Inspect encrypted database size, record counts, permission health, NFC status, and last backup time. Configure automatic retention (`7/30/90/180 days` or `Keep forever`) and selectively clear impulses, focus sessions, usage-derived analytics, or individual habit history while preserving pass balances and reward deduplication.
- **Optional NFC Habit Check-Ins:** Link a tag's SHA-256 UID hash (read-only with `FLAG_READER_SKIP_NDEF_CHECK` — never writes tags and skips NDEF/payment payloads) to complete habits on tap with 3-second debounce, haptics, and daily reward dedup. Manual check-in always remains available.
- **Multiple Habit Reward Groups:** Create custom groups with names, icons, colors, `Any X of Y` or `Complete all` rules, configurable pass rewards (`10/15/20/30/45m`), weekday schedules, progress cards, and full CRUD. Legacy Beta 6 Group 1 habits migrate seamlessly.
- **Smart Local Habit Reminders:** Optional `WorkManager`-backed reminders (zero exact-alarm permissions) with multiple times per habit, weekday masks, snooze/skip/done notification actions, automatic suppression of completed habits, and overnight quiet hours.
- **Six OLED Home Screen Widgets:** Preserves Daily Progress (`2×2`) and Today's Habits (`4×2`) and adds Focus Timer (`4×1`), Shield Status (`2×1`), Habit Calendar (`4×2`), and Pass Wallet (`2×2`). Includes optional **Widget Privacy Mode** and 600ms tap deduplication.
- **Weekly Productivity Report & Shareable Image:** Factual week-over-week metrics, top distracting apps, most productive day, longest focus, gate bailouts, passes earned/spent, and explicit on-device `1080×1350` OLED PNG export via non-exported `FileProvider` with optional app-name hiding.
- **10-Section Settings Hub & Reliability Audit:** Unified Settings sheet covering General, Appearance, Habits, Focus, Shields, Notifications, Widgets, Privacy & Data, Backup & Restore, and About LatchGate. Fixes Pomodoro cycle counting in reports, DST-safe adaptive day tracking, idle UI clock cadence, overlay lifecycle owner cleanup, and periodic Monitor app-list refresh.

## Upgrade & Data Safety

Install over a previous signed beta on Android 9 or later using the same release signing key. Room migrates cleanly without destructive fallbacks (`v1 → v2 → v3 → v4`, `v2 → v3 → v4`, and `v3 → v4`). Zero internet or network permissions are requested, `allowBackup="false"` remains enforced, and all action receivers and `FileProvider` are strictly `exported="false"`.

## Limitations

- Physical-device testing (including real NFC tag taps, live CMF Phone 1 120Hz scrolling, home screen widget pinning/resizing across launchers, `WorkManager` reminder delivery in Doze, and live Beta 6 → Beta 7 SQLCipher upgrade) remains pending.
- Shareable report PNG generation relies on Android's system share sheet and `FileProvider`.
- 30-day screen-time summaries depend on Android's retained `INTERVAL_DAILY` usage history and are labeled as estimates.
