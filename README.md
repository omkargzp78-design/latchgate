<div align="center">

# LatchGate

**Earn a break with a habit. Pause before opening a distracting app.**

Android 9+ · Local storage · No account required

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7452ff) ![Compose](https://img.shields.io/badge/Jetpack-Compose-38bdf8) ![OLED](https://img.shields.io/badge/OLED-000000-black) ![Offline](https://img.shields.io/badge/Internet_permission-none-22c55e) ![MIT](https://img.shields.io/badge/License-MIT-lightgrey)

[**Download the signed Android beta**](https://github.com/omkargzp78-design/latchgate/releases/download/v1.0.0-beta.7/LatchGate-v1.0.0-beta.7.apk) · [Release notes and checksum](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.7) · [Changelog](CHANGELOG.md)

</div>

## Inside LatchGate

| Welcome | Today | Habits | Shields | Insights |
| :---: | :---: | :---: | :---: | :---: |
| [![Intro](docs/screenshots/beta-7/intro.png)](docs/screenshots/beta-7/intro.png) | [![Today](docs/screenshots/beta-7/today.png)](docs/screenshots/beta-7/today.png) | [![Reward groups](docs/screenshots/beta-7/habits.png)](docs/screenshots/beta-7/habits.png) | [![Shield settings](docs/screenshots/beta-7/shields.png)](docs/screenshots/beta-7/shields.png) | [![Weekly summary](docs/screenshots/beta-7/insights.png)](docs/screenshots/beta-7/insights.png) |

| Backup & Restore | Privacy & Data | Weekly Report | Reward Group Editor | Settings Hub |
| :---: | :---: | :---: | :---: | :---: |
| ![Backup and Restore](docs/screenshots/beta-7/backup.png) | ![Privacy and Data](docs/screenshots/beta-7/privacy.png) | ![Weekly Report](docs/screenshots/beta-7/weekly_report.png) | ![New reward group](docs/screenshots/beta-7/group_editor.png) | ![Settings Hub](docs/screenshots/beta-7/settings.png) |

| Deep Focus | Pomodoro | App categories | Adaptive & Reality Check | Reality check |
| :---: | :---: | :---: | :---: | :---: |
| ![Deep Focus 180m](docs/screenshots/beta-7/deep_focus.png) | ![Pomodoro presets](docs/screenshots/beta-7/pomodoro.png) | ![App categories](docs/screenshots/beta-7/categories.png) | ![Adaptive Friction studio](docs/screenshots/beta-7/adaptive_studio.png) | ![Personalized reality check](docs/screenshots/beta-7/reality_check.png) |

| Habit editor & NFC | Habit streaks | Focus & consistency | Screen time & balance | Pass wallet |
| :---: | :---: | :---: | :---: | :---: |
| ![Habit editor](docs/screenshots/beta-7/habit_editor.png) | ![Per-habit streaks](docs/screenshots/beta-7/habit_detail.png) | ![Focus minutes and habit calendar](docs/screenshots/beta-7/calendar.png) | ![Usage balance and screen time](docs/screenshots/beta-7/screen_time.png) | ![Pass wallet](docs/screenshots/beta-7/wallet.png) |

| Quick Focus | Typing gate | Keyboard closed |
| :---: | :---: | :---: |
| ![Focus presets](docs/screenshots/beta-7/focus.png) | ![Sentence test](docs/screenshots/beta-7/sentence_gate.png) | ![Exit button above navigation](docs/screenshots/beta-7/gate_without_keyboard.png) |

Captured from the [signed Beta 7 APK on Android 15](https://github.com/omkargzp78-design/latchgate/actions/runs/52452532982) using a sample Reading habit on a clean emulator.

## Find an app quickly

In Shields or Good Apps, try `clac` for Calculator or `yt` for YouTube. Suggestions update as you type, entirely on your phone. Tap a name in Shields to choose its tier, category or adaptive override.

<img src="docs/screenshots/beta-7/search.png" width="250" alt="Beta 7 suggests Clock while the search field contains clok">

## Install the Android beta

Use the signed APK on Android 9 or later. A previous debug install uses a different signature. Uninstalling it erases its local data. Keep the same release signing key for updates.

1. Open LatchGate and swipe through the introduction. All special access is optional. Replay the permission setup from **Today** or **Settings → General**.
2. Use **Habits → + Habit** to choose a timer, usage goal or manual check-in, customize its icon, color and weekday schedule, assign it to a **Reward group**, optionally link a read-only **NFC tag** (hashed UID only; manual check-in always remains available), and configure **Reminders** (`WorkManager`, zero exact-alarm permissions). Use **+ Group** to create multiple `Any X of Y` or `Complete all` reward groups (`10/15/20/30/45m` pass). Reorder goals with **Reorder**, and tap any habit to view its streak and 12-week heatmap.
3. In **Today**, expand quick focus for a 1–180 minute session with an optional intention label, switch to **Pomodoro** for **Deep Focus** cycles (`25/5`, `50/10`, `90/20`, `15/3` or custom) with Pause/Resume, Skip, live chronometer notification and optional auto-shield activation, or tap a habit. Tap the pass balance to review available minutes, active sessions and recent transactions. Pin any of the **6 OLED home screen widgets** (`Daily Progress` 2×2, `Today's Habits` 4×2, `Focus Timer` 4×1, `Shield Status` 2×1, `Habit Calendar` 4×2, `Pass Wallet` 2×2) plus `Start focus` and `LatchGate shields` Quick Settings tiles.
4. In **Shields**, try the sentence test, organize apps with **Categories** (bulk friction rules that preserve individual overrides), and configure **Adaptive** thresholds, break cooldown decay and **Reality Check** tones (`Gentle`, `Direct`, `Lighthearted`, `Custom`). Tap a tier to set Habit + Gate, Sentence Only, 3s Bump, Adaptive or Free. WhatsApp and WhatsApp Business start excluded. The default dialer and system apps stay outside the gate list.
5. In **Settings** (accessible from **Today** or **Shields**), explore all 10 sections: **General**, **Appearance**, **Habits**, **Focus**, **Shields**, **Notifications** (including overnight quiet hours), **Widgets** (including **Widget Privacy Mode**), **Privacy & Data** (encrypted DB size, counts, retention windows from `7 days` to `Keep forever`, selective history clearing that preserves pass balances), **Backup & Restore** (password-protected `.latchgate` export/import via Android's file picker), and **About LatchGate**.
6. In **Insights**, review the **Weekly summary**, tap **Report →** for the full **Weekly Report** (with optional on-device shareable PNG image and app-name hiding), and inspect measured 7d/30d **Focus minutes**, **Habit consistency**, the 16-week **Habit calendar**, **Usage balance**, and 7-day / 30-day **Screen time** estimates.
7. Grant Usage access for foreground events and app goals. Display over other apps enables gates. Optional Accessibility detects selected short-video views and presses Back without reading screen text or typed content.

## Make a routine

| Schedules | Morning routine | Screen time | Settings · Shields |
| :---: | :---: | :---: | :---: |
| ![Schedules](docs/screenshots/beta-7/schedules.png) | ![Routine editor](docs/screenshots/beta-7/routine_editor.png) | ![Screen time](docs/screenshots/beta-7/screen_time.png) | ![Settings shields section](docs/screenshots/beta-7/settings_shields.png) |

In **Shields → Schedules**, choose Study, Bedtime, Morning or Weekend. Set the start and end, select weekdays and apps, then choose a gate. Overnight schedules use the weekday when they start. The first matching schedule wins. Outside those hours the app’s regular rule applies. Master Pause still wins over every schedule.

In **Settings → Shields**, turn on the optional floating countdown pill and **Ask why before entry**. Screen time estimates come from Android foreground events and are labeled separately from LatchGate's directly measured focus and habit records.

## How gates work

Spend the shortest available pass, or type for five minutes when the bank is empty. The typing gate checks each character and highlights mistakes. Choose live stats, reality check, mild self-roast or your own wording. Adaptive escalation changes the first two attempts to a three-second pause, adds a second sentence after five attempts, and shows a personalized reality check at eleven or more — lowering friction gently after intentional breaks. Master Pause and immediate exit always remain available.

## Local data and privacy

Zero internet or network-state permissions, ads, analytics SDKs, telemetry, or cloud backups (`allowBackup="false"`). SQLCipher encrypts Room (`v4`, non-destructive migrations from `v1`/`v2`/`v3`) using a random 256-bit secret. A Tink AEAD backed by an Android Keystore AES-256-GCM key encrypts that secret and preferences in DataStore. Portable `.latchgate` backups use PBKDF2-HMAC-SHA256 (210k rounds) and AES-256-GCM via Android's Storage Access Framework without exporting Keystore keys, raw DB keys, or signing material. All action receivers and the report `FileProvider` are strictly `exported="false"`.

## Build

Use JDK 17, Android SDK platform 36 and build tools 35.0.0. Run `./gradlew assembleDebug` or `./gradlew assembleRelease` (or trigger `.github/workflows/release.yml` on GitHub Actions on low-memory machines). See [handoff](AGENT_HANDOFF.md), [release procedure](AGENTS.md), and [beta limitations](RELEASE.md).

## Get involved

[Roadmap](ROADMAP.md) · [Report a bug or suggest a feature](https://github.com/omkargzp78-design/latchgate/issues/new/choose) · [Contribution guide](CONTRIBUTING.md) · [Private security reports](SECURITY.md)

## License

[MIT](LICENSE). Third-party dependencies retain their respective licenses.
