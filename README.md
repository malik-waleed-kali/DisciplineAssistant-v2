# Personal Discipline Assistant

Offline-first native Android application built with Kotlin, Jetpack Compose, Material Design 3, MVVM, Room, DataStore Preferences, Navigation Compose, WorkManager, and AlarmManager.

Minimum Android version: Android 7.0 (API 24). The app currently targets Android API 37.

## Architecture

- **Data Layer (`data/local`, `data/model`, `data/repository`)**: Room SQLite database as single source of truth, additive migrations, unique constraints protecting daily records, DataStore for user settings, and atomic `withTransaction` sync across Tasks ↔ Prayers ↔ Gym ↔ Habits.
- **Domain Layer (`domain/`)**:
  - `DateUtil`: API 24+ timezone-aware ISO date and scheduling helpers.
  - `TaskStatusEngine`: Stored vs calculated display states (`Due Now`, `Overdue`, `Upcoming`, `Pending`, `Completed`, `Skipped`, `Missed`), manual override preservation, routine mode filtering (`Normal Day`, `Light Day`, `Recovery Day`).
  - `PrayerCalculator`: Offline astronomical estimator (MWL, ISNA, Karachi, Umm al-Qura, Egyptian) — only applied on explicit user confirmation.
  - `AnalyticsEngine`: Daily/Weekly/Monthly metrics, streak calculation respecting schedules/paused/skipped days, offline data-driven Discipline Assistant, optional progressive overload suggestions.
  - `BackupManager`: Versioned Moshi JSON export/import with schema validation, duplicate title detection, corrupt-file handling, and restore preview.
- **Notifications & Widget (`notifications/`, `widget/`)**: Native notification channels, `Mark Done` / `Snooze 10m` actions, deduplicated IDs, boot/timezone receiver, hourly WorkManager overdue sweep, and a Room-backed home-screen widget.
- **UI Layer (`ui/`)**: Custom deep navy/slate/teal theme (`Light`, `Dark`, `Follow System`), bundled Google Fonts (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`), 5 bottom tabs (`Today`, `Prayers`, `Gym`, `Insights`, `Calendar`) plus secondary screens (`Onboarding`, `Planning`, `Focus Mode`, `Habits & Streaks`, `Habit Designer`, `Settings`).
- **Habit Designer**: Merge or explicitly replace preset routines, create custom check-off or numeric habits, configure weekly targets and reminders, and pause or archive without deleting history. Core 26 presets reuse task IDs 1–26; replacements pause unselected routine tasks and preserve completed records.

## Default Data

- **31 routine task definitions** and bundled historical routine records are loaded from `UserRoutineData`.
- **7 workout days and 28 exercises** are loaded from `UserWorkoutData`; users can edit the schedule and import exercises using `Name | Muscle | Sets | Min-Max | RestSec`.
- **Offline-first privacy**: Zero account required, zero cloud sync required, optional device-lock gate via `KeyguardManager`.

The bundled routine, profile settings, and historical records are project-specific. Review and replace that data before publishing a public repository or APK.

## Current Limitations

- Exact alarm delivery times depend on Android OEM battery optimization and `SCHEDULE_EXACT_ALARM` permission state.
- Drag-and-drop task reordering uses accessible Move Up / Move Down buttons inside each expanded task card for reliable one-handed and TalkBack usability.
- The home-screen widget displays live progress, next task, upcoming prayer, and quick completion; full launcher placement requires user action on the home screen.

## Building

Use JDK 17 and Android SDK 37. On Windows, run `gradlew.bat :app:testDebugUnitTest :app:assembleDebug`; on macOS/Linux, run `bash ./gradlew :app:testDebugUnitTest :app:assembleDebug`. The debug build expects a local `debug.keystore` at the project root; do not commit signing keys.

GitHub Actions runs the unit tests and builds a debug APK on pushes and pull requests. Tagged versions (`v*`) publish an APK to the repository's **Releases** page. Download it on your phone and allow installation from your browser/files app if Android prompts you. Each release uses a temporary debug signing key, so uninstall a previous build before installing a new release. Debug APKs are for testing and are not a Play Store release.

## Data backup and privacy

Android system backup and device-transfer inclusion are disabled so personal records are not silently copied to cloud/device backups. Some manufacturer-specific transfer behavior may vary. Use the app's JSON export/import for user-managed backups. Treat exported backup files as private: they may contain routine history, reflections, settings, and health/workout logs.

## Before public release

- Replace or explicitly approve the bundled project-specific routine, profile settings, and historical records.
- Choose and add a repository license; none is currently provided.
- Create a stable release signing key outside the repository and test signed APK installation/upgrade on supported Android versions.
