# NewBorn Monitor — v1 Completion Plan

## Context

The app tracks newborn feeding and sleeping activities. v1 features for sleeping and feeding are complete. Four v1 deliverables remain unfinished:

1. Milestones & memories capture (screen is a stub)
2. Foreground timers (timers stop when app is backgrounded)
3. Database backup
4. Database restore from backup

Additionally, two navigation bugs were found in `navigation.kt` that cause crashes in production.

---

## Phase 1 — Bug Fixes (Do First)

These should be fixed before anything else as they affect existing working features.

| Bug | File | Fix |
|-----|------|-----|
| `toRoute<>` wrong type on line 66 | `navigation.kt` | `toRoute<SleepingRecordScreenRoute>()` (was `SleepingScreenRoute`) |
| `toRoute<>` wrong type on line 70 | `navigation.kt` | `toRoute<FeedRecordingScreenRoute>()` (was `FeedingScreenRoute`) |
| `.first()` crash on empty list | `SleepRecordingScreen.kt` (Stop & Save handler) | `.firstOrNull() ?: return@onClick` |
| `.first()` crash on empty list | `FeedRecordingScreen.kt` (Stop handler) | `.firstOrNull() ?: return@onClick` |
| `formatDate` wrong default pattern | `common.kt` | Change `"HH:mma"` default to `"d MMM uuuu"` for `LocalDate` |
| `formatDateTime` wrong default pattern | `common.kt` | Change `"hh:mma"` default to `"d MMM uuuu, hh:mma"` for `LocalDateTime` |
| Missing Lottie dependency — app crashes on Feed Recording screen | `libs.versions.toml` + `app/build.gradle.kts` | Add `com.airbnb.lottie:lottie-compose` (latest stable) |

---

## Phase 2 — Milestones Data Layer

**Goal**: Create the complete data layer for Milestone records, following existing entity+DAO+repository patterns exactly.

### Files to Create

**`MilestoneRecord.kt`** — entity + DAO (mirrors `SleepingRecord.kt`)

```kotlin
@Entity(tableName = "newborn_milestone_records")
data class MilestoneRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    val title: String,
    val description: String? = null,
    val imagePath: String? = null,
    @ColumnInfo(name = "recordedAt") val recordedAt: LocalDateTime
)
```

DAO: `getByBabyID(babyId)`, `add`, `update`, `delete` — all following `SleepingRecordDao` pattern.

**`MilestoneRecordRepository.kt`** — interface + `OfflineMilestoneRecordRepository` (mirrors `SleepingRecordRepository.kt`)

### Files to Modify

**`common.kt`**:
- Add `MilestoneRecord::class` to `@Database` entities
- Bump `version = 2`
- Add `MIGRATION_1_2` with `CREATE TABLE IF NOT EXISTS newborn_milestone_records (...)` — replace destructive migration to preserve user data
- Add `abstract fun milestoneRecordDao(): MilestoneRecordDao`
- Add `fun closeAndClearInstance()` to companion object (needed for Phase 5 backup)

**`NewBornMonitorApplication.kt`**:
- Add `milestoneRecordRepository: MilestoneRecordRepository` to `AppContainer` interface
- Implement lazily in `AppDataContainer` wiring to `milestoneRecordDao()`

---

## Phase 3 — Milestones UI

**Goal**: Replace `CaptureMilestoneScreen.kt` stub with a working list + form screen. List mode shows milestones grouped by date. A FAB reveals an inline form for capturing title, optional description, and optional photo.

### Files to Create

**`CaptureMilestoneScreenViewModel.kt`** — exposes `groupedMilestones: StateFlow<Map<LocalDate, List<MilestoneRecord>>>` and `addMilestone(record)`. Follows `FeedingScreenViewModel` pattern.

