# Changelog

## [1.1.0](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.1.0)

Android version code 11.

- Add opt-in **Child Protection** offline adult website blocker (`Shields → Child Protection → Manage`, **OFF by default** behind a separate privacy disclosure dialog):
  - Bundled `adult_domains.bin` (`LGAB v1`, `64,349` unique one-way 64-bit SHA-256 domain prefixes, `514 KB`) built reproducibly via `tools/build-adult-db.mjs` from MIT-licensed `StevenBlack/hosts` porn-only extensions with mainstream safe exclusions — zero plaintext explicit domains in the repo or APK, zero network permissions.
  - Checks **only** supported browser address-bar view IDs (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, DuckDuckGo, Kiwi, Vivaldi, Cromite) locally in memory while unfocused so search queries are ignored.
  - Supports adult TLDs (`.xxx`, `.adult`, `.porn`, `.sex`), parent-domain matching, user custom blocked domains, allowlist exceptions (always win), local hosts-file import via Android's file picker (hashed on device), calm non-sensitive notifications, and anonymous `ADULT_SITE_BLOCKED` timeline counts (never logs or stores visited URLs/domains).
  - Preserves voluntary controls (no PIN, no Device Admin, no anti-uninstall; Master Pause always wins).
  - Add local **Check a domain locally** tester and Child Protection status row inside **Diagnostics**.
- Appends `EventType.ADULT_SITE_BLOCKED` (zero Room schema bump; Room stays at `v6`).
- Update `PRIVACY.md`, `Shields.kt` Accessibility disclosure, `strings.xml`, `docs/ARCHITECTURE.md`, `docs/TROUBLESHOOTING.md`, `docs/STORE_LISTING.md`, `README.md`, and the website with honest offline coverage limits.

## [1.0.0](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0)

Android version code 10. Official first stable public release (*"Earn your time. Own your attention."*).

- Adopt the new **Ocean Blue Aperture Latch** (`#0EA5E9` / `#7DD3FC`) vector identity across Android adaptive icons (`mipmap-anydpi-v26`), Android 13+ Material You monochrome themed icons, transparent white status-bar/tile silhouettes, animated splash reveal, README, and GitHub Pages website.
- Production-readiness audit fixes:
  - Clamp `UsageStatsManager.queryEvents` cursor (`cursor.coerceIn(now - 60_000, now)`) so clock rollbacks never pass inverted bounds.
  - Cache resolved default launcher package in `Monitor` (refreshed every 5 minutes on screen-on) and guard `unregisterReceiver`.
  - Pass `LocalDotMatrix` into `Monitor`'s `ComposeView` gate overlay.
  - Add 64-entry `LruCache<String, ImageBitmap>` to `AppIcon` to avoid repeated icon decoding during 120 Hz scrolling.
  - Add DST/timezone-safe `completedOn(habitId, dateKey)` reward deduplication check before inserting habit completions (preserving Room schema `v6`).
  - Clear password char buffer inside `BackupCrypto.deriveKey` `finally`.
  - Keep Focus Space icons visible when active instead of swapping to a checkmark badge, and fix singular/plural labels in Focus Spaces and Monthly Wrapped.
- Extend `tools/Next-Version.ps1` with `-rc.N` prerelease support and add `tools/Release100Test.java`.
- Ship complete open-source launch suite: `PRIVACY.md`, `CODE_OF_CONDUCT.md`, `docs/INSTALLATION.md`, `docs/TROUBLESHOOTING.md`, `docs/ARCHITECTURE.md`, `docs/CMF_PHONE_1_TEST_PLAN.md`, `docs/STORE_LISTING.md`, and zero-tracker OLED GitHub Pages website (`docs/index.html`).
- Includes all Phase 9 features (never published as a separate Beta 9 tag): flagship **Focus Spaces**, redesigned **Today** screen, optional Nothing OS dot-matrix typography, **Morning Briefing**, **Evening Reflection**, **Focus Timeline**, **7×24 App Launch Heatmap**, **Habit Chains**, **Distraction Journal**, **Monthly Wrapped**, **Smart Suggestions**, static launcher shortcuts, `<60s` onboarding, and in-app **Diagnostics & recovery**.
- **Verification note:** Verified on blank Android 15 (API 35) cloud emulators plus pure-JVM, storage migration (`v1`–`v5 → v6`), and manifest audits. Physical-device CMF Phone 1 testing was skipped by owner request for initial `v1.0.0` publication and remains documented as pending in `docs/CMF_PHONE_1_TEST_PLAN.md`.

