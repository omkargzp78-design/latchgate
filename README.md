<div align="center">

# LatchGate

**Earn a break with a habit. Pause before opening a distracting app.**

Android 9+ · Local storage · No account required

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7452ff) ![Compose](https://img.shields.io/badge/Jetpack-Compose-38bdf8) ![OLED](https://img.shields.io/badge/OLED-000000-black) ![Offline](https://img.shields.io/badge/Internet_permission-none-22c55e) ![MIT](https://img.shields.io/badge/License-MIT-lightgrey)

[**Download the signed Android beta**](https://github.com/omkargzp78-design/latchgate/releases/download/v1.0.0-beta.6/LatchGate-v1.0.0-beta.6.apk) · [Release notes and checksum](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.6) · [Changelog](CHANGELOG.md)

</div>

## Inside LatchGate

| Welcome | Today | Habits | Shields | Insights |
| :---: | :---: | :---: | :---: | :---: |
| [![Intro](docs/screenshots/beta-6/intro.png)](docs/screenshots/beta-6/intro.png) | [![Today](docs/screenshots/beta-6/today.png)](docs/screenshots/beta-6/today.png) | [![Habit groups](docs/screenshots/beta-6/habits.png)](docs/screenshots/beta-6/habits.png) | [![Shield settings](docs/screenshots/beta-6/shields.png)](docs/screenshots/beta-6/shields.png) | [![Weekly summary](docs/screenshots/beta-6/insights.png)](docs/screenshots/beta-6/insights.png) |

| Deep Focus | Pomodoro | App categories | Adaptive & Reality Check | Reality check |
| :---: | :---: | :---: | :---: | :---: |
| ![Deep Focus 180m](docs/screenshots/beta-6/deep_focus.png) | ![Pomodoro presets](docs/screenshots/beta-6/pomodoro.png) | ![App categories](docs/screenshots/beta-6/categories.png) | ![Adaptive Friction studio](docs/screenshots/beta-6/adaptive_studio.png) | ![Personalized reality check](docs/screenshots/beta-6/reality_check.png) |

| Habit editor | Habit streaks | Focus & consistency | Screen time & balance | Pass wallet |
| :---: | :---: | :---: | :---: | :---: |
| ![Habit editor](docs/screenshots/beta-6/habit_editor.png) | ![Per-habit streaks](docs/screenshots/beta-6/habit_detail.png) | ![Focus minutes and habit calendar](docs/screenshots/beta-6/calendar.png) | ![Usage balance and screen time](docs/screenshots/beta-6/screen_time.png) | ![Pass wallet](docs/screenshots/beta-6/wallet.png) |

| Quick Focus | Typing gate | Keyboard closed |
| :---: | :---: | :---: |
| ![Focus presets](docs/screenshots/beta-6/focus.png) | ![Sentence test](docs/screenshots/beta-6/sentence_gate.png) | ![Exit button above navigation](docs/screenshots/beta-6/gate_without_keyboard.png) |

Captured from the [signed Beta 6 APK on Android 15](https://github.com/omkargzp78-design/latchgate/actions/runs/52215944963) using a sample Reading habit on a clean emulator.

## Find an app quickly

In Shields or Good Apps, try `clac` for Calculator or `yt` for YouTube. Suggestions update as you type, entirely on your phone. Tap a name in Shields to choose its tier, category or adaptive override.

<img src="docs/screenshots/beta-6/search.png" width="250" alt="Beta 6 suggests Clock while the search field contains clok">

## Install the Android beta

Use the signed APK on Android 9 or later. A previous debug install uses a different signature. Uninstalling it erases its local data. Keep the same release signing key for updates.

1. Open LatchGate and swipe through the introduction. All special access is optional. Replay the permission setup from Today.
2. Use **Habits → + Habit** to choose a timer, usage goal or manual check-in, customize its icon, color and weekday schedule, and reorder goals with **Reorder**. Health and Dev / NFC are manual categories. Complete a goal for a 10, 15 or 30 minute pass. Edit a habit to change its name, icon, color or schedule; target and reward lock after completion until tomorrow. A daily group awards one 15 minute pass for two completed goals. Tap any habit to see its streak and 12-week heatmap.
3. In **Today**, expand quick focus for a 1–180 minute session with an optional intention label, switch to **Pomodoro** for **Deep Focus** cycles (`25/5`, `50/10`, `90/20`, `15/3` or custom) with Pause/Resume, Skip, live chronometer notification and optional auto-shield activation, or tap a habit. Tap the pass balance to review available minutes, active sessions and recent transactions. Timers continue across app restarts and delayed background rewards reconcile on return. You can also add the **Daily Progress** ring or **Today's Habits** checklist widgets, plus **Start focus** and **LatchGate shields** Quick Settings tiles.
4. In **Shields**, try the sentence test, organize apps with **Categories** (including bulk friction rules that preserve individual overrides), and configure **Adaptive** thresholds, break cooldown decay and **Reality Check** tones (`Gentle`, `Direct`, `Lighthearted`, `Custom`). Tap a tier to set Habit + Gate, Sentence Only, 3s Bump, Adaptive or Free. Tap Social or Excluded to change tracking. WhatsApp and WhatsApp Business start excluded. The default dialer and system apps stay outside the gate list.
5. Grant Usage access for foreground events and app goals. Display over other apps enables gates. Turn on App monitoring in Shields and allow notifications to see the countdown and Stop action. Pause suspends gates. Stop monitoring to end the foreground service.
6. Optional Accessibility detects selected short-video views and presses Back. Enable individual feeds separately. Disable the service in Android settings whenever you want. Detection is best effort and depends on the installed app version.
7. In **Insights**, review the **Weekly summary**, measured 7d/30d **Focus minutes** and session history, **Habit consistency**, the 16-week **Habit calendar**, **Usage balance** (Productive vs Neutral vs Distracting), and 7-day / 30-day **Screen time** estimates. Scrub the charts horizontally to inspect values while vertical scrolling stays smooth. The win rate compares explicit bailouts with explicit entries on socially tracked gates.

## Make a routine

| Schedules | Morning routine | Screen time | Settings |
| :---: | :---: | :---: | :---: |
| ![Schedules](docs/screenshots/beta-6/schedules.png) | ![Routine editor](docs/screenshots/beta-6/routine_editor.png) | ![Screen time](docs/screenshots/beta-6/screen_time.png) | ![Settings](docs/screenshots/beta-6/settings.png) |

In **Shields → Schedules**, choose Study, Bedtime, Morning or Weekend. Set the start and end, select weekdays and apps, then choose a gate. Overnight schedules use the weekday when they start. The first matching schedule wins. Outside those hours the app’s regular rule applies. Master Pause still wins over every schedule.

In **Shields → Settings**, turn on the optional floating countdown. Drag to reposition, tap to expand and tap again to hide until you leave. Amber starts at 90 seconds, red at 30 seconds. Vibration at 30 seconds is optional. You can also select a button accent, reduce motion, adjust feedback or review access and notifications.

Turn on **Ask why before entry** to select a reason or skip a prompt. Insights shows daily totals for accepted sessions. Screen time estimates come from Android foreground events. App switches can count as opens and missing history can lower the seven-day average. The hourly chart and sorted app list are calculated on-device while Insights is visible. Longest completed focus starts with sessions begun in Beta 4.

## How gates work

Spend the shortest available pass, or type for five minutes when the bank is empty. The typing gate checks each character and highlights mistakes. Choose live stats, reality check, mild self-roast or your own wording. Smart escalation changes the first two sentence-app attempts to a three-second pause and adds another sentence after five attempts. A speed bump offers 5, 10 or 15 minutes. The session-end prompt lets you leave or choose another session.

The sentence preview uses the same screen layout as the app and requests keyboard focus when its input is ready. Tap the sentence to reopen the keyboard.

## Local data and privacy

No internet or network-state permission, ads, analytics SDK or cloud backup. SQLCipher encrypts Room using a random 256-bit secret. A Tink AEAD backed by an Android Keystore AES-256-GCM key encrypts that secret and preferences together in DataStore. Loss of the device key can render data unrecoverable. Uninstalling deletes local records. Accessibility logic checks packages and matching view IDs without inspecting messages or typed content. The keyboard and Android system have their own privacy settings.

## Build

Use JDK 17, Android SDK platform 36 and build tools 35.0.0. Run `./gradlew assembleDebug` or `./gradlew assembleRelease`. Windows users can use `gradlew.bat`. The project defaults to a low-priority worker and in-process Kotlin compilation. R8 may need a larger heap for release builds. See [handoff](AGENT_HANDOFF.md) and [beta limitations](RELEASE.md).

## Get involved

[Roadmap](ROADMAP.md) · [Report a bug or suggest a feature](https://github.com/omkargzp78-design/latchgate/issues/new/choose) · [Contribution guide](CONTRIBUTING.md) · [Private security reports](SECURITY.md)

## License

[MIT](LICENSE). Third-party dependencies retain their respective licenses.