**`res/xml/file_paths.xml`** — FileProvider paths for camera-captured images:

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <files-path name="milestone_images" path="milestone_images/" />
</paths>
```

### Files to Modify

**`CaptureMilestoneScreen.kt`**:
- List view: milestone cards with title, date, description preview, and thumbnail. Use Coil for image loading; show `Icons.Default.PhotoCamera` placeholder when no image
- Form view: `title` text field (required), `description` text field (optional), photo button using `ActivityResultContracts.TakePicture()` with `FileProvider` URI. Save button disabled when title is blank
- Image path stored as absolute path in `filesDir/milestone_images/`

**`AppViewModelProvider.kt`** — add `CaptureMilestoneScreenViewModel` initializer

**`AndroidManifest.xml`**:
- Add `CAMERA` permission
- Add `<provider>` block for `androidx.core.content.FileProvider` referencing `@xml/file_paths`

**`libs.versions.toml`** + **`app/build.gradle.kts`** — add Coil 3.x dependency (`io.coil-kt.coil3:coil-compose`, latest stable). Do not pin to 2.x — the artifact ID and package changed in Coil 3.

**`res/values/strings.xml`** — add `milestone_screen_title` and form label strings

---

## Phase 4 — Foreground Timer Service

**Goal**: Make sleep and feeding timers survive app backgrounding. Implement `StopWatchService` as a bound foreground service with a persistent notification. Recording screens bind to it instead of using `TimerViewModel`.

### Architecture

Use a **Bound + Started foreground service** (not WorkManager — that is for deferrable background work, not interactive real-time timers).

### Files to Modify

**`StopWatchService.kt`** — full implementation:
- `StopWatchBinder` inner class exposing `getService()`
- `CoroutineScope(Dispatchers.Default + SupervisorJob())` for the tick loop
- `startTimer()` → calls `startForeground()`, starts 1-second tick coroutine
- `pauseTimer()` → cancels tick, calls `stopForeground(STOP_FOREGROUND_DETACH)`
- `stopAndReset()` → resets counter, calls `stopForeground(STOP_FOREGROUND_REMOVE)`, calls `stopSelf()`
- Notification updates counter text on each tick; tapping notification returns to `MainActivity`

**`NewBornMonitorApplication.kt`** — register `TIMER_CHANNEL` (`NotificationChannel`) in `onCreate()` for API 26+

**`AndroidManifest.xml`**:
- Add `FOREGROUND_SERVICE` and `POST_NOTIFICATIONS` permissions
- Update `<service>` declaration with `android:foregroundServiceType="dataSync"` (required for targetSdk 35; `specialUse` would require an additional `<property>` justification tag and is unnecessary for a timer)

**`SleepRecordingScreen.kt`** — replace `TimerViewModel` with `ServiceConnection` + `DisposableEffect` binding pattern:

```kotlin
DisposableEffect(Unit) {
    context.startService(intent)
    context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    onDispose { context.unbindService(connection) }
}
```

Collect `timerService?.timerSeconds` and `timerService?.isRunning` as state. Request `POST_NOTIFICATIONS` at runtime on API 33+.

**`FeedRecordingScreen.kt`** — same `ServiceConnection` binding pattern as above

**`TimerViewModel.kt`** — delete; remove its `initializer` from `AppViewModelProvider.kt`

**`res/values/strings.xml`** — add `timer_notification_title` and `timer_notification_text`

---

## Phase 5 — Database Backup & Restore

**Goal**: Export and import the Room database using Storage Access Framework (SAF) — no storage permissions needed, Android 10+ compatible.

### Files to Create

**`DatabaseBackupManager.kt`**:
- `suspend fun backup(uri: Uri)`: WAL checkpoint → `NewBornDatabase.closeAndClearInstance()` → copy `.db` file to SAF `Uri` via `contentResolver.openOutputStream()` → reopen DB
- `suspend fun restore(uri: Uri)`: close DB → copy SAF `Uri` to `context.getDatabasePath("newborn_database")` → reopen DB
- Both return `Result<Unit>` for error propagation

### Files to Modify

**`HomeScreenViewModel.kt`**:
- Change from `ViewModel()` to `AndroidViewModel(application)` for `Application` context
- Add `backupDatabase(uri: Uri)` and `restoreDatabase(uri: Uri)` using `DatabaseBackupManager`
- Add `BackupState` sealed class: `Idle | Success | RestoreSuccess | Error(message)`
- Expose `_backupState: MutableStateFlow<BackupState>`

**`HomeScreen.kt`**:
- Add "Backup Database" button → launches `ActivityResultContracts.CreateDocument("application/octet-stream")` with suggested filename `"newborn_backup_${LocalDate.now()}.db"`
- Add "Restore from Backup" button → launches `ActivityResultContracts.OpenDocument()`
- Show `Snackbar` on `BackupState` changes

**`AppViewModelProvider.kt`** — update `HomeScreenViewModel` initializer to pass `application` for `AndroidViewModel`

**`res/values/strings.xml`** — add `backup_success`, `restore_success`, `backup_error`

---

## Implementation Order

```
Phase 1: Bug fixes (navigation.kt, null crashes, formatDate)
    ↓
