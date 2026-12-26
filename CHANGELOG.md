# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [4.0.2] - 2026-12-20

### Added
- **Obsession Mode (Room v28, `MIGRATION_27_28`, `28.json`):** Added profile-isolated `obsession_profiles`, `obsession_commitments` (unique links to canonical `Task`/`Habit` records — zero duplication), `obsession_milestones`, and nullable `focus_sessions.obsessionId`. Implemented `ObsessionEngine` (transparent real-data progress, focus deduplication, deterministic trend/deadline insights, Recovery & Balance Guard), `ObsessionRepository` (transactional primary switching, pause/resume day accounting, idempotent XP/coin rewards via `XpEventEntity`), `ObsessionScreen`, and compact `ObsessionDashboardWidget` on `DashboardScreen`. Wired into `NavigationItem.OBSESSION`, `MainScreen`, `SettingsRegistry`, `SettingsScreen`, and Settings Hub.
- **Consent-Gated Sleep Inactivity Estimator (`UsageStatsSleepEstimator.kt`):** Added optional local `UsageStatsManager` inactivity gap helper (unit-tested; `PACKAGE_USAGE_STATS` is intentionally NOT declared in `AndroidManifest.xml` until an explicit in-app consent flow is wired). Always returns an unconfirmed estimate requiring user review/confirmation before saving to `sleep_logs`.
- **Room v27 Schema & Safe Migration (`MIGRATION_26_27`):** Non-destructively extended `tasks`, `habits`, and `gamification_profile` and added 8 new profile-isolated tables (`saved_task_filters`, `shopping_lists`, `shopping_items`, `focus_sessions`, `streak_freeze_transactions`, `mobile_recharges`, `sleep_logs`, `calculator_history`), exporting schema `27.json`.
- **Habits Enhancement (`HabitV402Models.kt`, `HabitV402Controls.kt`):** Added `BINARY`, `NEGATIVE`, and `MEASURABLE` habit types, target operators (`AT_LEAST`, `AT_MOST`, `EXACT`), daily progress calculation, frequency rules (`DAILY`, `X_PER_WEEK`, `SELECTED_DAYS`, `EVERY_X_DAYS`), and skip/pause streak preservation — embedded directly into `HabitsScreen`.
- **Task Management Enhancement (`TaskFilterEngine.kt`, `TaskV402Toolbar.kt`):** Added `parentTaskId` nested subtask support, `manualOrderIndex`, Smart Lists (`TODAY`, `TOMORROW`, `UPCOMING_7_DAYS`, `OVERDUE`, `NO_DATE`, `COMPLETED`), AND/OR multi-condition filter builder with saved/pinned filters (`SavedTaskFilterEntity`), sorting, grouping, and Eisenhower Matrix shortcut — embedded directly into `TasksScreen`.
- **Shopping List & Purchase Planner (`ShoppingModels.kt`, `ShoppingScreen.kt`):** Multi-list planner with categories, priorities, units, estimated/actual unit prices, partial purchases, budget remaining & over-budget warnings, summaries, filtering, sorting, reordering, and profile isolation.
- **Eisenhower Matrix & Focus Timer (`EisenhowerAndFocusModels.kt`, `EisenhowerMatrixScreen.kt`, `FocusTimerScreen.kt`):** Canonical-task 4-quadrant matrix (no duplicated tasks) with configurable rules and quadrant reassignment; Pomodoro (`25/5/15m`) & Stopwatch timer with strict mode, persisted history, and background/process-recreation-safe epoch snapshots.
- **Offline Multi-Mode Calculator Suite (`CalculatorEngine.kt`, `CalculatorScreen.kt`):** Standard/scientific expression parser (DEG/RAD, live preview, persisted history), exact age calculator (incl. leap-day birthdays), date difference (inclusive/exclusive + business days), date add/sub, overnight time duration, and chained duration math.
- **Gamification Streak Freeze & Retention (`V402Repository.kt`, `StreakFreezeRetentionCard.kt`):** Idempotent streak freeze grant/coin-redemption/consume transactions (`StreakFreezeTransactionEntity`), personal-best tracking, and configurable late-night streak saver settings — embedded directly into `GamificationScreen`.
- **Settings Hub Integration & Module Visibility (`SettingsRegistry.kt`, `SettingsScreen.kt`, `SettingsHubAndComponents.kt`):** Added all 5 v4.0.2 module destinations to `SettingsSubpage`, Settings Search Registry, and the Settings Hub ("Planners & Productivity Tools"), dynamically gated by persisted `UserPreferences.setModuleVisibility(...)` toggles.
- **Subscription Costs, Mobile Recharge & Sleep Trackers (`RechargeAndSleepModels.kt`, `RechargeAndSleepScreen.kt`):** Monthly/annual equivalent cost calculator across all billing cycles, mobile recharge tracker (`28/56/84/365` + custom validity, auto-expiry, countdown), and manual sleep log (Health Connect & UsageStatsManager remain opt-in/consent-gated).
- **Backup & Restore v28 (62 Entities):** Extended `DataExportImportManager` to export, clear, restore, and SHA-256 checksum all **62** Room v28 entities — including all v27 columns on `tasks`, `habits`, and multi-profile `gamification_profile`, rejecting v2 backups missing `metadata.checksumSha256`.

