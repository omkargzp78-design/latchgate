# LatchGate v1.1.0

**Earn your time. Own your attention.**

Adds an opt-in, 100% offline **Child Protection** browser domain blocker while keeping zero internet permissions, zero telemetry, and voluntary user controls (`com.omkar.latchgate`, `versionCode = 11`, Room schema `v6`).

## Highlights

- **Offline Child Protection (`Shields → Child Protection → Manage`):**
  - **Off by default** with a separate explicit privacy disclosure before enabling.
  - **64,349 hashed adult domains bundled** (`app/src/main/assets/adult_domains.bin`, `LGAB v1`, `514,808` bytes): sorted 64-bit SHA-256 prefixes built reproducibly via `tools/build-adult-db.mjs` from MIT-licensed `StevenBlack/hosts` porn-only extensions, with mainstream safe exclusions (`google.com`, `youtube.com`, `wikipedia.org`, `github.com`, `whatsapp.com`, etc.). Zero plaintext explicit domains ship in the repo or APK.
  - **Address-bar-only matching** across 16 browser package IDs (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, DuckDuckGo, Kiwi, Vivaldi, Cromite). Ignores search queries (whitespace) and focused omnibox edits.
  - **Adult TLD blocking** (`.xxx`, `.adult`, `.porn`, `.sex`), subdomain suffix matching, **custom blocked domains**, **allowlist exceptions** (always take precedence), **local hosts-file import** via Android's file picker (hashed locally with SHA-256), and a built-in **Check a domain locally** tester.
  - **Zero URL logging:** When a match closes (`Close & go Home` or `Go Back only`), LatchGate posts a calm generic notification and records only an anonymous `ADULT_SITE_BLOCKED` timestamp + browser package name.
- **Voluntary Controls Preserved:** No Parent PIN, no Device Admin, no anti-uninstall, no Settings blocking. Master Pause always wins.
- **Diagnostics & Disclosures Updated:** Added `Child Protection` status row in `Diagnostics`, updated `PRIVACY.md`, `guard_description`, Accessibility disclosure dialog, `ARCHITECTURE.md`, `TROUBLESHOOTING.md`, `STORE_LISTING.md`, `README.md`, and the website.

## Upgrade & Verification

- Install directly over `v1.0.0` or any earlier signed beta using the same signing certificate (`c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7`). Room stays cleanly at schema `v6` (`EventType.ADULT_SITE_BLOCKED` appended at the end of the enum).
- Verify checksum with `sha256sum --check LatchGate-v1.1.0.apk.sha256`.

## Known Limitations & Honest Disclosure

- **Not a visual/AI content scanner:** LatchGate does not capture screenshots (`MediaProjection`) or read page text, images, videos, or DMs.
- **Offline domain database limits:** Newly registered domains not in the offline database, in-app WebViews, and unsupported browsers are not covered. Users can add custom domains or import updated local hosts files via SAF.
- **Voluntary protection:** Without Device Admin / Family Link, a user can still pause Child Protection, revoke Accessibility, or uninstall the app.
- **Verification:** Automated CI build, manifest check (`INTERNET`/`ACCESS_NETWORK_STATE` still removed), `node tools/test-storage.mjs`, pure-JVM suites (`SearchTest`, `Beta4Test`–`Beta9Test`, `Release100Test`, `ChildProtectionTest`), and blank Android 15 (API 35) cloud emulator smoke testing. Physical-device testing remains pending per [docs/CMF_PHONE_1_TEST_PLAN.md](docs/CMF_PHONE_1_TEST_PLAN.md).
