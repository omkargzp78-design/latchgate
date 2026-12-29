# LatchGate beta handoff

## Current Baseline

- **Target release:** `v1.0.0-beta.9` (`versionCode = 9`, Room schema `v6`)
- **Published prior release:** `v1.0.0-beta.8` (`versionCode = 8`, Room schema `v5`)
- **Signing cert SHA-256 fingerprint:** `c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`
- **Database migrations:** `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`, `MIGRATION_5_6` (all non-destructive; schemas `1.json`–`6.json` committed under `app/schemas/com.omkar.latchgate.GateDatabase/`)
- **Exported components:** `MainActivity`, system-bound `DoomscrollAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`), `FocusTileService` & `ShieldsTileService` (`BIND_QUICK_SETTINGS_TILE`), and 6 widget providers (`ProgressWidget`, `ChecklistWidget`, `FocusTimerWidget`, `ShieldStatusWidget`, `HabitCalendarWidget`, `PassWalletWidget`).
- **Strictly non-exported helpers:** `Monitor`, `WidgetActionReceiver`, `FocusActionReceiver`, `ReminderActionReceiver`, and `androidx.core.content.FileProvider` (`${applicationId}.reports`).

## Build & Verify (CI-First on 4 GB Laptop)

On the Intel Pentium 4417U / 4 GB RAM laptop, run heavy Gradle builds and emulator smoke tests on **GitHub Actions** (`.github/workflows/release.yml` via `workflow_dispatch`), never a local emulator or concurrent Gradle builds:

```powershell
# Fast local checks (zero Gradle memory footprint)
node tools/test-storage.mjs
```

CI runs `:app:assembleRelease`, `./tools/Check-Manifest.ps1 release`, `node tools/test-storage.mjs`, `SearchTest.java`, `Beta4Test.java`, `Beta5Test.java`, `Beta6Test.java`, `Beta7Test.java`, `Beta8Test.java`, `Beta9Test.java`, and blank Android 15 emulator smoke tests (`python3 tools/screenshots.py`) using an ephemeral throwaway keystore deleted immediately after signing on the runner.

## Local Signing

Windows stores the PKCS12 keystore and DPAPI-protected password under `%LOCALAPPDATA%\LatchGateSigning`. Never inspect, copy, or commit signing files or secrets.

1. Download the `unsigned-release` artifact from the passing CI run matching the exact target commit SHA to `app/build/outputs/apk/release/app-release-unsigned.apk`.
2. Sign and verify locally:

```powershell
. D:\Dev\env.ps1
.\tools\Sign-Local.ps1
```

3. Verify `zipalign -c 4`, `aapt2 dump badging` (`com.omkar.latchgate`, `versionCode`, `versionName`), `aapt2 dump permissions` (zero `INTERNET`/`ACCESS_NETWORK_STATE`), and `apksigner verify --print-certs` (must match SHA-256 fingerprint above).
4. Follow [AGENTS.md](AGENTS.md) to publish via `gh release create`, verify both assets byte-for-byte against local files, fetch tags, and run `.github/workflows/screenshots.yml` against the published tag.

## Physical Device Checklist (Pending)

- Install over a previous signed beta using the same release signing key; verify Room `v3 → v4` SQLCipher upgrade preserves habits, completions, pass ledger, rules, groups, and settings.
- Export and restore a password-protected `.latchgate` backup across a fresh install; verify wrong password rejection, preview counts, optional impulse inclusion, and rollback safety.
- Test optional NFC tag linking and check-in on NFC-capable hardware (read-only UID hash, debounce, daily dedup, manual fallback).
- Test multiple reward groups (`Any X of Y` and `Complete all`) and verify no duplicate reward after restart or midnight rollover.
- Test `WorkManager` habit reminders with snooze/skip/done actions, overnight quiet hours, reboot, and timezone changes.
- Pin and resize all 6 widgets; toggle **Widget Privacy Mode** and verify sensitive text is hidden.
- Test Weekly Report PNG share via Android's share sheet (both with and without app names hidden).
- Verify Quick Settings tiles, short-form auto-exit view IDs, Master Pause, Monitor foreground stability, CMF Phone 1 120Hz OLED scrolling, TalkBack labels, landscape mode, and large font scaling.

## Known Limits

- Physical-device validation has not yet been performed; automated checks run on blank Android 15 cloud emulators with fictional data.
- `WorkManager` habit reminders avoid exact-alarm permissions and may be deferred slightly by OEM Doze policies.
- Android `UsageStatsManager` history is device-dependent and labeled as estimates.
- `Monitor` refreshes the eligible app inventory periodically on `ACTION_SCREEN_ON` (every 5 minutes); newly installed apps may take up to a few minutes to appear without restarting monitoring.
- Verify accessibility and foreground-service declarations before any public store submission.