## [1.0.0-beta.9] (Rolled into v1.0.0)

Never published separately; superseded directly by `v1.0.0` above.

- Add flagship **Focus Spaces** (`Study Mode`, `Sleep Mode`, `Personal`, `School`, and custom spaces) with per-space icons, colors, default focus timers, Sentence Gate toggle, overnight-safe weekday schedules, manual overrides, and per-app rules (`Shielded`, `Educational use`, `30 min limit`, `Free`) integrated directly into `Monitor`.
- Redesign **Today** screen inspired by Nothing OS, Linear, and Apple Health: greeting with optional name, subtle ambient OLED glow, centered interactive Focus Score ring with weekly delta, 2-column `Deep Focus` / `Habits` stat tiles, Active Space card, prominent `Start Focus Session` CTA, swipe-to-complete & long-press routine rows, and collapsible Morning Briefing / Evening Reflection card — every section rearrangeable and optional.
- Add optional **Nothing OS-inspired dot-matrix headings** toggle (`Settings → Appearance`).
- Add **Morning Briefing**, **Evening Reflection** (`daily_reflections`), **Focus Timeline**, **7×24 App Launch Heatmap**, **Habit Chains** (ordered morning/evening/custom routines), **Distraction Journal** (accessible directly inside Deep Focus), **Monthly Wrapped** (shareable on-device `1080×1350` PNG), and offline **Smart Suggestions**.
- Add static **Home Screen Launcher Shortcuts** (`Focus`, `Spaces`, `Journal`) via `res/xml/shortcuts.xml`.
- Upgrade **Onboarding** (`<60s` setup with animated logo reveal, optional name/goals, accent color preview, starter Focus Spaces, 1-tap first habit, live interactive sentence gate demo, and individually explained skippable permissions).
- Add in-app **Diagnostics & recovery** page (`Settings → About`) reporting Room `v6`, DB size, display refresh rate Hz, service/permission health with one-tap recovery links, and zero-network verification.
- Add Room `v5 → v6` migration (preserving `v1`–`v5` upgrade paths) and `.latchgate` backup format `v3` backward-compatible with Beta 7 (`v1`) and Beta 8 (`v2`).

## [1.0.0-beta.8](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.8)

Android version code 8.

- Add deterministic offline **Smart Insights Engine** in Insights identifying peak distraction hours, daily vs 7-day screen-time trends, frequently reopened apps, focus consistency improvements, and actionable suggestions with honest insufficient-data states.
- Add transparent **Daily Focus Score** (0–100) weighted `30%` Habits / `30%` Focus goal / `25%` Screen limits / `15%` Intentional opens with automatic proportional reweighting when a category is unavailable, animated score ring, breakdown sheet, 7-day history, configurable daily focus goal, and disable toggle.
- Add **Smart App Limits** with optional weekday/weekend daily and weekly minute budgets, remaining-time bars, historical suggested limits requiring explicit user approval, gentle reminder toggle, and full emergency/system app exclusions.
- Add **Focus Garden** with original Compose Canvas botanical illustrations (`Seed`, `Sprout`, `Growing`, `Mature` across 6 species) grown from real completed focus sessions; plants never die from missed days and there are zero purchases, gambling, or manipulative rewards.
- Add **Study Dashboard** with custom subjects (icons, colors, daily/weekly goals), subject-linked Pomodoro sessions, weekly time distribution, editable session notes, and a 28-day focus heatmap.
- Upgrade **Intentional App Opening** with quick choices (`Reply to someone`, `Study or research`, `Check something specific`, `Entertainment`, `Just opening out of habit`), optional planned session durations (`5/10/15m`) with gentle `WorkManager` check-in reminders, local `intentions_log`, and per-item/full deletion.
- Add **Bedtime Mode** with per-weekday overnight-safe bedtime/wake-up schedules, wind-down lead times, optional dimmed OLED interface overlay, and selected-app restrictions keeping emergency dialer, settings, and Master Pause accessible.
- Expand **Personalization** in Settings Hub with 6 OLED accents (`Emerald`, `Ocean`, `Purple`, `Amber`, `Mono`, and validated `Custom` hex), animation intensity (`Standard`, `Subtle`, `Off`), compact/comfortable card density, customizable Today section order, and section visibility toggles.
- Add optional non-punitive **Achievements** (`First Quiet Step`, `10/50/100` focus hours, `Steady Week`, `Goal Fulfilled`, `Calmer Rhythm`).
- Add Room `v4 → v5` migration (preserving `v1`–`v4` upgrade paths) and Backup format `v2` maintaining full backward compatibility with Beta 7 (`v1`) `.latchgate` backups.

