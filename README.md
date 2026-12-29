<div align="center">

# LatchGate

**Earn a break with a habit. Pause before opening a distracting app.**

Android 9+ · Local storage · No account required

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7452ff) ![Compose](https://img.shields.io/badge/Jetpack-Compose-38bdf8) ![OLED](https://img.shields.io/badge/OLED-000000-black) ![Offline](https://img.shields.io/badge/Internet_permission-none-22c55e) ![MIT](https://img.shields.io/badge/License-MIT-lightgrey)

[**Download the signed Android beta**](https://github.com/omkargzp78-design/latchgate/releases/download/v1.0.0-beta.8/LatchGate-v1.0.0-beta.8.apk) · [Release notes and checksum](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.8) · [Changelog](CHANGELOG.md)

</div>

## Inside LatchGate

| Welcome | Today | Habits | Shields | Insights |
| :---: | :---: | :---: | :---: | :---: |
| [![Intro](docs/screenshots/beta-8/intro.png)](docs/screenshots/beta-8/intro.png) | [![Today](docs/screenshots/beta-8/today.png)](docs/screenshots/beta-8/today.png) | [![Reward groups](docs/screenshots/beta-8/habits.png)](docs/screenshots/beta-8/habits.png) | [![Shield settings](docs/screenshots/beta-8/shields.png)](docs/screenshots/beta-8/shields.png) | [![Smart Insights](docs/screenshots/beta-8/insights.png)](docs/screenshots/beta-8/insights.png) |

| Daily Focus Score | Focus Garden | Study Dashboard | Achievements | Bedtime Mode |
| :---: | :---: | :---: | :---: | :---: |
| ![Daily Focus Score](docs/screenshots/beta-8/focus_score.png) | ![Focus Garden](docs/screenshots/beta-8/focus_garden.png) | ![Study Dashboard](docs/screenshots/beta-8/study_dashboard.png) | ![Achievements](docs/screenshots/beta-8/achievements.png) | ![Bedtime Mode](docs/screenshots/beta-8/bedtime.png) |

| Smart App Limits | Intentional Opens | Settings · Personalization | Backup & Restore | Privacy & Data |
| :---: | :---: | :---: | :---: | :---: |
| ![Smart App Limits](docs/screenshots/beta-8/app_limits.png) | ![Intentional Opens](docs/screenshots/beta-8/intentions.png) | ![Settings Hub](docs/screenshots/beta-8/settings.png) | ![Backup and Restore](docs/screenshots/beta-8/backup.png) | ![Privacy and Data](docs/screenshots/beta-8/privacy.png) |

| Deep Focus | Weekly Report | Reward Group Editor | App categories | Adaptive & Reality Check |
| :---: | :---: | :---: | :---: | :---: |
| ![Deep Focus 180m](docs/screenshots/beta-8/deep_focus.png) | ![Weekly Report](docs/screenshots/beta-8/weekly_report.png) | ![New reward group](docs/screenshots/beta-8/group_editor.png) | ![App categories](docs/screenshots/beta-8/categories.png) | ![Adaptive Friction studio](docs/screenshots/beta-8/adaptive_studio.png) |

| Habit editor & NFC | Habit streaks | Focus & consistency | Screen time & balance | Pass wallet |
| :---: | :---: | :---: | :---: | :---: |
| ![Habit editor](docs/screenshots/beta-8/habit_editor.png) | ![Per-habit streaks](docs/screenshots/beta-8/habit_detail.png) | ![Focus minutes and habit calendar](docs/screenshots/beta-8/calendar.png) | ![Usage balance and screen time](docs/screenshots/beta-8/screen_time.png) | ![Pass wallet](docs/screenshots/beta-8/wallet.png) |

| Quick Focus | Typing gate | Keyboard closed | Reality check |
| :---: | :---: | :---: | :---: |
| ![Focus presets](docs/screenshots/beta-8/focus.png) | ![Sentence test](docs/screenshots/beta-8/sentence_gate.png) | ![Exit button above navigation](docs/screenshots/beta-8/gate_without_keyboard.png) | ![Personalized reality check](docs/screenshots/beta-8/reality_check.png) |

Captured from the [signed Beta 8 APK on Android 15](https://github.com/omkargzp78-design/latchgate/actions/runs/52514167198) using a sample Reading habit on a clean emulator.

## Find an app quickly

In Shields or Good Apps, try `clac` for Calculator or `yt` for YouTube. Suggestions update as you type, entirely on your phone. Tap a name in Shields to choose its tier, category or adaptive override.

<img src="docs/screenshots/beta-8/search.png" width="250" alt="Beta 8 suggests Clock while the search field contains clok">

## Install the Android beta

Use the signed APK on Android 9 or later. A previous debug install uses a different signature. Uninstalling it erases its local data. Keep the same release signing key for updates.

1. Open LatchGate and swipe through the introduction. All special access is optional. Replay the permission setup from **Today** or **Settings → General**.
2. In **Today**, view your **Daily Focus Score** (transparent `30/30/25/15` weighting that reweights missing sources automatically — tap for the 7-day history, goal stepper, or disable toggle), start a **Quick** or **Pomodoro** focus session (`1–180m`), or jump into **Garden** (original Compose Canvas plants that never die), **Study** (custom subjects, daily/weekly goals, session notes, 28-day heatmap), or **Badges** (7 optional non-punitive achievements). Reorder or hide Today sections under **Settings → Today dashboard**.
3. Use **Habits → + Habit** to choose a timer, usage goal or manual check-in, customize its icon, color and weekday schedule, assign it to a **Reward group**, optionally link a read-only **NFC tag** (hashed UID only; manual check-in always remains available), and configure **Reminders** (`WorkManager`, zero exact-alarm permissions). Use **+ Group** to create multiple `Any X of Y` or `Complete all` reward groups (`10/15/20/30/45m` pass).
4. In **Shields**, configure **Smart App Limits** (optional weekday/weekend daily & weekly budgets with historical suggestions requiring explicit approval), **Bedtime Mode** (per-weekday overnight schedules, wind-down lead time, optional dimmed OLED interface, emergency apps kept accessible), **Intentions** (review/delete locally stored app-opening reasons & optional `5/10/15m` nudge durations), **Categories**, **Adaptive**, **Schedules**, and the sentence test.
5. In **Settings**, explore all 10+ sections including 6 OLED accents (`Emerald`, `Ocean`, `Purple`, `Amber`, `Mono`, validated `Custom` hex), animation intensity (`Standard`, `Subtle`, `Off`), compact/comfortable card density, **Widget Privacy Mode**, **Privacy & Data** (encrypted DB size, counts, retention `7d`–`Keep forever`, selective clears), and **Backup & Restore** (password-protected `.latchgate` format `v2`, backward-compatible with Beta 7 `v1` backups).
6. In **Insights**, review the **Weekly summary**, offline **Smart Insights** (peak distraction hours, daily vs 7d average, reopened apps, focus consistency trends, honest empty states), **Report →** (full Weekly Report with optional on-device shareable PNG), measured **Focus minutes**, **Habit consistency**, 16-week **Habit calendar**, **Usage balance**, and Android **Screen time** estimates.
7. Pin any of the **6 OLED home screen widgets** (`Daily Progress` 2×2, `Today's Habits` 4×2, `Focus Timer` 4×1, `Shield Status` 2×1, `Habit Calendar` 4×2, `Pass Wallet` 2×2) plus `Start focus` and `LatchGate shields` Quick Settings tiles.

## Make a routine

| Schedules | Morning routine | Screen time | Settings · Shields |
| :---: | :---: | :---: | :---: |
| ![Schedules](docs/screenshots/beta-8/schedules.png) | ![Routine editor](docs/screenshots/beta-8/routine_editor.png) | ![Screen time](docs/screenshots/beta-8/screen_time.png) | ![Settings shields section](docs/screenshots/beta-8/settings_shields.png) |

In **Shields → Schedules**, choose Study, Bedtime, Morning or Weekend. Set the start and end, select weekdays and apps, then choose a gate. Overnight schedules use the weekday when they start. The first matching schedule wins. Outside those hours the app’s regular rule applies. Master Pause still wins over every schedule.

## How gates work

Spend the shortest available pass, or type for five minutes when the bank is empty. The optional **Intentional App Opening** gate offers quick reasons (`Reply to someone`, `Study or research`, `Check something specific`, `Entertainment`, `Just opening out of habit`) and optional planned durations (`5/10/15m`) with gentle `WorkManager` check-ins. Adaptive escalation adjusts friction based on daily opens and intentional breaks — Master Pause and immediate exit always remain available.

## Local data and privacy

Zero internet or network-state permissions, ads, analytics SDKs, telemetry, cloud AI, or cloud backups (`allowBackup="false"`). SQLCipher encrypts Room (`v5`, non-destructive upgrades from `v1`/`v2`/`v3`/`v4`) using a random 256-bit secret protected by Android Keystore Tink AEAD in DataStore. Portable `.latchgate` backups (`v2`, backward-compatible with `v1`) use PBKDF2-HMAC-SHA256 (210k rounds) and AES-256-GCM via Android's Storage Access Framework without exporting Keystore keys, raw DB keys, or signing material. All action receivers and the report `FileProvider` are strictly `exported="false"`.

## Build

Use JDK 17, Android SDK platform 36 and build tools 35.0.0. Run `./gradlew assembleDebug` or `./gradlew assembleRelease` (or trigger `.github/workflows/release.yml` on GitHub Actions on low-memory machines). See [handoff](AGENT_HANDOFF.md), [release procedure](AGENTS.md), and [beta limitations](RELEASE.md).

## Get involved

[Roadmap](ROADMAP.md) · [Report a bug or suggest a feature](https://github.com/omkargzp78-design/latchgate/issues/new/choose) · [Contribution guide](CONTRIBUTING.md) · [Private security reports](SECURITY.md)

## License

[MIT](LICENSE). Third-party dependencies retain their respective licenses.
