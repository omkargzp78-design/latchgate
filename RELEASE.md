# LatchGate v1.0 · Beta 6

## Highlights

- **Deep Focus mode (1–180m):** Custom work durations up to 3 hours, new `90/20 Ultra` preset, optional intention label, radial OLED dial tick marks, animated numeric countdown, live chronometer notification (Pause/Resume/End via non-exported receiver), optional auto-shield activation that restores your prior Master Pause state when ended, completion haptics, and deduplicated session history.
- **Adaptive Friction & Break Cooldown:** Configurable local rule engine (`1–2` 3s bump, `3–5` 1 sentence, `6–10` 2 sentences, `11+` personalized reality check) with per-app threshold overrides and gradual friction decay after intentional breaks — never a hard lockout.
- **Personalized Reality Check:** Calm, honest messages from real local stats (`Gentle`, `Direct`, `Lighthearted`, and `Custom` templates with safe placeholders), omitting unavailable Usage Access minutes rather than fabricating zeros, with live preview and overlay test controls.
- **App Categories & Bulk Rules:** Organize apps into built-in or custom categories (`Productive` / `Neutral` / `Distracting`) and apply bulk friction rules while preserving individual overrides and system exclusions.
- **Advanced Insights:** Weekly Summary card, Productive vs Distracting balance bar, measured 7d/30d daily focus minutes chart with touch tooltips and recent session history, habit consistency percentages, and 30-day Android daily summary comparisons clearly distinguishing measured vs estimated metrics.
- **Android Quick Settings Tiles:** Add `Start focus` and `LatchGate shields` tiles to your Quick Settings shade, secured by `BIND_QUICK_SETTINGS_TILE` and synced live with app and focus state.

## Upgrade & Data Safety

Install over a previous signed beta on Android 9 or later using the same release signing key. Database migrates cleanly (`v1 → v2 → v3` and `v2 → v3`) preserving all habits, completions, rules, pass balances, and encrypted storage. Zero internet or network permissions are requested.

## Limitations

- Physical-device testing (including CMF Phone 1 120Hz scrolling, Quick Settings shade tile pinning, live notification chronometer, and live Beta 5 → Beta 6 SQLCipher upgrade) remains pending.
- Focus session history records sessions started in Beta 6 (prior sessions are not fabricated).
- 30-day screen-time summaries depend on Android's retained `INTERVAL_DAILY` usage history and are labeled as estimates.
