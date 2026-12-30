# Troubleshooting

Check **Settings → About LatchGate → Open Diagnostics & recovery** first — it displays Room schema version, database size, display refresh rate (`Hz`), active Focus Space, Monitoring/Accessibility states, and direct recovery buttons.

## App monitoring paused itself unexpectedly

- **Cause:** LatchGate includes a fail-open safety guard (`watch("monitor")` / `watch("guard")`). If Android kills and restarts the background service twice within 10 seconds (often due to aggressive OEM RAM management), LatchGate automatically switches on **Master Pause** so you are never stuck in a restart loop.
- **Fix:** Tap **Resume** on Today/Shields (or open **Settings → Diagnostics**). On OEM phones with aggressive battery killers, consider setting LatchGate's battery usage to **Unrestricted**.

## Gates do not appear over a distracting app

1. Confirm **Master Pause** is off.
2. Confirm **App monitoring** is toggled on in **Shields**.
3. Check **Usage access** and **Display over apps** in **Diagnostics**.
4. Confirm the app is not set to **Free** inside your active **Focus Space** (Focus Spaces override regular per-app tiers when active, except Master Pause, Android Settings, launcher, and default dialer which are always excluded).
5. Newly installed apps refresh into the monitor inventory every 5 minutes when the screen turns on — toggle monitoring off and on to refresh immediately.

## Short-form auto-exit does not trigger

- Confirm **LatchGate short-form guard** is enabled in Android **Accessibility** settings and the specific toggle (YouTube Shorts, Instagram Reels, or Snapchat Spotlight) is turned on in **Shields**.
- Because LatchGate matches specific view IDs (never reading screen text), an upstream update to YouTube, Instagram, or Snapchat can occasionally rename a view ID. Please open a bug report with the app version and LatchGate version.

## Habit reminders arrive late

- LatchGate uses Android `WorkManager` to avoid requesting exact-alarm permissions. Android Doze mode and OEM battery savers may defer reminders slightly. Complete/skip/snooze actions update automatically once delivered, and quiet hours suppress alerts cleanly.

## NFC check-in is unavailable

- If your device lacks NFC hardware or NFC is disabled in Android Settings, LatchGate displays its status clearly and keeps manual check-ins working normally. LatchGate reads tag UIDs only (hashed with SHA-256) and never writes to tags or reads payment/ID cards.

## Cannot restore a `.latchgate` backup

- **Incorrect password or corrupted file:** Double-check the password. Because encryption uses PBKDF2-HMAC-SHA256 + AES-256-GCM with no server or escrow, forgotten passwords cannot be recovered.
- **Newer format version:** Update LatchGate to the latest release before restoring. Older backups (`v1` Beta 7, `v2` Beta 8) remain compatible with `v3`.

## Screen time shows "No data" or differs from Digital Wellbeing

- Enable **Usage access** in Android Settings. Android's `UsageStatsManager` buckets usage differently from Digital Wellbeing, so values are labeled as estimates. LatchGate's own measured metrics (focus minutes, habit check-ins, gate bailouts) come strictly from its encrypted local database.

## Child Protection did not close a restricted website

- Confirm **Child Protection → Block adult websites** is toggled **ON** (it is OFF by default), **Master Pause** is OFF, and **Accessibility** is enabled.
- Verify the domain using **Child Protection → Check a domain locally** (checks your allowlist, custom domains, imported hosts file, `.xxx`/`.adult`/`.porn`/`.sex` TLDs, and the offline `LGAB v1` database).
- Note the honest coverage limits: supported browsers only (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, DuckDuckGo, Kiwi, Vivaldi, Cromite). In-app WebViews, unsupported browsers, images/videos/DMs, and newly registered domains not in the offline database are not covered. If a legitimate site is blocked by mistake, add it under **Allowlist exceptions**.
