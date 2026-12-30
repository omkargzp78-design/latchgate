# LatchGate Architecture

LatchGate is a single-module native Android app written in **Kotlin + Jetpack Compose** targeting Android 15 (API 35) with Android 9+ (API 28) compatibility.

## High-Level Design

```text
app/src/main/java/com/omkar/latchgate/
├── Core data & crypto
│   ├── Database.kt          Room v6 (15 entities, MIGRATION_1_2..5_6, atomic transactions)
│   ├── Vault.kt             SQLCipher 256-bit DB key wrapped by Android Keystore Tink AEAD in DataStore
│   ├── BackupCrypto.kt      Portable .latchgate PBKDF2-HMAC-SHA256 (210k) + AES-256-GCM (format v3)
│   └── BackupPayload.kt     JSON backup serializer & validator (backward-compatible with v1 & v2)
├── Pure-Kotlin domain engines (tested directly on JVM via tools/*.java)
│   ├── AppSearch.kt         Offline fuzzy & alias app search ranking
│   ├── HabitStats.kt        Streaks, weekday masks, contribution heatmap, consistency %
│   ├── GroupLogic.kt        Multiple reward groups (Any X of Y / Complete all)
│   ├── ReminderLogic.kt     Quiet hours, snooze, skip, weekday schedule math
│   ├── Pomodoro.kt          Persistent timer state machine & reward dedup keys
│   ├── AdaptiveFriction.kt  Daily thresholds, cooldown reduction, per-app overrides
│   ├── RealityCheck.kt      Local stats message templates (gentle/direct/lighthearted/custom)
│   ├── InsightsStats.kt     Focus summaries & usage comparison helpers
│   ├── SmartInsights.kt     Offline peak hours, reopened apps & 7-day trend detection
│   ├── FocusScore.kt        Transparent 30/30/25/15 scoring with proportional reweighting
│   ├── FocusGardenLogic.kt  Milestone plant growth (never punitive)
│   ├── AppLimitsLogic.kt    Weekday/weekend & weekly app budgets + historical suggestions
│   ├── BedtimeLogic.kt      Per-weekday overnight schedules & wind-down windows
│   ├── AchievementsLogic.kt Optional non-punitive milestone badges
│   ├── AccentLogic.kt       OLED accent hex parser & presets
│   ├── FocusSpaceLogic.kt   Focus Spaces schedules, manual override & app policy mapping
│   ├── Phase9Logic.kt       Morning Briefing, Timeline, 7×24 Heatmap, Habit Chains, Monthly Wrapped
│   ├── WeeklyReport.kt      Weekly report & factual observation generator
│   ├── ChildProtectionLogic.kt Host extraction, LGAB v1 binary hash DB, TLD & allow/block evaluation
│   └── NfcLogic.kt          SHA-256 UID hashing & scan debounce
├── Android services, receivers & surfaces
│   ├── Monitor.kt           Opt-in specialUse foreground service + Compose WindowManager gate overlay
│   ├── Guard.kt             Opt-in AccessibilityService (view-ID short-form exit + opt-in browser URL-bar domain check)
│   ├── ChildProtectionStore.kt Lazy asset/imported LGAB v1 hash loader & calm non-sensitive notification
│   ├── Reminders.kt         WorkManager habit reminders & intentional-open check-ins
│   ├── FocusNotification.kt Live ongoing focus/Pomodoro notification controls
│   ├── Tiles.kt             Quick Settings tiles (Start focus, Shields pause/resume)
│   ├── Widgets.kt           6 RemoteViews widgets + Widget Privacy Mode
│   └── NfcCheckIn.kt        Foreground read-only NFC reader mode
└── Jetpack Compose UI (OLED #000000, Material 3)
    ├── MainActivity.kt      Shell, floating nav pill, lifecycle ticks, launcher shortcut routing
    ├── Theme.kt             OLED palette, Accent presets, Dot-Matrix headings, reduced-motion tokens
    ├── Intro.kt             <60s onboarding with animated logo reveal, goals, gate demo & permissions
    ├── Habits.kt            Redesigned Today dashboard + Habits tab
    ├── Shields.kt           Shields tab + Insights tab
    ├── Gate.kt              Sentence gate, 3s bump, Reality Check, Intention picker & session-end sheet
    └── *Ui.kt / *Sheets.kt  Focused modal bottom sheets for every feature
```

## Security & Privacy Boundaries

- **Manifest:** `INTERNET` and `ACCESS_NETWORK_STATE` removed via `tools:node="remove"`; `allowBackup="false"`; `usesCleartextTraffic="false"`; `DiagnosticsReceiver` and `ProfileInstallReceiver` removed.
- **Exported components:** Strictly `MainActivity`, `DoomscrollAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`), 2 Quick Settings tiles (`BIND_QUICK_SETTINGS_TILE`), and 6 widget providers.
- **Non-exported helpers:** `Monitor`, `WidgetActionReceiver`, `FocusActionReceiver`, `ReminderActionReceiver`, and `FileProvider` (`${applicationId}.reports`).
- **Release hardening:** R8 minification, resource shrinking, and `Log.*` stripping via `-assumenosideeffects` in `proguard-rules.pro`.

## Database Schema History (Non-Destructive)

| Version | Release | Key Additions |
| --- | --- | --- |
| `v1` | Beta 1–4 | `habits`, `token_ledger`, `app_rules`, `impulse_events` |
| `v2` | Beta 5 | Habit icons/colors/order/weekdays, `habit_completions` |
| `v3` | Beta 6 | App categories/overrides/custom adaptive rules, `focus_sessions` |
| `v4` | Beta 7 | `reward_groups`, `habit_reminders`, `habits.nfcTagId` |
| `v5` | Beta 8 | `study_subjects`, `app_budgets`, `intentions_log`, session subject/note |
| `v6` | Beta 9–1.0.0 | `focus_spaces`, `habit_chains`, `distraction_journal`, `daily_reflections` |

## Verification Pipeline

Every CI run executes `:app:assembleRelease`, `tools/Check-Manifest.ps1 release`, `node tools/test-storage.mjs` (SQLite parity & `v1..v5 → v6` migrations), pure-JVM suites (`SearchTest.java`, `Beta4Test.java`–`Beta9Test.java`), and a full Android 15 (API 35) emulator walkthrough (`tools/screenshots.py`).