Phase 2: MilestoneRecord.kt → MilestoneRecordRepository.kt → common.kt → NewBornMonitorApplication.kt
    ↓
Phase 3: CaptureMilestoneScreenViewModel.kt → AppViewModelProvider → CaptureMilestoneScreen.kt
         (manifest + file_paths.xml + Coil dependency can be done in parallel)
    ↓
Phase 4: notification channel → StopWatchService → manifest → SleepRecordingScreen → FeedRecordingScreen → delete TimerViewModel
    ↓
Phase 5: DatabaseBackupManager.kt → HomeScreenViewModel → HomeScreen → AppViewModelProvider
```

---

## New Files Summary

| File | Purpose |
|------|---------|
| `MilestoneRecord.kt` | Entity + DAO |
| `MilestoneRecordRepository.kt` | Repository interface + offline impl |
| `CaptureMilestoneScreenViewModel.kt` | Milestone list/add ViewModel |
| `DatabaseBackupManager.kt` | SAF-based backup/restore logic |
| `res/xml/file_paths.xml` | FileProvider paths for camera images |

## Modified Files Summary

| File | Changes |
|------|---------|
| `common.kt` | Add entity, version 2, migration, DAO method, `closeAndClearInstance()` |
| `NewBornMonitorApplication.kt` | Milestone repo wiring + notification channel |
| `AppViewModelProvider.kt` | New VM initializers; AndroidViewModel update |
| `CaptureMilestoneScreen.kt` | Full implementation replacing stub |
| `StopWatchService.kt` | Full foreground service implementation |
| `SleepRecordingScreen.kt` | Service binding + null guard |
| `FeedRecordingScreen.kt` | Service binding + null guard |
| `HomeScreen.kt` | Backup/restore buttons + Snackbar |
| `HomeScreenViewModel.kt` | AndroidViewModel + backup/restore logic |
| `navigation.kt` | Fix 2 `toRoute<>` type bugs |
| `AndroidManifest.xml` | Permissions + FileProvider + service foreground type |
| `libs.versions.toml` | Add Coil |
| `app/build.gradle.kts` | Add Coil dependency |
| `res/values/strings.xml` | New strings for all phases |

---

## Verification Checklist

- [ ] **Phase 1**: Build and navigate to Sleep Recording → Feed Recording. No crash on first tap of Start.
- [ ] **Phase 2 (data)**: Instrumented test — insert a `MilestoneRecord`, query it back, assert all fields match including nullable `imagePath`.
- [ ] **Phase 3 (UI)**: Open Milestones → tap FAB → enter title → Save → card appears. Tap camera → capture photo → thumbnail shown on card.
- [ ] **Phase 4 (service)**: Start a timer → press Home → notification persists and counter increments. Return to app → timer value matches notification. Tap Stop → notification removed.
- [ ] **Phase 5 (backup)**: Tap Backup → pick destination → `.db` file created. Add new data. Tap Restore → pick the backup → success Snackbar → data reverted to backup state.

---

---

# NewBorn Monitor — v2 Plan

## Context

v2 extends the offline-first app with cloud sync, a web portal, and a unified activity timeline. All v2 work assumes v1 is fully shipped. The cloud backend is **Supabase** (Postgres + Storage + Auth) — it gives a real relational DB, open-source hosting options, and a REST/realtime API the web portal can consume directly without a custom server.

---

## Architecture Overview

```
Android App  ←──── Supabase (Postgres + Storage + Auth) ────→  Nuxt 4 Web Portal
   Room DB   ←sync→  cloud tables                              reads Supabase directly
   (local)            cloud storage (images)                   Auth: same Supabase project
