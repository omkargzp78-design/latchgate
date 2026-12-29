# LatchGate v1.0 · Beta 8

## Highlights

- **Smart Insights Engine (100% Offline):** Peak distraction hours, daily vs 7-day average trends, frequently reopened apps, focus consistency improvements, and deterministic actionable suggestions — displaying honest insufficient-data states when history is sparse.
- **Daily Focus Score (0–100):** Transparent formula (`30%` Habits, `30%` Focus goal, `25%` Screen limits, `15%` Intentional opens) with proportional reweighting when categories are unavailable, animated score ring, breakdown sheet, 7-day history bars, configurable daily focus goal, and disable toggle.
- **Smart App Limits:** Optional weekday/weekend daily and weekly minute budgets, remaining-time progress bars, historical suggested limits requiring explicit approval before applying, and emergency/system exclusions kept intact.
- **Focus Garden:** Pure Compose Canvas botanical illustrations (`Seed`, `Sprout`, `Growing`, `Mature` across 6 species) grown from real focus sessions. Plants never die on missed days — zero purchases, gambling, or guilt mechanics.
- **Study Dashboard:** Custom subjects with icons, colors, daily/weekly goals, subject-linked Pomodoro sessions, weekly share, editable session notes, and a 28-day focus heatmap.
- **Intentional App Opening:** Quick choices (`Reply to someone`, `Study or research`, `Check something specific`, `Entertainment`, `Just opening out of habit`), optional planned durations (`5/10/15m`) with gentle `WorkManager` check-in notifications, local log storage, and individual/full deletion.
- **Bedtime Mode:** Per-weekday overnight-safe schedules, wind-down lead times, optional dimmed OLED interface overlay, and selected-app restrictions preserving emergency access and Master Pause.
- **Premium Personalization & Achievements:** 6 OLED accent themes (`Emerald`, `Ocean`, `Purple`, `Amber`, `Mono`, validated `Custom` hex), animation intensity (`Standard`, `Subtle`, `Off`), compact/comfortable card density, customizable Today card order & visibility toggles, and 7 optional non-punitive milestone achievements.

## Upgrade & Data Safety

Install over any previous signed beta on Android 9+ using the same release signing key. Room migrates cleanly without destructive fallbacks (`v1 → v2 → v3 → v4 → v5`, `v2 → …`, `v3 → …`, `v4 → v5`). `.latchgate` backup format `v2` includes subjects, app budgets, session notes, and optional intentions while remaining fully backward-compatible with Beta 7 (`v1`) backups. Zero internet or network permissions are requested.

## Limitations

- Physical-device validation (including CMF Phone 1 120Hz OLED rendering, live Beta 7 → Beta 8 SQLCipher upgrade, real UsageStats budget reminders, Bedtime Mode overnight transitions, and Focus Garden/Study UX in daily use) remains pending.
- Live screen-time budget adherence (`25%` weight) is currently evaluated inside **Smart App Limits** and excluded/reweighted in the quick Today score ring until UsageStats polling is opted in directly.
- Automated verification runs on blank Android 15 cloud emulators with fictional data.
