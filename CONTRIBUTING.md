# Contributing to LatchGate

Pick a single change and explain how it affects a real routine. Open an issue before changing the permission model, database schema, or accessibility behavior.

## Local checks

Use JDK 17, Android SDK 36, build tools 35.0.0 and Node 24 or newer.

```sh
./gradlew :app:assembleDebug
node tools/test-storage.mjs
pwsh -File tools/Check-Manifest.ps1 debug
```

On Windows use `gradlew.bat`. Include the Android version, test steps, and any device-specific limitations in your pull request. For UI changes, use an emulator or a clean test profile with fictional data.

## Design and privacy

- Preserve the OLED black background, one-handed controls and clear pause and exit actions.
- Keep monitoring optional. Never block system controls or hide how to disable a feature.
- Keep personal records local. Avoid analytics SDKs and network permissions.
- Use only package names and targeted view IDs for short-form detection. Keep screen text out of logs and issues.
- Commit Room schemas and migrations together. Test upgrades without losing habits or passes.

For private security reports, follow [SECURITY.md](SECURITY.md).