```

- **Auth**: Supabase email/magic-link. One account per caregiver; data is row-level-security (RLS) scoped to `auth.uid()`.
- **Sync strategy**: optimistic local write → background upload. Conflict resolution: last-write-wins on `updatedAt` timestamp.
- **Images**: stored in Supabase Storage bucket `milestone-images`; local `imagePath` becomes a signed URL after upload.

---

## Phase 6 — Supabase Backend Setup

**Goal**: Provision the cloud project, define the schema mirroring Room entities, and lock down RLS.

### Tasks

1. Create Supabase project. Note `SUPABASE_URL` and `SUPABASE_ANON_KEY`.
2. Run migrations (SQL editor or `supabase db push`):

```sql
-- users are identified by auth.uid(); babyId maps to a "babies" row owned by the user
create table babies (
  id          serial primary key,
  owner_id    uuid references auth.users not null default auth.uid(),
  name        text not null,
  birth_date  date        -- nullable: Android Baby entity has no birth_date field
);

create table sleeping_records (
  id           serial primary key,
  baby_id      int references babies not null,
  start_time   timestamptz not null,
  end_time     timestamptz,
  updated_at   timestamptz not null default now()
);

-- Mirrors BreastFeedingRecord entity (startTime, stopTime, side: BreastSide enum)
create table breastfeeding_records (
  id           serial primary key,
  baby_id      int references babies not null,
  start_time   timestamptz not null,
  stop_time    timestamptz not null,
  side         text not null,          -- "LEFT" | "RIGHT" (matches BreastSide enum)
  updated_at   timestamptz not null default now()
);

create table milestone_records (
  id           serial primary key,
  baby_id      int references babies not null,
  title        text not null,
  description  text,
  image_url    text,                  -- Supabase Storage signed URL
  recorded_at  timestamptz not null,
  updated_at   timestamptz not null default now()
);
```

3. Enable RLS on all tables. Policies: `select/insert/update/delete` where `baby_id in (select id from babies where owner_id = auth.uid())`.
4. Create Storage bucket `milestone-images` with RLS policy allowing authenticated owners to read/write their own objects.

### Files to Create

**`supabase/migrations/001_initial.sql`** — the SQL above, checked into the repo for reproducibility.

---

## Phase 7 — Android Cloud Sync

**Goal**: Add Supabase Kotlin SDK; sync all three record types bidirectionally; surface auth UI.

### Dependencies to Add

**`libs.versions.toml`** + **`app/build.gradle.kts`**:
- `io.github.jan-tennert.supabase:postgrest-kt` — table queries
- `io.github.jan-tennert.supabase:storage-kt` — image upload
- `io.github.jan-tennert.supabase:auth-kt` — auth (replaces deprecated `gotrue-kt` in SDK 2.x)
- `io.ktor:ktor-client-okhttp` — required HTTP engine
- `androidx.work:work-runtime-ktx` — WorkManager for periodic background sync
- `androidx.datastore:datastore-preferences` — persist `lastSyncTimestamp`

### Files to Create

**`SupabaseClient.kt`** — singleton `createSupabaseClient(url, key)` with `Install(Postgrest)`, `Install(Storage)`, `Install(GoTrue)`. Reads URL/key from `BuildConfig` (set via `local.properties` → `buildConfigField`).

**`CloudSyncManager.kt`** — `suspend fun syncAll(babyId: Int)`:
- Fetch rows with `updated_at > lastSyncTimestamp` from each cloud table.
- Upsert into local Room DB (by cloud `id`).
- Push local rows that have `syncedAt = null` up to Supabase.
- On milestone image upload: copy file to Storage, replace local `imagePath` with returned URL.
- Store `lastSyncTimestamp` in `DataStore<Preferences>`.

> **Migration required**: Each Room entity (`SleepingRecord`, `BreastFeedingRecord`, `MilestoneRecord`) needs a `val syncedAt: LocalDateTime? = null` column to track unsynced rows. Add this to `MIGRATION_2_3` in `common.kt` and bump DB version to 3.

**`AuthRepository.kt`** — wraps Supabase Auth (`auth-kt`): `signInWithEmail`, `signOut`, `currentUser: Flow<UserInfo?>`.

**`LoginScreen.kt`** + **`LoginScreenViewModel.kt`** — email + magic-link flow. On success, navigate to `HomeScreen`.

### Files to Modify

**`NewBornMonitorApplication.kt`** — initialize `SupabaseClient`; schedule periodic sync via `WorkManager` (`PeriodicWorkRequest`, 15-min interval, requires network).

**`NewBornMonitorApplication.kt` / `AppDataContainer`** — expose `CloudSyncManager` and `AuthRepository`.

**`navigation.kt`** — add `LoginScreenRoute`; redirect unauthenticated users from `HomeScreen` to `LoginScreen`.

**`HomeScreen.kt`** — add "Sync Now" button that calls `CloudSyncManager.syncAll()`; show last-synced timestamp.

**`AndroidManifest.xml`**:
- Add `INTERNET` and `ACCESS_NETWORK_STATE` permissions.
- Add `<intent-filter>` for the Supabase magic-link callback URI (e.g. `io.supabase://login-callback`) so the email link returns the user to the app with a session token. The same URI must be set as `redirectTo` in `SupabaseClient.kt`.