### Fixed & Hardened (EGM Review Remediation)
- **Room v29 Schema Hardening (`MIGRATION_28_29`, `29.json`):** Safely deduplicated pre-existing duplicate rows and enforced DB-level `UNIQUE` indexes on `streak_freeze_transactions(eventKey)` and `sleep_logs(profileId, dateIso)`.
- **Backup & Restore v29 Data-Loss Fix:** Export/restore now preserves all 18 v27 columns on `tasks`, `habits`, and multi-profile `gamification_profile` (with legacy single-object fallback) and rejects format-v2 backups missing `metadata.checksumSha256`.
- **Focus Timer Persistence & `obsessionId`:** Persisted epoch snapshots across rotation/background/process death, saved completion/finish writes in `NonCancellable`, refreshed `todayIso` dynamically, and added Obsession chip selector.
- **Centralized DI (`LifeOsContainer.kt`):** Eliminated duplicated inline `AppDatabase.getInstance` / `UserPreferences` / repository construction across `MainScreen`, `SettingsScreen`, `HabitsScreen`, `TasksScreen`, `GamificationScreen`, `ObsessionScreen`, `ObsessionDashboardWidget`, and `FocusTimerScreen`.
- **`PlayBillingManager` & Scheduler Fixes:** Wrapped `queryProductDetailsAsync` in `suspendCancellableCoroutine`, parsed ISO-8601 `billingPeriod` dynamically, fixed `ReminderScheduler` midnight wrap, preserved `totalPausedDays` in `ObsessionRepository.saveProfile`, and cleared dangling `focus_sessions.obsessionId` on Obsession deletion.
- **Navigation & Docs Polish:** Assigned distinct Material icons across all 16 customizable `NavigationItem` destinations, removed dormant `PACKAGE_USAGE_STATS` and redundant widget boot filters from `AndroidManifest.xml`, and synced `README.md`, `PRIVACY.md`, `LegalDocuments.kt`, and `BackupRestoreDialog.kt` to Room v29 / 62 entities / 6 themes.

