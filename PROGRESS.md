# NewBorn Monitor Development Progress

## Phase 1 — Bug Fixes (Completed)
- [x] `navigation.kt`: Fixed route parsing types for `SleepingRecordScreenRoute` and `FeedRecordingScreenRoute`.
- [x] `SleepRecordingScreen.kt`: Guarded `.first()` with `.firstOrNull() ?: return@onClick`.
- [x] `FeedRecordingScreen.kt`: Guarded `.first()` with `.firstOrNull() ?: return@onClick`.
- [x] `common.kt`: Changed `formatDate` pattern to `"d MMM uuuu"` and `formatDateTime` pattern to `"d MMM uuuu, hh:mma"`.
- [x] `libs.versions.toml` + `app/build.gradle.kts`: Added Coil 3.x and verified Lottie Compose dependency.

## Phase 2 — Milestones Data Layer (Completed)
- [x] `MilestoneRecord.kt`: Created Room entity & DAO.
- [x] `MilestoneRecordRepository.kt`: Created repository interface & offline implementation.
- [x] `common.kt`: Added `MilestoneRecord` entity, bumped version to 2, added `MIGRATION_1_2`, exposed DAO method and `closeAndClearInstance()`.
- [x] `NewBornMonitorApplication.kt`: Exposed `milestoneRecordRepository` in container.

## Phase 3 — Milestones UI (Completed)
- [x] `CaptureMilestoneScreenViewModel.kt`: Implemented ViewModel grouping milestones by date.
- [x] `res/xml/file_paths.xml`: Created FileProvider path configuration.
- [x] `AndroidManifest.xml`: Added `CAMERA` permission & FileProvider provider tag.
- [x] `libs.versions.toml` & `app/build.gradle.kts`: Added Coil 3 dependency.
- [x] `CaptureMilestoneScreen.kt`: Implemented list view and photo capture form.
- [x] `AppViewModelProvider.kt`: Added ViewModel factory initializer.
- [x] `res/values/strings.xml`: Added string resources.

## Phase 4 — Foreground Timer Service (Completed)
- [x] `NewBornMonitorApplication.kt`: Registered `TIMER_CHANNEL`.
- [x] `AndroidManifest.xml`: Added permissions (`FOREGROUND_SERVICE`, `POST_NOTIFICATIONS`) & foregroundServiceType.
- [x] `StopWatchService.kt`: Implemented bound + started foreground service with tick loop.
- [x] `SleepRecordingScreen.kt`: Bound to `StopWatchService`.
- [x] `FeedRecordingScreen.kt`: Bound to `StopWatchService`.
- [x] `TimerViewModel.kt`: Removed file and provider entry.

## Phase 5 — Database Backup & Restore (Completed)
- [x] `DatabaseBackupManager.kt`: Created SAF backup/restore helper.
- [x] `HomeScreenViewModel.kt`: Migrated to `AndroidViewModel` with backup/restore state.
- [x] `HomeScreen.kt`: Added backup/restore buttons & Snackbars.
- [x] `AppViewModelProvider.kt`: Updated `HomeScreenViewModel` initializer.

## Phases 6-9 — Generic v2 Cloud Sync & Web Portal (Completed)
- [x] `supabase/migrations/001_initial.sql`: Database schema definition.
- [x] `RemoteSyncRepository.kt` & `AuthRepository.kt`: Generic backend interfaces.
- [x] `CloudSyncManager.kt` & `WorkManager`: Sync engine.
- [x] `TimelineScreen.kt`: Unified activity timeline UI.
- [x] `web/`: Nuxt 4 web portal scaffold.

## Verification & Testing (Completed)
- [x] `./gradlew assembleDebug` build succeeded successfully.
- [x] `./gradlew testDebugUnitTest` unit tests passed successfully.
