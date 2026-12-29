# Installing LatchGate

**Tagline:** *Earn your time. Own your attention.*

## Requirements

- Android 9.0 (API 28) or later (tested on blank Android 15 / API 35 cloud emulators).
- No Google account, internet connection, or special hardware required (NFC is optional).

## 1. Download & Verify

Download the signed APK and `.sha256` file from the [latest GitHub release](https://github.com/omkargzp78-design/latchgate/releases/latest).

Optional integrity check before installing:

```sh
# Linux / macOS
sha256sum --check LatchGate-*.apk.sha256
```

```powershell
# Windows PowerShell
Get-FileHash .\LatchGate-*.apk -Algorithm SHA256
Get-Content .\LatchGate-*.apk.sha256
```

Optional signing certificate fingerprint check (with Android SDK `apksigner`):

```sh
apksigner verify --print-certs LatchGate-*.apk
```

Expected SHA-256 certificate digest:

```text
c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7
```

## 2. Install or Upgrade

- **Fresh install:** Open the `.apk` file on your Android device and approve installation from that source if prompted.
- **Upgrade from an earlier signed beta (`v1.0.0-beta.1`–`beta.9`):** Install directly over the existing app. Because the release signing key matches, your encrypted Room database migrates non-destructively (`v1`–`v5 → v6`) and preserves habits, streaks, passes, rules, groups, Focus Spaces, and settings.
- **Switching from a self-compiled debug build:** Debug builds use a different signature. Export an encrypted `.latchgate` backup first (if using Beta 7+), uninstall the debug build, install the signed release APK, and restore your backup.

## 3. Recommended First-Run Setup (< 1 minute)

1. Optionally enter your first name, choose focus goals, pick an OLED accent color, and leave **Starter Focus Spaces** enabled (Study, Sleep, Personal, School).
2. Pick a starter habit (or skip) and try the interactive sentence gate demo.
3. Grant only the optional permissions you want (**Usage access**, **Display over apps**, **Notifications**, **Accessibility** for short-form auto-exit). All permissions can be toggled anytime in Android Settings.
4. Open **Settings → General → Replay intro & permissions** anytime you want to revisit setup.

## 4. Store Availability Notice

LatchGate is currently distributed directly as a signed APK via GitHub Releases. Google Play and F-Droid distribution packages have not been submitted yet; see [STORE_LISTING.md](STORE_LISTING.md) for preparation status.
