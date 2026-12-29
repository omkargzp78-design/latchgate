# LatchGate v1.0 · Beta 9

## Highlights

- **Focus Spaces (Flagship):** Configure separate rules for `Study Mode` (4–8 PM, 50m focus), `Sleep Mode` (11 PM–7 AM overnight), `Personal` (manual, 25m), `School` (weekdays 8 AM–3 PM), or custom spaces — each with its own icon, color, timer, Sentence Gate toggle, schedule, manual override, and per-app modes (`Shielded`, `Educational use`, `30 min limit`, `Free`). Integrated live into `Monitor` while keeping Master Pause and emergency access always available.
- **Redesigned Today Screen (Nothing OS × Linear × Apple Health):** Greeting with optional name, subtle ambient OLED glow, centered Focus Score ring with weekly delta, `Deep Focus` / `Habits` stat tiles, Active Space card, primary `Start Focus Session` CTA, collapsible Morning Briefing / Evening Reflection, and swipe-to-complete routine rows with long-press shortcuts. Every section is rearrangeable and optional.
- **9 New Companion Tools:** Morning Briefing, Evening Reflection, Focus Timeline, 7×24 App Launch Heatmap, Habit Chains, Distraction Journal (inside Deep Focus & Today), Monthly Wrapped (shareable on-device `1080×1350` PNG), offline Smart Suggestions, and static Home Screen Launcher Shortcuts (`Focus`, `Spaces`, `Journal`).
- **Optional Dot-Matrix Typography:** Toggle Nothing OS-inspired wide-tracked monospace headings under `Settings → Appearance`.
- **Premium <60s Onboarding:** Animated logo sweep reveal, optional name & goals, live accent preview, starter Focus Spaces, 1-tap first habit, interactive sentence gate demo, and individually explained skippable permissions.
- **In-App Diagnostics & Recovery:** Inspect Room `v6` schema, DB size, display refresh rate (`Hz`), active Focus Space, Monitoring/Accessibility states, and permission recovery links — zero telemetry.

## Upgrade & Data Safety

Install over any previous signed beta on Android 9+ using the same release signing key. Room migrates non-destructively across `v1`–`v5 → v6`. `.latchgate` backup format `v3` includes Focus Spaces, Habit Chains, Distraction Journal, and Reflections while staying backward-compatible with Beta 7 (`v1`) and Beta 8 (`v2`). Zero internet or network permissions are requested.

## Limitations

- Physical-device testing (CMF Phone 1 120Hz scrolling, battery profile, cold-start timing, live Beta 8 → Beta 9 SQLCipher upgrade, permission revocation/recovery flow, launcher shortcuts across OEM launchers, and real NFC tags) remains pending.
- Automated verification runs on blank Android 15 cloud emulators with fictional data.
