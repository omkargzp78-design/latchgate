# LatchGate v1.0.0

**Earn your time. Own your attention.**

Official first stable open-source release of LatchGate for Android 9+ (`com.omkar.latchgate`, `versionCode = 10`, Room schema `v6`).

## Highlights

- **New Ocean Blue Aperture Latch Identity:** Crisp vector adaptive launcher icon (`mipmap-anydpi-v26`), Android 13+ monochrome themed icon, transparent status-bar/Quick Settings silhouette, animated splash reveal, and matching OLED website.
- **Focus Spaces (Flagship):** Separate rules for `Study Mode` (4–8 PM, 50m focus), `Sleep Mode` (11 PM–7 AM overnight), `Personal` (manual, 25m), `School` (weekdays 8 AM–3 PM), or custom spaces — with per-app modes (`Shielded`, `Educational use`, `30 min limit`, `Free`), schedules, manual overrides, and live `Monitor` enforcement. Master Pause, dialer, launcher, and Android Settings always win.
- **Redesigned Today Dashboard:** Nothing OS × Linear × Apple Health OLED layout with optional name greeting, ambient glow, interactive Focus Score ring (`30/30/25/15` reweighted), `Deep Focus` / `Habits` tiles, Active Space card, primary Focus CTA, collapsible Morning Briefing / Evening Reflection, and swipe-to-complete routine rows.
- **Companion Tools:** Morning Briefing, Evening Reflection, Focus Timeline, 7×24 App Launch Heatmap, Habit Chains, Distraction Journal (inside Deep Focus & Today), Monthly Wrapped (shareable `1080×1350` on-device PNG with app names hidden by default), Smart Suggestions, optional dot-matrix headings, static launcher shortcuts (`Focus`, `Spaces`, `Journal`), `<60s` onboarding, and in-app **Diagnostics & recovery**.
- **Complete Encrypted Local Ownership:** Zero internet or network-state permissions, zero ads, zero telemetry, SQLCipher Room `v6`, Android Keystore Tink vault, and PBKDF2-HMAC-SHA256 + AES-256-GCM `.latchgate` backups (`v3`, backward-compatible with `v1` and `v2`).
- **Audit & Performance Fixes:** Clock-rollback-safe `UsageStatsManager` cursor clamp, cached launcher package in `Monitor`, `LocalDotMatrix` overlay propagation, guarded `unregisterReceiver`, 64-entry `AppIcon` `LruCache` for 120 Hz scrolling, DST/timezone-safe habit reward deduplication, password buffer zeroing in `BackupCrypto`, preserved active Focus Space icons, and singular/plural UI polish.
- **Launch Docs & Website:** Added [PRIVACY.md](PRIVACY.md), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), [Installation Guide](docs/INSTALLATION.md), [Troubleshooting](docs/TROUBLESHOOTING.md), [Architecture](docs/ARCHITECTURE.md), [CMF Phone 1 Test Plan](docs/CMF_PHONE_1_TEST_PLAN.md), [Store Listing Prep](docs/STORE_LISTING.md), and a zero-tracker OLED GitHub Pages site (`docs/index.html`).

## Upgrade & Verification

- Install over any previous signed beta (`beta.1`–`beta.8`) using the same signing certificate (`c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`). Room migrates non-destructively from `v1`–`v5` to `v6`.
- Verify checksum using `sha256sum --check LatchGate-v1.0.0.apk.sha256`.

## Known Limitations & Honest Disclosure

- **Automated verification only:** Built and verified via `:app:assembleRelease`, manifest hygiene audit, `node tools/test-storage.mjs` (`v1`–`v5 → v6`), pure-JVM suites (`SearchTest`, `Beta4Test`–`Beta9Test`, `Release100Test`), and blank Android 15 (API 35) cloud emulator smoke testing.
- **Physical-device testing skipped prior to launch:** Per owner direction, real CMF Phone 1 testing (120 Hz scrolling, battery consumption, cold-start timing, live beta upgrade, reboot/overnight Doze, permission revocation, and real NFC tag scans) was **not** executed before publishing `v1.0.0` and remains tracked in [docs/CMF_PHONE_1_TEST_PLAN.md](docs/CMF_PHONE_1_TEST_PLAN.md).
- `WorkManager` reminders avoid exact-alarm permissions and may be slightly deferred under OEM Doze policies.
- Android `UsageStatsManager` screen-time figures are estimates controlled by the OS.
