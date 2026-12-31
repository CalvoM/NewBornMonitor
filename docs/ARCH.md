# Architecture

## Overview

NewBorn Monitor is a single-module native Android application built with Kotlin, Jetpack Compose, Navigation Compose, and Room. The app is offline-first: screens read and write local Room records, while cloud features are optional services layered on top.

```mermaid
flowchart LR
    UI[Compose screens and ViewModels] --> Repos[Local repositories]
    Repos --> Room[(Room database)]
    UI --> Timer[StopWatchService]
    Timer --> Room
    Widgets[Home-screen widgets] --> Timer
    Widgets --> Room
    Room --> Backup[Local export and restore]
    Room --> Drive[Google Drive backup]
    Room --> Sync[Optional backend sync]
    Sync --> API[Custom web API, external to this repository]
```

## App structure

- `MainActivity` hosts the Compose app, handles app links, update checks, and starts eligible sync work.
- `NewBornMonitorApp` resolves the active child and sets up navigation. Screen composables and their ViewModels present activity records and backup settings.
- `AppDataContainer` provides local repository implementations. Room is created by `NewBornDatabase`; its current schema version is 6, with additive migrations through version 6 to preserve existing records.
- The main records are `Baby`, `BreastFeedingRecord`, `SleepingRecord`, `DiaperChangeRecord`, and `MilestoneRecord`. Each activity is associated with a child.

## Main user-facing areas

- **Child setup and switching:** caregivers can create, select, and manage child profiles.
- **Care records:** breastfeeding sessions and their optional notes, sleep sessions and notes, Bottle feeds (formula or pumped milk with amount and unit), diaper changes, milestones, and optional photos are recorded locally. A pumped-milk Bottle can include a separate optional pump date and time. Feeding, sleep, and diaper records are grouped for browsing; the timeline combines activity types chronologically.
- **Timers:** `StopWatchService` owns the active feeding or sleep session. It supports stopwatch and countdown modes, pause/resume, extension, completion alerts, persistent state, and updates to the related Room record. Home-screen widgets can start or control supported sessions and log diaper changes.
- **Activity reminders:** optional local one-shot notifications can prompt for a feed, sleep, or diaper check after editable per-child intervals. They use the latest local activity records and do not repeat until another activity is logged. Suggested defaults are 3 hours for feeds, 1 hour awake for sleep, and 3 hours for diaper checks; these are prompts and can be disabled or adjusted.
- **Backup & Cloud:** users can export or restore the SQLite database through Android’s document picker, connect Google Drive for manual or scheduled backup/restore, and separately opt into web sync.

## Storage, backup, and sync

Room is the local write store and remains available without a network. Database backup uses a consistent SQLite snapshot for Google Drive; local export and restore use a user-selected document URI. Google Drive scheduling is handled by WorkManager and respects the selected frequency, network type, and battery constraint.

Web sync is disabled by default. A caregiver can request an email magic link, exchange the returned code for a session, choose a family, and enable sync in Backup & Cloud. When enabled, WorkManager schedules a connected-network initial and periodic sync. Sync includes child profiles and breastfeeding, Bottle, sleep, milestone, and diaper records, including deletions and conflict review. Shared child histories are associated through the selected family. Turning sync off pauses transfers; it does not remove local records or ask the backend to delete its data.

`CloudSyncApi` is the Android HTTP client for the custom API. Its current endpoint groups include:

| Purpose | API paths |
| --- | --- |
| Email link and session | `/api/v1/auth/magic-link`, `/api/v1/auth/exchange`, `/api/v1/auth/session` |
| Record synchronization | `/api/v1/sync/push`, `/api/v1/sync/pull`, `/api/v1/sync/conflicts` |
| Family membership and sharing | `/api/v1/families`, `/api/v1/family-invitations`, `/api/v1/child-share-requests` |
| Milestone image upload | `/api/v1/uploads` |

The service implementing these endpoints is not in this repository. `supabase/migrations/` contains PostgreSQL-compatible schema drafts for backend records; it does not provision a Supabase project or implement the API, authentication, access policies, or portal. Migration `002_bottle_feeding_and_notes.sql` adds the Bottle record shape and new note fields. Do not treat the old Supabase/Nuxt proposal as the deployed architecture.

The sync client sends nullable `notes` fields on `feeding` and `sleep` records; null clears a note. Bottle records use kind `bottle` with `content` (`formula` or `pumped_milk`), positive `amount`, `unit` (`ml` or `oz`), `recordedAt`, nullable `pumpedAt`, and nullable `notes`; null clears an optional value. The external backend must accept these fields and kind before clients can sync them successfully.

## Build and release

- Android configuration: `app/build.gradle.kts` and `gradle/libs.versions.toml`.
- Minimum Android version: API 31. The project compiles with SDK 36 and targets SDK 35. CI uses JDK 17.
- Debug builds default to the emulator host `http://10.0.2.2:8000`. Set `WEB_API_BASE_URL` to select another backend URL.
- Release builds require `WEB_API_BASE_URL` as a Gradle property and enforce HTTPS. A local build can pass it as `./gradlew assembleRelease -PWEB_API_BASE_URL=https://api.example.com`; CI reads the URL and signing credentials from GitHub Secrets.
- Pushing a `v<major>.<minor>.<patch>` tag triggers the release workflow. It validates the tag and signing secrets, builds a signed APK, extracts matching notes from `docs/CHANGELOG.md`, and attaches the APK and notes to the GitHub Release.
- Release builds check the latest public GitHub Release and offer an in-app update prompt. Android completes APK installation.

## Repository map

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/bazeengatech/newbornmonitor/` | Screens, ViewModels, Room entities and repositories, timer, backup, sync, and release update code |
| `app/src/main/res/` | Android layouts, resources, and home-screen widget definitions |
| `supabase/migrations/` | Backend database schema draft |
| `.github/workflows/build-apk.yml` | Debug and tagged release APK builds |
| `docs/` | Project documentation and release notes |

## Configuration and operational boundaries

The release API URL is part of the APK, not a setting that caregivers can change in the app. Local debug builds can use a reachable development backend. The GitHub release workflow expects `WEB_API_BASE_URL`, `SIGNING_KEY_STORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` secrets for release builds. Keep the signing keystore and key configuration stable so existing installations can accept updates.

Cloud API availability, server-side authorization, family-sharing policy, and deployment operations belong to the external backend. This Android repository only defines its client behavior and a database schema draft.
