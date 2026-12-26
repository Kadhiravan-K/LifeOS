# LifeOS 📱

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Privacy](https://img.shields.io/badge/Privacy-Local--First-success.svg)](PRIVACY.md)
[![Database](https://img.shields.io/badge/Room%20DB-v31%20SQLite-orange.svg)](app/src/main/java/com/example/data/local/AppDatabase.kt)

> **LifeOS v4.0.2** is a privacy-first, local-first native Android productivity and life operating system developed by **Kadhiravan**. Built with Jetpack Compose Material 3, Room SQLite (**v31, 64 entities**), and multi-profile offline storage.

---

## 🔒 The Local-First Privacy Principles

LifeOS is built with strict privacy and architectural guarantees:

1. **Zero Cloud Backends & Zero User Tracking**: No proprietary servers, user databases, or cloud sync backends.
2. **Zero Analytics, Telemetry, or Advertising SDKs**: No trackers, device fingerprinting, or diagnostic beacons.
3. **100% On-Device Data Sovereignty**: All tasks, habits, schedules, notes, trackers, and health data reside strictly on your device.
4. **Transparent Google Play Subscriptions**: Core productivity tools are 100% free forever. An optional monthly Premium subscription (with 7-day free trial) unlocks cosmetic themes and bonus perks via Google Play Billing.
5. **Zero Login or Mandatory Accounts**: No registration or email required.
6. **User-Controlled Local Backups**: Full JSON export and restore via Android Storage Access Framework (SAF).

---

## ✨ Features

### ⬡ Axial Honeycomb Dashboard & True Drag-and-Drop
- **Regular Pointy-Top Hexagonal Geometry**: Mathematically placed axial coordinates $(q, r)$ with constant radial metrics:
  $$\text{Width} = \sqrt{3} R, \quad \text{Height} = 2 R$$
  $$H_{\text{step}} = \sqrt{3} R + S, \quad V_{\text{step}} = 1.5 R + S$$
- **Touch Drag-and-Drop Customization**: Long-press any hex cell to elevate, smoothly drag across the grid, highlight candidate drop locations, and release to move or swap coordinates.
- **7 Geometry Layout Templates**: Standard Honeycomb, Pyramid, Diamond, Heart, Snake, Zigzag, and Freeform arrangements.

### 🔔 Task Completion Feedback System
- **Synthesized Harmonic Chime**: Pristine, local 180ms synthesized harmonic WAV audio (880 Hz fundamental + 1320 Hz + 1760 Hz overtones with smooth attack/decay envelope) generated on-device and cached locally.
- **Crisp Haptics**: Native vibration pulses using `VibrationEffect.createPredefined(EFFECT_CLICK)` or `createOneShot`.
- **Spring Checkmark Animation**: Interactive circle fill transition, checkmark emergence, and subtle scale pulse.
- **Full User Control**: Granular ON/OFF toggles for Sound, Vibration, and Animation in Settings.
- **Rapid-Tap Debouncing**: Protected against duplicate triggering on rapid clicks (<150ms).

### 📋 Task Management & Advanced Scheduling
- **Quick Add & Advanced Editor**: Priority levels, recurrence rules, tags, subtasks, notes, and duration estimates.
- **Advanced Recurrence Engine**: Daily, Weekly (custom weekday combinations such as Tue/Thu/Sun), Every N Days, Monthly (with month-end clamping), and Yearly (with leap-year handling).
- **Occurrence Overrides**: Skip or reschedule individual occurrences without breaking recurring series.
- **Schedule Conflict Engine**: Proactive detection of sleep window collisions (wake up / bedtime), overlapping commitments, and duplicate tasks.

### 📅 Calendar & Planning
- **Multi-View Calendar**: Seamlessly switch between Day, Week, and Month perspectives.
- **Balanced Non-Trapping Scrolling**: Weighted layout hierarchy ensuring smooth scrolling across dense schedules.
- **Multi-Horizon Planning**: Dedicated daily, weekly, monthly, quarterly, and yearly review and goal tracking.

### 💧 Habits & 75-Day Challenge
- **Horizontally Scrollable Habit Strip**: Compact, scrollable habit tracker providing quick one-tap check-ins.
- **75 Hard Presets**: Official 75 Hard, 75 Soft, and 75 Medium with integrated hydration targets, two-a-day workouts, reading targets, and progress tracking.

### 🎨 6 Handcrafted Theme Environments
1. **LifeOS Minimal (Default Free):** Clean, distraction-free light/dark baseline.
2. **Arcane Academy:** Warm scholarly parchment and gold motif.
3. **Cyber Nexus:** High-contrast neon cyan and dark futuristic grid.
4. **Adventure Realm:** Crisp RPG-inspired emerald and gold aesthetic.
5. **Cosmic Explorer:** Deep-space navy and starlight accents.
6. **Glass Theme (Glassmorphism):** Translucent layered surfaces and modern depth.

### 🧭 Plain-English Feature Guide
- **Obsession Mode:** Focus on a meaningful objective (career, coding, study, fitness, business, skills) with daily non-negotiables linked directly to existing Tasks & Habits, milestones, focus tracking, transparent insights, and a Recovery & Balance Guard.
- **Hunter Ranks (Gamification):** XP, coins, levels, tiered achievements, personal bests, and idempotent Streak Freezes earned from completing tasks and habits.
- **Honeycomb Dashboard:** Customizable hexagonal shortcut grid on the Home screen.
- **Shopping List, Eisenhower Matrix, Focus Timer, Calculator, Mobile Recharge & Sleep Trackers:** Accessible via Settings Hub (**Planners & Productivity Tools**) and customizable bottom navigation slots.
- **Give & Get Ledger:** Track money or items lent and borrowed locally.
- **Scheduled Productivity Reports:** Daily, Weekly, Monthly, Quarterly, and Yearly local summaries computed strictly from persisted records.
- **MCP Bridge (Optional / Developer):** Local/LAN or HTTPS Model Context Protocol endpoint connector for power users.

### 💾 Safe Offline Backup & Restore
- **Deterministic JSON Export & Import (v1 and v2):** Complete SHA-256 checksummed snapshot of all **64** database entities across all profiles (stored unencrypted unless protected by your storage environment).
- **Version 31 Room SQLite Database:** Non-destructive migrations with zero destructive fallback.

---

## 🛠️ Tech Stack & Architecture

- **Language:** [Kotlin 2.2.10](https://kotlinlang.org/)
- **UI Framework:** [Jetpack Compose Material 3](https://developer.android.com/jetpack/compose)
- **Architecture:** Unidirectional Data Flow (UDF), MVVM, and Repository Pattern
- **Local Persistence:** [Room SQLite (v31, 64 entities)](https://developer.android.com/training/data-storage/room) & [DataStore Preferences](https://developer.android.com/topic/libraries/architecture/datastore)
- **Asynchronous Flow:** Kotlin Coroutines & `StateFlow`
- **Background Work & Alarms:** `AlarmManager` (with `SCHEDULE_EXACT_ALARM`) and `WorkManager`
- **Audio & Haptics:** Android `SoundPool` and `Vibrator`

---

## 🚀 Building & Running from Source

### Prerequisites
- [Android Studio Ladybug (or newer)](https://developer.android.com/studio)
- JDK 17 or JDK 21 (JDK 21 recommended)
- Android SDK Platform 36 and Build-Tools 36.0.0

### Step-by-Step Setup
```bash
# 1. Clone the repository
git clone https://github.com/Kadhiravan-K/LifeOS.git
cd LifeOS

# 2. Compile Debug Sources
./gradlew compileDebugSources --console=plain

# 3. Run Domain Unit Tests
./gradlew testDebugUnitTest --console=plain

# 4. Build Debug APK
./gradlew assembleDebug --console=plain
```
Output APK is located at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🧪 Unit Testing

LifeOS includes a comprehensive JVM/Robolectric unit test suite (**830+ passing tests across 104+ test suites**) covering:
- Recurrence patterns and edge cases (leap years, month-end clamping, skipped occurrences)
- Schedule conflict detection (sleep windows, overlapping slots, duplicate items)
- Axial hexagonal geometry calculations and cube-coordinate rounding inverse mapping
- Honeycomb template generation and coordinate swapping
- Harmonic chime audio synthesis math and RIFF WAV header verification
- Theme registry and entitlement resolution

To run all unit tests:
```bash
./gradlew testDebugUnitTest
```

---

## 📄 License & Attribution

Distributed under the **MIT License**. See [`LICENSE`](LICENSE) for details.

Developed with ❤️ by **Kadhiravan**.