**`local.properties`** (gitignored) — add `SUPABASE_URL=...` and `SUPABASE_ANON_KEY=...`.

**`app/build.gradle.kts`** — expose both as `BuildConfig` fields.

---

## Phase 8 — Timeline View (Android)

**Goal**: Add a new unified chronological timeline screen showing all activities grouped by day. `HomeScreen` currently has three navigation buttons (not record cards) — the Timeline is a new screen accessible via a bottom nav item, not a replacement for existing UI.

### Data Model

```kotlin
sealed class TimelineEntry {
    data class Sleep(val record: SleepingRecord)       : TimelineEntry()
    data class Feed(val record: BreastFeedingRecord)   : TimelineEntry()
    data class Milestone(val record: MilestoneRecord)  : TimelineEntry()
}
```

### Files to Create

**`TimelineScreenViewModel.kt`** — combines three repository flows into `StateFlow<Map<LocalDate, List<TimelineEntry>>>` sorted descending. Uses `combine()` operator.

**`TimelineScreen.kt`** — `LazyColumn` with sticky date headers (`stickyHeader {}`). Each entry type renders a distinct card style:
- Sleep: bed icon, duration formatted as `Xh Ym`
- Feed: bottle icon, type + amount/duration
- Milestone: camera icon, title + thumbnail (Coil)

### Files to Modify

**`navigation.kt`** — add `TimelineScreenRoute`; add bottom nav item "Timeline".

**`AppViewModelProvider.kt`** — add `TimelineScreenViewModel` initializer.

**`res/values/strings.xml`** — add `timeline_screen_title` and entry label strings.

---

## Phase 9 — Web Portal

**Goal**: A Next.js web app that reads data directly from Supabase. Caregivers sign in with the same Supabase account used in the app.

### Stack

| Concern | Choice |
|---------|--------|
| Framework | Nuxt 4 |
| Auth | `@nuxtjs/supabase` module |
| Styling | Tailwind CSS (`@nuxtjs/tailwindcss`) |
| Charts | Chart.js via `vue-chartjs` |
| Image display | Nuxt `<NuxtImg>` with Supabase Storage signed URLs |

### New Top-level Directory

`web/` — standalone Nuxt 4 project (separate `package.json`). Not part of the Gradle build.

### Pages / Routes

| Route | Description |
|-------|-------------|
| `/login` | Magic-link sign-in form |
| `/` | Dashboard: summary cards (total sleeps, feeds, milestones this week) |
| `/timeline` | Infinite-scroll unified timeline matching Phase 8 layout |
| `/sleeping` | Table/chart of sleep sessions with duration histogram |
| `/feeding` | Table/chart of feed sessions grouped by type |
| `/milestones` | Gallery grid; click to expand with full description and full-size image |
| `/backup` | Download the `.db` backup file stored via Phase 5 SAF export (if uploaded to Storage) |

### Files to Create (inside `web/`)

