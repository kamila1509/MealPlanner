# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

Build the app:
```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

Run unit tests (JVM, no device needed):
```bash
./gradlew test
./gradlew :app:testDebugUnitTest --tests "com.kam666.mealplanner.ExampleUnitTest"
```

Run instrumented tests (requires connected device or emulator):
```bash
./gradlew connectedAndroidTest
./gradlew :app:connectedDebugAndroidTest --tests "com.kam666.mealplanner.ExampleInstrumentedTest"
```

Install on connected device:
```bash
./gradlew installDebug
```

Clean build:
```bash
./gradlew clean
```

## Architecture & Structure

Single-module Android app (`:app`). Package: `com.kam666.mealplanner`. See README.md for the feature list.

- **Kotlin 2.4**, Jetpack Compose + Material 3, Navigation Compose, Hilt, Room, Ktor, kotlinx.serialization
- Clean Architecture: `data/` (Room, remote APIs, repository impls, `sync/`), `domain/` (models, repository interfaces, use cases), `presentation/` (screens, ViewModels), `di/` (Hilt modules)
- **Min SDK 24**, target/compile SDK 36 (`release(36) { minorApiLevel = 1 }` DSL), AGP 9.2.1 with `android.builtInKotlin=false`, Java 11 target
- Dependencies are version-catalogued in `gradle/libs.versions.toml`. Firebase BoM 35 requires Kotlin ≥ 2.3 (its libraries ship Kotlin 2.4 metadata) and has no `-ktx` modules.

### Backend: Firebase only (free Spark plan)

- **Auth**: Google Sign-In through Firebase Auth. Sign-in is required to use the app.
- **AI**: `data/remote/ai/FirebaseAiService` calls Gemini through Firebase AI Logic (Gemini Developer API). No API keys live in the app. Only Gemini models that don't require billing may be used.
- **App Check**: Play Integrity in `src/release`, debug provider in `src/debug` (`appcheck/AppCheckInstaller`). Don't enforce it: the APK is sideloaded from GitHub Releases, which Play Integrity rejects.
- **Sync**: Room is the local source of truth. `data/sync/CloudSyncManager` mirrors the whole database as one JSON document at `users/{uid}` in Firestore (reusing the backup format in `domain/usecase/backup`), last write wins. Rules are in `firestore.rules`. When adding a Room table, add it to `BackupData`, `ExportBackupUseCase`, `ImportBackupUseCase` and `CloudSyncManager.TABLES`.

### CI and releases

- `.github/workflows/android-build.yml` builds debug and unsigned release APKs and runs unit tests on every PR. No Android SDK is available in Claude's cloud sessions, so this workflow is how builds are verified there.
- `.github/workflows/release.yml` publishes a signed `MealPlanner.apk` to GitHub Releases on every push to `main` (auto-bumping the minor version from the latest `v*` tag) or when a `v*` tag is pushed by hand. Signing comes from repository secrets (see README).
- Release optimization (R8) is disabled (`optimization { enable = false }`); enabling it needs keep rules for Hilt, Room, serialization, Ktor and pdfbox, and a device test.
