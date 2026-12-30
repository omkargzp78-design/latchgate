<div align="center">

<img src="docs/brand/latchgate-aperture-blue.svg" width="96" height="96" alt="LatchGate Aperture Latch icon">

# LatchGate

**Earn your time. Own your attention.**

Android 9+ · Offline-first · Encrypted local storage · Zero accounts

![Version](https://img.shields.io/badge/release-v1.1.0-0ea5e9) ![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7452ff) ![Compose](https://img.shields.io/badge/Jetpack-Compose-38bdf8) ![OLED](https://img.shields.io/badge/OLED-000000-black) ![Offline](https://img.shields.io/badge/Internet_permission-none-22c55e) ![MIT](https://img.shields.io/badge/License-MIT-lightgrey)

[**Download LatchGate v1.1.0 (Signed APK)**](https://github.com/omkargzp78-design/latchgate/releases/download/v1.1.0/LatchGate-v1.1.0.apk) · [Release notes & checksum](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.1.0) · [Website](https://omkargzp78-design.github.io/latchgate/) · [Changelog](CHANGELOG.md)

</div>

## Inside LatchGate

| Welcome | Today | Focus Spaces | Habits | Shields |
| :---: | :---: | :---: | :---: | :---: |
| [![Onboarding](docs/screenshots/v1-0-0/intro.png)](docs/screenshots/v1-0-0/intro.png) | [![Today](docs/screenshots/v1-0-0/today.png)](docs/screenshots/v1-0-0/today.png) | [![Focus Spaces](docs/screenshots/v1-0-0/focus_spaces.png)](docs/screenshots/v1-0-0/focus_spaces.png) | [![Habits](docs/screenshots/v1-0-0/habits.png)](docs/screenshots/v1-0-0/habits.png) | [![Shields](docs/screenshots/v1-0-0/shields.png)](docs/screenshots/v1-0-0/shields.png) |

| Insights & Heatmap | Daily Focus Score | Deep Focus | Monthly Wrapped | Diagnostics |
| :---: | :---: | :---: | :---: | :---: |
| [![Insights](docs/screenshots/v1-0-0/insights.png)](docs/screenshots/v1-0-0/insights.png) | [![Focus Score](docs/screenshots/v1-0-0/focus_score.png)](docs/screenshots/v1-0-0/focus_score.png) | [![Deep Focus](docs/screenshots/v1-0-0/deep_focus.png)](docs/screenshots/v1-0-0/deep_focus.png) | [![Monthly Wrapped](docs/screenshots/v1-0-0/monthly_wrapped.png)](docs/screenshots/v1-0-0/monthly_wrapped.png) | [![Diagnostics](docs/screenshots/v1-0-0/diagnostics.png)](docs/screenshots/v1-0-0/diagnostics.png) |

| Focus Garden | Study Dashboard | Achievements | Weekly Report | Pass Wallet |
| :---: | :---: | :---: | :---: | :---: |
| ![Focus Garden](docs/screenshots/v1-0-0/focus_garden.png) | ![Study Dashboard](docs/screenshots/v1-0-0/study_dashboard.png) | ![Achievements](docs/screenshots/v1-0-0/achievements.png) | ![Weekly Report](docs/screenshots/v1-0-0/weekly_report.png) | ![Pass wallet](docs/screenshots/v1-0-0/wallet.png) |

| Backup & Restore | Privacy & Data | Adaptive & Reality Check | Bedtime Mode | Smart App Limits |
| :---: | :---: | :---: | :---: | :---: |
| ![Backup](docs/screenshots/v1-0-0/backup.png) | ![Privacy](docs/screenshots/v1-0-0/privacy.png) | ![Adaptive Studio](docs/screenshots/v1-0-0/adaptive_studio.png) | ![Bedtime](docs/screenshots/v1-0-0/bedtime.png) | ![App Limits](docs/screenshots/v1-0-0/app_limits.png) |

*Real captures from the signed `v1.0.0` APK on a blank Android 15 (API 35) cloud emulator using fictional sample data.*

## Key Features

- **Child Protection (Opt-In Offline Blocker):** Off by default behind an explicit disclosure dialog. Checks only supported browser address-bar view IDs locally in memory against `64,349` SHA-256-hashed adult domains (`514 KB`), adult TLDs (`.xxx`, `.adult`, `.porn`, `.sex`), custom blocked domains, allowlist exceptions, and local hosts-file imports — zero URL logging and voluntary controls (no Device Admin).
- **Focus Spaces (Flagship):** Ready-made `Study Mode` (4–8 PM, 50m focus), `Sleep Mode` (11 PM–7 AM overnight), `Personal` (manual, 25m), `School` (weekdays 8 AM–3 PM), and custom spaces with per-app modes (`Shielded`, `Educational use`, `30 min limit`, `Free`) and manual overrides.
- **Redesigned OLED Today Screen:** Greeting with optional name, interactive Focus Score ring (`30/30/25/15` reweighted transparently), `Deep Focus` / `Habits` tiles, Active Space card, primary Focus CTA, collapsible Morning Briefing / Evening Reflection, and swipe-to-complete routine rows — every section rearrangeable and optional.
- **Deep Focus & Pomodoro:** Persistent `1–180m` countdowns, live notification controls, completion haptics, reward deduplication, and inline Distraction Journal.
- **Habits, Reward Groups & Chains:** Streaks, 12-week heatmaps, weekday schedules, `Any X of Y` or `Complete all` reward groups, Habit Chains, optional read-only NFC check-ins, and `WorkManager` reminders.
- **Adaptive Friction & Insights:** Local reality checks, Smart App Limits, Bedtime Mode, Intentional App Opening prompts, Focus Garden (non-punitive plants), Study Dashboard, 7×24 App Launch Heatmap, Weekly Report & Monthly Wrapped shareable PNGs (`hideApp = true` by default).
- **6 OLED Widgets, 2 Quick Settings Tiles & Launcher Shortcuts:** Plus Widget Privacy Mode, optional Nothing OS dot-matrix typography, 6 accent presets (including custom hex), and in-app **Diagnostics & recovery**.

## Privacy & Security

- Zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions (`tools:node="remove"`, checked automatically on every release).
- Zero ads, analytics SDKs, telemetry, cloud AI, or cloud backups (`allowBackup="false"`).
- **SQLCipher** encrypted Room `v6` database + **Android Keystore (Tink AEAD)** key storage.
- Portable password-protected `.latchgate` backups (**PBKDF2-HMAC-SHA256 210k + AES-256-GCM**, format `v3`, backward-compatible with `v1` & `v2`).
- Master Pause, Android Settings, default dialer, launcher, and gate exits always remain available.

Read the full [Privacy Policy](PRIVACY.md) and [Security Policy](SECURITY.md).

## Install & Documentation

- [Installation & Checksum Verification](docs/INSTALLATION.md) (signing cert SHA-256: `c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`)
- [Troubleshooting & Diagnostics](docs/TROUBLESHOOTING.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [CMF Phone 1 Physical-Device Test Plan](docs/CMF_PHONE_1_TEST_PLAN.md) *(pending — skipped prior to initial `v1.0.0` release)*
- [Google Play & F-Droid Store Prep](docs/STORE_LISTING.md)
- [Roadmap](ROADMAP.md) · [Contributing](CONTRIBUTING.md) · [Code of Conduct](CODE_OF_CONDUCT.md)

## Build from Source

Requires JDK 17, Android SDK platform 36, build tools 35.0.0, and Node 24+.

```sh
./gradlew :app:assembleRelease
node tools/test-storage.mjs
pwsh -File tools/Check-Manifest.ps1 release
```

See [AGENT_HANDOFF.md](AGENT_HANDOFF.md) and [AGENTS.md](AGENTS.md) for the CI-first build and local signing workflow.

## License

[MIT](LICENSE). Third-party dependencies retain their respective licenses.
