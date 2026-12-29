# CMF Phone 1 (Android 15) — 7-Day Physical-Device Test Plan

**Status:** **NOT YET EXECUTED** (skipped by owner request for initial `v1.0.0` publication; automated verification ran exclusively on blank Android 15 cloud emulators with fictional data).

Use this checklist whenever a CMF Phone 1 (or any physical Android 15 device) is available. Never inspect unrelated apps, messages, photos, or contacts during testing.

## Pre-Test Setup
- [ ] Verify APK SHA-256 checksum and signing certificate fingerprint (`c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`).
- [ ] If upgrading from a previous beta (`beta.1`–`beta.9`), export a password-protected `.latchgate` backup first, then install directly over the existing app and verify all data survived.
- [ ] Record Android version, Nothing OS build number, refresh rate setting (60/90/120 Hz), and LatchGate version.

## Day 1 — Install, Onboarding & Diagnostics
- [ ] Onboarding finishes in under 60 seconds (excluding system permission screens); skip flow works cleanly.
- [ ] Optional permissions (Usage access, Display over apps, Notifications, Accessibility) explain clearly and return cleanly after granting/denying.
- [ ] **Settings → Diagnostics** shows Room `v6`, valid DB size, expected display `Hz`, zero network permissions.
- [ ] Cold startup feels snappy (target `< 1.5 s`; record subjective & `am start -W` result without fabricating).

## Day 2 — 120 Hz OLED UI, Accessibility & Orientation
- [ ] Smooth scrolling at 120 Hz across Today, Habits, Shields (app list search), Insights, Focus Spaces, and Settings.
- [ ] Test **Landscape orientation**, **Largest system font scale**, **TalkBack** focus traversal, **gesture navigation** insets, and **Reduced Motion**.
- [ ] Toggle Nothing OS **dot-matrix headings** and all 6 OLED accent presets (including custom hex).

## Day 3 — Focus Spaces, Gates & Short-Form Guard
- [ ] Verify `Study Mode` (4–8 PM), `Sleep Mode` (11 PM–7 AM overnight), `Personal` (manual), and `School` (weekdays 8 AM–3 PM).
- [ ] Verify manual override beats schedule; **Master Pause**, Android Settings, launcher, and dialer always remain accessible.
- [ ] Test Sentence Gate keyboard focus/IME resizing, 3s speed bump, Reality Check stats accuracy, Intentional App Opening reminders, and exit button.
- [ ] Test YouTube Shorts, Instagram Reels, and Snapchat Spotlight auto-exit view IDs (note any upstream view ID changes).

## Day 4 — Deep Focus, Habits, Reward Groups, Chains & NFC
- [ ] Run a Pomodoro cycle with screen off and verify notification countdown, completion haptic, pass reward dedup, and Distraction Journal capture.
- [ ] Test `Any X of Y` and `Complete all` reward groups plus Habit Chains and Focus Garden growth.
- [ ] On NFC-enabled hardware, link a read-only blank NFC tag, test duplicate-scan debounce, daily reward dedup, tag removal, and manual fallback.

## Day 5 — Widgets, Tiles, Reminders & Reports
- [ ] Pin and resize all 6 widgets; test **Widget Privacy Mode** and interactive actions.
- [ ] Test both Quick Settings tiles (`Start focus`, `LatchGate shields`).
- [ ] Test `WorkManager` reminders (snooze 10/30/60m, skip today, quiet hours, automatic suppression when completed).
- [ ] Share Weekly Report PNG & Monthly Wrapped PNG (verify `hideApp = true` hides app names).

## Day 6 — Backup Portability, Reboot & Permission Revocation
- [ ] Export `.latchgate` backup, verify wrong password fails cleanly, restore on clean profile/install, confirm record counts match.
- [ ] Reboot device: verify Focus Spaces, reminders, widgets, and encrypted data recover intact.
- [ ] Revoke Usage Access & Display over apps while monitoring is active: verify Monitor stops cleanly without crash loops and Diagnostics guides recovery.

## Day 7 — Battery, Midnight Rollover & Final Sign-Off
- [ ] Review 24-hour battery usage for LatchGate under Android Settings → Battery.
- [ ] Observe midnight rollover (`23:59 → 00:01`) and timezone shift: confirm daily habit reset without duplicate pass awards.
- [ ] Toggle Battery Saver overnight and inspect morning state.
- [ ] Record any issues under GitHub Issues with LatchGate version and Android build (never attach real personal screenshots).
