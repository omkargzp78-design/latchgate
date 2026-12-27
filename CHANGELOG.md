# Changelog

## [1.0.0-beta.6](https://github.com/omkargzp78-design/latchgate/releases/tag/v1.0.0-beta.6) (Pending release)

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
