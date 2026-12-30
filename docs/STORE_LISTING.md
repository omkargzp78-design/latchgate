# Store Distribution Preparation (Google Play & F-Droid)

**Status:** Draft preparation only. No store submission, legal agreement, or fee payment has been made.

## 1. Listing Copy

- **App Name:** LatchGate
- **Tagline / Short Description (<= 80 chars):**  
  `Earn your time. Own your attention. Offline habits, focus & calm app gates.`
- **Full Description:**
  LatchGate is an offline-first, OLED-black focus and habit companion for Android.

  Complete meaningful daily habits or Deep Focus Pomodoro cycles to earn break passes. When you open a distracting app, LatchGate shows a calm speed bump, typing gate, intentionality prompt, or local reality check — always keeping Master Pause and immediate exit options one tap away.

  **Key Features**
  - **Focus Spaces:** Separate schedules, timers, and per-app rules for Study, Sleep, Personal, School, and custom modes.
  - **Deep Focus & Pomodoro:** `1–180` minute countdowns, persistent across restarts, live notification controls, completion haptics, and Distraction Journal.
  - **Habits, Reward Groups & Chains:** Individual streaks, 12-week contribution heatmaps, weekday schedules, `Any X of Y` or `Complete all` reward groups, optional read-only NFC check-ins, and `WorkManager` reminders.
  - **Adaptive Friction & Reality Checks:** Local stats, gentle/direct/lighthearted/custom tones, Smart App Limits, Bedtime Mode, and Intentional App Opening prompts.
  - **Insights & Wrapped:** Daily Focus Score (`30/30/25/15`), Focus Garden, Study Dashboard, 7×24 App Launch Heatmap, Weekly Report, and Monthly Wrapped shareable on-device PNGs.
  - **6 OLED Widgets & 2 Quick Settings Tiles** with optional Widget Privacy Mode.
  - **Encrypted Local Ownership:** SQLCipher database, Android Keystore (Tink AEAD), password-protected `.latchgate` backups (PBKDF2-HMAC-SHA256 + AES-256-GCM), retention controls, and selective clearing.

  Zero internet permissions. Zero ads. Zero analytics. Zero accounts.

## 2. Google Play Policy Declarations Required Before Submission

- **AccessibilityService API (`DoomscrollAccessibilityService`):** Google Play requires a prominent in-app disclosure (implemented in `Shields.kt` and separately in `ChildProtectionUi.kt`) **plus** a Play Console declaration and demo video explaining:
  1. Short-form exit (`YouTube Shorts`, `Instagram Reels`, `Snapchat Spotlight`) via targeted player view IDs.
  2. Opt-in Child Protection (OFF by default) checking only supported browser address-bar view IDs locally in memory against one-way SHA-256 adult domain prefixes (`adult_domains.bin`). Zero URLs, messages, typed form text, or passwords are stored or transmitted.
- **Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`):** Requires justification in Play Console matching `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` (`User-enabled local foreground app usage detection for timed focus gates while screen is on`).
- **`PACKAGE_USAGE_STATS` & `SYSTEM_ALERT_WINDOW`:** Review current Google Play policy restrictions on usage-access and overlay apps prior to submission.
- **Data Safety Form:**
  - Data collected off-device: **None**
  - Data shared with third parties: **None**
  - Data encrypted in transit: **N/A (no network permissions)**
  - Users can request data deletion: **Yes (in-app Privacy & Data clears or uninstall)**
- **Target API:** Verify current Play Store minimum `targetSdkVersion` requirement at submission time (currently `targetSdk = 35`, `compileSdk = 36`).

## 3. F-Droid Readiness Notes

- **License:** MIT (`LICENSE`).
- **Anti-features:** None (no tracking, non-free network services, or ads).
- **Reproducible builds & dependencies:** All dependencies are open-source Maven artifacts (`androidx.*`, `tink-android`, `sqlcipher-android`, `room-ktx`, `work-runtime-ktx`). Verify F-Droid recipe compatibility with `sqlcipher-android` native `.so` binaries and pinned Gradle wrapper checksums before submitting an RFP/MR.
- **Signing:** F-Droid normally builds from source and signs with its own key (unless reproducible builds match the upstream signature `c31fdda3...`).

## 4. Visual Assets Status

- **Real app screenshots:** Available under `docs/screenshots/` (1080×2400 Android 15 captures with fictional `Reading` habit data).
- **Feature graphic (1024×500) & final launcher icon:** Pending owner approval of the final logo concept (`latch.xml` current padlock vs `docs/brand/latchgate.png` check-padlock vs `docs/brand/latchgate-passage.png` passage gate).