### Added (Room v31 Feature Pass)
- **Calendar Daily Recurrence Dots Fix (`CalendarScreen.kt`):** Removed the bypass so everyday recurring tasks (`DAILY`, `CUSTOM/DAYS/interval=1`, `WEEKLY` with all 7 days) no longer clutter weekly/monthly calendar views with indicator dots.
- **Sleep Auto-Detect Block & Timeline Selectors (`UsageStatsSleepEstimator.kt`, `SleepRangeSelectors.kt`, `RechargeAndSleepScreen.kt`):** Added toggleable vertical **Block View** (Google Calendar-style screen-on blocks with draggable Bed/Wake handles) and horizontal **Timeline Chart View** (`RangeSlider`) to handle brief midnight wake-ups.
- **Custom Parallel Challenges (`V31Entities.kt`, `CustomChallengesSection.kt`, `ChallengeScreen.kt`):** Added `custom_challenges` table and UI selector bar allowing multiple parallel active challenges (21-day, 30-day, 75-day, or custom dates & rules).
- **Measurable Tasks & Custom `+/-` Step Presets (`TaskMeasurableControls.kt`, `TaskQuickAddSheet.kt`, `TaskAdvancedEditorSheet.kt`):** Added `tasks.customStepPresets` (e.g. `100, 250, 500` rendering matching `-X`/`+X` buttons) and full `Checkbox / Value & Unit` editing in both Quick Add and New/Edit Task sheets.
- **Habit Master Integration (`HabitsScreen.kt`, `Modals.kt`):** Embedded compact Daily Hydration and Sleep Tracker summary cards inside Habit Master (while keeping them in their original screens) and added habit type/target/unit/operator/schedule editing directly inside `HabitEditModal`.
- **Obsession Mode — Record Breaker (`V31Entities.kt`, `RecordBreakerSection.kt`, `ObsessionScreen.kt`):** Added `record_breakers` table and precision sports stopwatch (name, emoji, optional Task/Habit/Challenge link, Start/Pause/Lap/Save PR/Reset) with optional on-device Android `SpeechRecognizer` voice commands (`RECORD_AUDIO` disclosed in `PRIVACY.md` and `LegalDocuments.kt`).
- **Backup & Restore v31 (64 Entities):** Added `custom_challenges`, `record_breakers`, and `tasks.customStepPresets` to `DataExportImportManager` (`DATABASE_VERSION = 31`, `ALL_ENTITY_KEYS.size = 64`).

### Verification
- `testDebugUnitTest`: **104 suites, 830 tests, 0 failures, 0 errors, 0 skipped** (including `V31FeaturesAndMigrationUnitTest`).
- `compileDebugAndroidTestKotlin`: **PASS**
- `lintDebug`: **0 errors, 82 warnings** (43 filtered by baseline)
- `lintRelease`: **0 errors, 80 warnings** (40 filtered by baseline)
- `assembleDebug`: **PASS** (`30,677,992` bytes, SHA-256 `FE46D977ECE660A59780E2725812E062481DFA4A5CDE2FC21A539D63D17C58F6`)
- `assembleRelease`: **PASS** (`6,011,064` bytes, SHA-256 `FA2C5230EC3CB529CFF0FE90935B8D5BD7EC0942486140DAD355ADDFDFAD81E2`)
- Physical-device QA: **NOT RUN** (no device/emulator attached).
- `compileDebugAndroidTestKotlin`, `lintDebug`, `lintRelease`: **PASSED** (`0` errors, `83` warnings, `40` baseline-filtered — `66` stale baseline entries).
- `assembleDebug`: `31,477,488` bytes (`SHA-256: 012A9C52BF1AC242D96705CB552554CA8705C01DF27D89F79E38F99B9B876D03`).
- `assembleRelease` (R8): `5,937,324` bytes (`SHA-256: 7F175E52FAC4EA261AACD15F4A6A6C93B36C642E33FF84670AFBEAB5211CF5EC`).
- Physical-device / instrumentation QA: **NOT RUN** (0 attached devices; `adb` unavailable in shell `PATH`).

---

## [4.0.1] - 2026-12-19

### Added
- **Life Roadmap (Issue 17):** Life Milestones and Dreams sections integrated into Multi-Horizon Planning (Monthly/Yearly views, project/plan links, explicit dream conversion, Room v25).
- **Glossary & Learning Planner Foundation (Issue 11):** Redesigned Glossary without strike-through on purchased items, plus independent learning categories (DSA, Formulas, Mathematics, Programming, Technical Concepts, custom) and practice entry points (Room v24).
- **Scheduled Productivity Reports (Issue 18):** Automated Daily, Weekly, Monthly, Quarterly, and Yearly local reports computed solely from persisted user data with WorkManager delivery, notification channel health, and safe expiry cleanup (Room v26).
- **Sleep Schedule & Hydration Target (Issue 14):** Optional profile-scoped bedtime (`LifeTimePickerField`) and daily hydration target (mL) during onboarding, profile creation, and Profile Settings.
- **Per-Project Completion Sounds & Footer Navigation (Issue 09):** Per-project audio feedback catalog (`Room` v23) and Quick Add footer navigation.

