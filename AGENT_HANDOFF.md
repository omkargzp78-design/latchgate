# LatchGate release handoff

## Current Baseline

- **Release:** `v1.1.0` (`versionCode = 11`, Room schema `v6`, stable release)
- **Prior published release:** `v1.0.0` (`versionCode = 10`, Room schema `v6`)
- **Child Protection DB:** `app/src/main/assets/adult_domains.bin` (`LGAB v1`, `64,349` unique 64-bit SHA-256 prefixes, `514,808` bytes, MIT `StevenBlack/hosts` porn-only extensions via `tools/build-adult-db.mjs`; notice in `adult_domains.NOTICE.txt`)
- **Brand identity:** Ocean Blue Aperture Latch (`#0EA5E9` / `#7DD3FC`) — adaptive icon (`mipmap-anydpi-v26`), Android 13+ monochrome layer, transparent notification/tile icon (`drawable/latch.xml`), animated splash reveal (`Intro.kt`), and `docs/brand/latchgate-aperture-blue.{svg,png}`
- **Signing cert SHA-256 fingerprint:** `c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`
- **Database migrations:** `MIGRATION_1_2`..`MIGRATION_5_6` (non-destructive; schemas `1.json`–`6.json` committed under `app/schemas/com.omkar.latchgate.GateDatabase/`)
- **Exported components:** `MainActivity`, `DoomscrollAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`), `FocusTileService` & `ShieldsTileService` (`BIND_QUICK_SETTINGS_TILE`), and 6 widget providers.
- **Strictly non-exported helpers:** `Monitor`, `WidgetActionReceiver`, `FocusActionReceiver`, `ReminderActionReceiver`, and `androidx.core.content.FileProvider` (`${applicationId}.reports`).

## Build & Verify (CI-First on 4 GB Laptop)

Do not run local Android emulators or concurrent Gradle builds on the 4 GB RAM laptop. Run `node tools/test-storage.mjs` locally; use `.github/workflows/release.yml` (`workflow_dispatch`) for `:app:assembleRelease`, `./tools/Check-Manifest.ps1 release`, `node tools/test-storage.mjs`, `SearchTest.java`, `Beta4Test.java`–`Beta9Test.java`, `Release100Test.java`, and blank Android 15 emulator smoke testing (`python3 tools/screenshots.py`).

## Local Signing

Windows stores the PKCS12 keystore and DPAPI-protected password under `%LOCALAPPDATA%\LatchGateSigning`. Never inspect, copy, or commit signing files or secrets.

1. Download `app-release-unsigned.apk` from the passing CI run matching the exact target commit SHA to `app/build/outputs/apk/release/app-release-unsigned.apk`.
2. Run `. D:\Dev\env.ps1; .\tools\Sign-Local.ps1`.
3. Verify `zipalign -c 4`, `aapt2 dump badging`, `aapt2 dump permissions` (zero `INTERNET`/`ACCESS_NETWORK_STATE`), and `apksigner verify --print-certs` (SHA-256 must match above).
4. Follow [AGENTS.md](AGENTS.md) to publish via `gh release create`, verify uploaded assets byte-for-byte, fetch tags, and run `.github/workflows/screenshots.yml`.

## Physical Device Status

**Not yet executed** — skipped by owner request for initial `v1.0.0` launch. See [docs/CMF_PHONE_1_TEST_PLAN.md](docs/CMF_PHONE_1_TEST_PLAN.md) for the full 7-day real-hardware verification checklist.

## Known Limits

- Automated verification runs on blank Android 15 cloud emulators with fictional data.
- `WorkManager` reminders avoid exact-alarm permissions and may be slightly deferred under OEM Doze.
- Android `UsageStatsManager` screen-time figures are device-dependent estimates.
- `Monitor` refreshes the app inventory and cached launcher package every 5 minutes on `ACTION_SCREEN_ON`.
- Play Store / F-Droid submissions require manual declarations and review before publishing (see [docs/STORE_LISTING.md](docs/STORE_LISTING.md)).
