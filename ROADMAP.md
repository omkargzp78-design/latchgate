# LatchGate roadmap

These are post-launch priorities. The [changelog](CHANGELOG.md) lists what has shipped.

## Immediate post-launch checks

- Execute the [CMF Phone 1 (Android 15) 7-day physical-device test plan](docs/CMF_PHONE_1_TEST_PLAN.md) covering real battery consumption, 120 Hz scrolling, cold-start timing, live beta upgrades, reboot recovery, overnight Doze, permission revocation, and NFC tags.
- Wire live opt-in daily screen-time budget adherence directly into the Today Focus Score ring when Usage Access is active and budgets are set.
- Verify TalkBack focus order, landscape spacing, and largest system font scale on real hardware.

## Planned (v1.1+)

- Address any real-device feedback via `v1.0.x` patch releases (using `tools/Next-Version.ps1`).
- Prepare Google Play and F-Droid submission artifacts once physical-device sign-off completes (see [docs/STORE_LISTING.md](docs/STORE_LISTING.md)).
- Optional widget theme presets and expanded Habit Chain analytics.

Proposals must keep personal data on the device, preserve immediate gate exits and Master Pause, and work without accounts or network permissions.