```
web/
  app/
    layouts/
      default.vue           -- root layout with NavBar
    pages/
      index.vue             -- dashboard
      login.vue
      timeline.vue
      sleeping.vue
      feeding.vue
      milestones.vue
      backup.vue
    components/
      TimelineCard.vue
      SleepChart.vue
      FeedChart.vue
      MilestoneGallery.vue
      NavBar.vue
    composables/
      useQueries.ts         -- typed Supabase query helpers for each table
    middleware/
      auth.ts               -- redirect unauthenticated requests to /login (must live inside app/ in Nuxt 4)
  nuxt.config.ts            -- modules: supabase, tailwindcss, image
  .env                      -- SUPABASE_URL, SUPABASE_KEY (names expected by @nuxtjs/supabase)
```

`@nuxtjs/supabase` auto-imports `useSupabaseClient()` and `useSupabaseUser()` — no manual client setup needed.

### `composables/useQueries.ts` shape (representative)

```typescript
export function useTimelineEntries(babyId: number, limit = 50) {
  // parallel useFetch from three tables, merge & sort by timestamp desc
}

export function useSleepSummary(babyId: number, since: Date) {
  // aggregate total duration, average per day
}
```

---

## v2 Implementation Order

```
Phase 6: Supabase project + schema + RLS
    ↓
Phase 7: SupabaseClient.kt → AuthRepository → LoginScreen → CloudSyncManager
         (WorkManager periodic sync runs in parallel with UI wiring)
    ↓
Phase 8: TimelineScreenViewModel → TimelineScreen → navigation update
    ↓
Phase 9: web/ scaffold → auth → queries → pages (timeline first, then charts, then gallery)
```

---

## v2 New Files Summary

| File | Purpose |
|------|---------|
| `supabase/migrations/001_initial.sql` | Schema + RLS definitions |
| `SupabaseClient.kt` | Singleton Supabase client |
| `CloudSyncManager.kt` | Bidirectional Room ↔ Supabase sync |
| `AuthRepository.kt` | GoTrue sign-in/out wrapper |
| `LoginScreen.kt` + `LoginScreenViewModel.kt` | Auth UI |
| `TimelineScreenViewModel.kt` | Combined activity stream |
| `TimelineScreen.kt` | Unified timeline composable |
| `web/` (full Nuxt 4 project) | Web portal |

## v2 Modified Files Summary

| File | Changes |
|------|---------|
| `libs.versions.toml` | Add Supabase SDK + Ktor |
| `app/build.gradle.kts` | Add Supabase dependencies; expose BuildConfig fields |
| `local.properties` | Add Supabase URL + key (gitignored) |
| `NewBornMonitorApplication.kt` | Init Supabase client; register WorkManager sync |
| `AppDataContainer` | Expose `CloudSyncManager`, `AuthRepository` |
| `navigation.kt` | Add `LoginScreenRoute`, `TimelineScreenRoute`; auth guard |
| `HomeScreen.kt` | Add "Sync Now" button + last-synced label |
| `AndroidManifest.xml` | Add `INTERNET`, `ACCESS_NETWORK_STATE` permissions |
| `AppViewModelProvider.kt` | Add `TimelineScreenViewModel` initializer |
| `res/values/strings.xml` | Timeline + auth strings |

---

## v2 Verification Checklist

- [ ] **Phase 6**: Supabase dashboard shows all four tables. Inserting a row as one `auth.uid()` is not visible when queried as a different `auth.uid()`.
- [ ] **Phase 7 (auth)**: Fresh install → `LoginScreen` shown. Enter email → magic link received → tap link → `HomeScreen` shown. Sign out → redirected to `LoginScreen`.
- [ ] **Phase 7 (sync)**: Add a sleep record offline → go online → tap "Sync Now" → record appears in Supabase dashboard. Add record via Supabase SQL editor → sync → appears in app.
- [ ] **Phase 7 (images)**: Capture milestone photo → sync → image visible in Supabase Storage bucket.
- [ ] **Phase 8 (timeline)**: Timeline shows entries from all three categories interleaved by date. Adding a new record in any category causes it to appear in the timeline immediately.
- [ ] **Phase 9 (web)**: Sign in on web portal with same credentials → Dashboard shows correct weekly summaries. Timeline page matches app timeline. Milestones gallery shows uploaded images.
