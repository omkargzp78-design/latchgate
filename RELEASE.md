# LatchGate v1.0 · Beta 5

## Highlights

- **Home screen widgets:** Add the **Daily Progress** ring widget or the interactive **Today's Habits** checklist widget directly from your launcher. Check off manual, health, or dev habits in one tap. Widget actions run through a non-exported receiver using immutable intents, and show a locked placeholder if encrypted storage is unavailable.
- **Per-habit streaks & contribution calendar:** Track current streak, best streak, total completions, and 30-day rate for each habit (honoring each habit's weekday schedule). Explore a GitHub-style 16-week calendar in **Insights** and a 12-week heatmap inside every habit's detail sheet. Only verifiable completions and non-grouped ledger rewards are imported from Beta 4 — past unlogged days are never fabricated.
- **Custom icons, colors, reordering & schedules:** Pick from 14 minimal icons and 8 OLED colors, schedule habits for specific weekdays, and reorder your list with drag handles or accessible up/down arrows.
- **Deep Focus mode (Pomodoro):** Switch the Today focus card to **Pomodoro** for `25/5`, `50/10`, `15/3`, or custom cycles with Pause/Resume, Skip, background reconciliation, and a full-screen OLED countdown. Completed focus cycles earn timed passes (`10m` / `15m` / `30m`).
- **OLED polish & reliability fixes:** Consistent accent theming across the entire app, overlays, and widgets; smooth animations honoring Reduced Motion; cleaner WorkManager cancellation, screen-off usage handling, midnight date rollover, safe JSON routine parsing, and smarter intercept counting.

## Upgrade & Data Safety

Install over a previous signed beta on Android 9 or later using the same release signing key. Database schema migrates safely from v1 to v2 with zero data loss and keeps all habit IDs, pass balances, rules, and encrypted storage intact. Zero internet or network permissions are requested.

## Limitations

- Physical-device regression testing and live accessibility checks remain pending.
- Past grouped-habit completions prior to Beta 5 did not store individual habit IDs and are intentionally left blank in the calendar.
- Widget refresh timing depends on launcher and Android battery policies; both widgets include a manual refresh button.
- Background focus notifications and WorkManager delivery may be delayed by OEM battery restrictions.