### Fixed
- **Release Metadata & Hardening (`AUD-01`, `PERF-01`):** Updated build version to `4.0.1` (`versionCode = 40001`), synced Settings/Backup metadata dynamically, and enabled release R8 minification & resource shrinking with verified ProGuard rules.
- **Backup & Restore Completeness (`AUD-03`):** Expanded JSON Backup v2 export, delete, restore, and SHA-256 verification to all 51 Room entities including Shift Planner (`shifts`, `shift_rotations`, `shift_assignments`), Give & Get (`give_get_transactions`), and Profile Security (`profile_security`).
- **Home-Screen Widget Profile Isolation & Boot Recovery (`AUD-04`, `DEF-04`, `AUD-05`):** Enforced per-widget profile isolation across Subscriptions, Smart Trackers, Quick Reminders actions, and profile hydration goals, plus safe reboot/package-replace broadcast whitelisting and widget refreshes.
- **Reset Data & Real-Data Analytics (`ISS-05`, `ISS-08`):** Removed startup/widget mock seeding, enforced profile-scoped `water_logs` (Room v22), and added reset coverage for Glossary/Learning Planner, Scheduled Reports, and MCP Bridge data.
- **Security, Privacy & Entitlements (`MON-01`, `AUD-02`, `AUD-08`):** Gated debug-only Lifetime secret to `BuildConfig.DEBUG`, replaced main-thread `runBlocking` unlock calls with coroutine state, added warm notification `onNewIntent` routing, and corrected UI/legal backup encryption and permission disclosures.

---

## [1.0.0-rc.1] - 2026-10-18

### Added
- **Task Completion Feedback System:**
  - Synthesized on-device 180ms harmonic chime (880 Hz + 1320 Hz + 1760 Hz with attack/decay envelope) stored in cache and played via `SoundPool`.
  - Native haptic feedback using `VibrationEffect` (`EFFECT_CLICK` / one-shot vibration).
  - Animated completion circle (`TaskCompletionCircle`) with spring checkmark appearance and pulse scale.
  - Granular Settings toggles for Completion Sound, Completion Vibration, and Completion Animation backed by DataStore.
  - Rapid-tap debouncing (<150ms) to prevent duplicate audio/haptic triggers.
- **Axial Honeycomb Hexagonal Geometry & Touch Drag-and-Drop:**
  - True pointy-top axial geometry: $x = H_{\text{step}}(q + r/2)$, $y = V_{\text{step}}r$ with configurable cell padding.
  - Inverse coordinate mapping (`pixelToAxial`) using hexagonal cube-coordinate rounding.
  - Touch-based long-press drag-and-drop customization using `detectDragGesturesAfterLongPress`.
  - Visual elevation, scale pulse, and candidate drop target highlighting.
  - Swapping and movement persistence in Room database.
  - Support for 7 layout templates: Standard Honeycomb, Pyramid, Diamond, Heart, Snake, Zigzag, and Freeform.
- **UI Polish:**
  - Horizontal scrolling `LazyRow` habit strip on Dashboard to accommodate any number of habits without truncation.
  - Balanced `Modifier.weight(1f)` constraint on Calendar task lists to prevent scroll-trapping in Week and Month views.
  - Updated Settings screen with developer attribution ("Developed by Kadhiravan") and Room v6 status.
- **Open-Source Artifacts:**
  - MIT License, comprehensive `README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `PRIVACY.md`, and CI workflow.
  - 100% offline JVM unit test suite (`LifeOSDomainUnitTest.kt`) with 26 passing tests covering recurrence, conflicts, axial geometry, and audio math.

### Changed
- Replaced legacy arrow-button Honeycomb reordering with direct touch drag-and-drop.
- Cleaned up obsolete network and Firebase build artifacts to ensure strict 100% offline-only architecture.
- Replaced rigid `.take(6)` habit row with responsive horizontal `LazyRow`.

### Fixed
- Fixed irregular hexagonal spacing, clipping, and row misalignment on Honeycomb Dashboard.
- Fixed Calendar nested vertical scroll interception by structuring viewports with flexible weighted bounds.
- Resolved build toolchain and JDK 21 compiler configuration issues.