## [1.0.0-beta.7](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.7)

Android version code 7.

- Add portable password-protected **Backup & Restore** (`.latchgate` format via Android Storage Access Framework, PBKDF2-HMAC-SHA256 210k iterations + AES-256-GCM with authenticated header AAD, optional impulse inclusion, restore preview with record counts, explicit confirmation, and transactional database rollback; never exports Keystore, DB, or signing keys).
- Add **Privacy & Data** dashboard showing encrypted DB size, table counts, encryption/network/permission/NFC status, last backup time, configurable retention (`7/30/90/180 days`, `Keep forever`), and selective clearing (impulses, focus history, usage analytics, individual habit history) preserving pass balances and reward deduplication.
- Add optional foreground **NFC habit check-ins** (hardware/enabled detection, `FLAG_READER_SKIP_NDEF_CHECK`, hashed hardware UID only, register/replace/remove tags, 3s scan debounce, haptics, daily reward dedup, zero tag writes, manual fallback always kept).
- Upgrade single daily group to **Multiple Habit Reward Groups** with custom names, icons, colors, `Any X of Y` or `Complete all` rules, configurable pass durations (`10/15/20/30/45m`), weekday schedules, progress cards, editing/deletion, and automatic legacy Group 1 preservation.
- Add optional **Smart Local Habit Reminders** powered by battery-friendly `WorkManager` (zero exact-alarm permissions) with multiple times per habit, weekday scheduling, snooze (`30m` action), skip today, automatic suppression of completed habits, overnight quiet hours, and notification channel shortcut.
- Add 4 new OLED home screen widgets (preserving Daily Progress and Today's Habits): **Focus Timer (4×1)**, **Shield Status (2×1)**, **Habit Calendar (4×2)**, and **Pass Wallet (2×2)** — plus **Widget Privacy Mode** and 600ms tap deduplication.
- Add **Weekly Productivity Report** with measured focus/Pomodoro cycles, habit rate, screen-time comparisons, most distracting apps, most productive day, longest focus, gate bailouts, passes earned/spent, factual observations gated on real data, and explicit on-device shareable PNG export via non-exported `FileProvider` (with optional hide-app-names toggle).
- Organize settings into a unified 10-section **Settings Hub** (`General`, `Appearance`, `Habits`, `Focus`, `Shields`, `Notifications`, `Widgets`, `Privacy & Data`, `Backup & Restore`, `About LatchGate`).
- Add Room `v3 → v4` migration (preserving `v1 → v2 → v3 → v4`, `v2 → v3 → v4`, and `v3 → v4`), plus reliability audit fixes (adaptive idle UI clock cadence, DST-safe `dayKey` tracking, periodic Monitor app-list refresh, overlay lifecycle owner cleanup, duplicate `safe` entry removed, accurate Pomodoro cycle counting in Weekly Report).

## [1.0.0-beta.6](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.6)

Android version code 6.

- Upgrade **Deep Focus** with 1–180 minute work durations (`90/20 Ultra` preset added), optional intention labels, radial OLED dial ticks, smooth numeric countdown transitions, live chronometer notification (with Pause/Resume/End via non-exported `FocusActionReceiver`), configurable auto-shield activation/restoration, completion haptics, and deduplicated `focus_sessions` history.
- Add configurable offline **Adaptive Friction** rule engine (default `1–2` 3s bump, `3–5` 1 sentence, `6–10` 2 sentences, `11+` personalized reality check) with per-app threshold overrides and break cooldown decay that keeps raw daily open counts honest.
- Add local **Personalized Reality Check** messages (`Gentle`, `Direct`, `Lighthearted`, `Custom` templates with safe placeholders), omitting unavailable Usage Access durations instead of fabricating `0m`, plus live preview and overlay test controls.
- Add **App Categories** (`Social`, `Entertainment`, `Productivity`, `Education`, `Communication`, `Games`, plus custom categories with Productive/Neutral/Distracting classification) and bulk friction rules preserving individual overrides and system exclusions.
- Upgrade **Insights** with Weekly Summary card, Productive vs Distracting usage balance bar, measured 7d/30d daily focus minutes chart with touch tooltips and recent session history, habit consistency percentages, and 30-day Android daily summary comparisons clearly distinguishing measured vs estimated values.
- Add Android **Quick Settings** tiles (`Start focus` and `LatchGate shields`) secured by `BIND_QUICK_SETTINGS_TILE` and synced immediately with app and focus state.
- Add Room v2 → v3 migration (plus v1 → v2 → v3 upgrade path) preserving all existing data and encrypted storage without fabricating past history.

## [1.0.0-beta.5](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.5)

Android version code 5.

- Add two interactive OLED home screen widgets: Daily Progress ring and Today's Habits checklist (with one-tap manual check-in and explicit non-exported action receiver).
- Add schedule-aware individual habit streaks (current, best, total, 30-day rate) and a per-habit detail sheet with a 12-week heatmap.
- Add a GitHub-style 16-week habit contribution calendar in Insights with tap-to-inspect daily details and honest history tracking (imports only verifiable completions and non-grouped ledger entries).
- Add custom habit icons (14 bundled minimal vector strokes), 8 OLED-calibrated habit colors, weekday scheduling (`Every day`, `Weekdays`, `Weekends`, or custom days), and habit reordering (drag handle + accessible arrow controls).
- Add Deep Focus mode with Pomodoro cycles (`25/5 Classic`, `50/10 Deep`, `15/3 Sprint`, or custom), Pause/Resume, Skip, cycle pass rewards, and full-screen OLED countdown.
- Add Room v1 → v2 migration preserving all existing habit IDs, pass balances, schedules, and encrypted storage.
- Apply selected accent color consistently across tabs, Today ring, wallet, shields, gate overlay, floating countdown, and widgets; add subtle OLED animations respecting Reduced Motion.
- Fix focus cancellation leaving pending WorkManager jobs, grouped focus badge label, phantom Good App usage during screen-off events, stale midnight date display, `reset()` edge case, unsafe routine JSON parsing, active-pass `SOCIAL_INTERCEPTED` counting, and `startForegroundService` guard.

## [1.0.0-beta.4](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.4)

Android version code 4.

- Add weekday and overnight schedules for selected apps.
- Add a movable countdown, optional 30-second vibration and skippable opening prompts.
- Show estimated foreground time, most-used apps, opens, hourly patterns and focus records.
- Review permission status and customize button color, feedback and motion in Shields.

## [1.0.0-beta.3](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.3)

Android version code 3.

- Tap your pass balance to see the wallet, active timers and transaction history.
- Set Quick Focus to 1–120 minutes. The last started duration becomes the default.
- Edit goals while keeping progress and existing rewards. Empty groups show setup instructions.
- Improve sentence keyboard timing, exit button positioning and dark-screen contrast.

## [1.0.0-beta.2](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.2)

Android version code 2.

- Rank app names as you type in Shields and the Good Apps picker. Match initials, partial names and common spelling mistakes.
- Tap a result name in Shields to edit its tier. Clear the query to reset the suggestions.

## [1.0.0-beta.1](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.1)

First Android beta, version code 1.

- Earn timed passes from daily goals and focus sessions.
- Choose a typing challenge, three-second pause or habit gate per app.
- Review hourly impulses, short-form exits and seven-day averages.
- Protect local records with SQLCipher, Android Keystore and encrypted DataStore.

See [release notes](RELEASE.md) for device limitations.
