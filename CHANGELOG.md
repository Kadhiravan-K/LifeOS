# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
