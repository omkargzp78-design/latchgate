# LatchGate beta handoff

## Build on this laptop

PowerShell from D:\Projects\LatchGate

```powershell
$env:JAVA_HOME='D:\Dev\jdk17\jdk-17.0.21.1+2'
$env:ANDROID_HOME='D:\Dev\android-sdk'
$env:GRADLE_USER_HOME='D:\Dev\.gradle'
.\gradlew.bat :app:assembleRelease "-Djava.net.preferIPv4Stack=true" "-Dorg.gradle.jvmargs=-Xmx1024m -XX:NewRatio=5 -XX:MaxMetaspaceSize=416m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -Dfile.encoding=UTF-8"
if ($LASTEXITCODE) { throw 'Build failed' }
.\tools\Check-Manifest.ps1 release
node tools/test-storage.mjs
.\tools\Sign-Local.ps1
```

Node 24+ runs the SQLite smoke checks. The release build uses a larger heap than the debug default. Run one build at a time. Avoid running an emulator alongside Gradle on 4 GB of RAM.

## Signing

Windows stores the PKCS12 and DPAPI-protected password under `%LOCALAPPDATA%\LatchGateSigning`. Protect the original certificate and arrange a secure backup of the keystore and its password before changing Windows accounts. DPAPI binds the password file to this account. Never commit signing files. The signing tool derives filenames from Gradle and writes a SHA-256 checksum. See [release procedure](AGENTS.md).

The workflow builds an unsigned artifact on manual requests. Tag builds use GitHub Actions secrets LATCH_KEYSTORE_BASE64 and LATCH_PASSWORD for alias latchgate, then create a pre-release. No signing material has been uploaded. Avoid triggering a tag build until the repo owner configures secrets. Do not upload personal data or device screenshots without review.

## Physical device checklist

- Test first launch, permission refusal, rotation, replay, reboot and encrypted database reopening. Verify upgrades with the same signing key.
- Complete two grouped goals. Confirm one reward, no duplicate after restart and reset at midnight. Compare Good App minutes with system usage.
- Test a harmless app in all four tiers, keyboard appearance, typos, paste, bailout, expiry and session renewal. Check Home, default phone, settings, system UI, installer, screen lock and emergency access remain available.
- Toggle Pause and stop monitoring. Check notification permissions and Android background restrictions. Verify the watchdog with rapid service restarts.
- Verify current short-form view IDs on each target version. Test regular video and chat views for false positives. Check social defaults, excluded apps and chart totals.
- Refresh the gallery from the published APK. The Beta 4 gallery uses Android 15 emulator screenshots from a clean profile with a sample Reading goal. The original design mockups remain in the parent folder.

## Limits

Beta 4 passed the emulator workflow. Physical-device regression and live accessibility checks remain pending. Usage history is device-dependent. Background work can be delayed. App inventory refreshes on return to the UI. The monitor snapshots eligible apps at service start, so restart monitoring after installing a new app. Health and Dev / NFC are manual. There is one daily group. Verify the accessibility disclosure and foreground-service declarations against distribution requirements before store submission.
